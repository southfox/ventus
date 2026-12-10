#if !os(watchOS)
import AVFoundation
import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

@MainActor
private enum LaunchIntroSession {
    static var hasPlayed = false
}

#if canImport(UIKit)
struct LaunchIntroModifier: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var presenter = LaunchIntroWindowPresenter()
    @State private var hasNotifiedFinish = false
    let onFinish: () -> Void

    func body(content: Content) -> some View {
        content
            .background(LaunchIntroSceneReader { presenter.scene = $0 })
            .onAppear {
                let shouldPlay = !LaunchIntroSession.hasPlayed && !reduceMotion && LaunchIntroView.videoURL != nil
                LaunchIntroSession.hasPlayed = true
                if shouldPlay {
                    presenter.present(onFinish: notifyFinish)
                } else {
                    notifyFinish()
                }
            }
            .onReceive(NotificationCenter.default.publisher(for: UIScene.didEnterBackgroundNotification)) { _ in
                guard !reduceMotion else { return }
                presenter.cover()
            }
            .onReceive(NotificationCenter.default.publisher(for: UIApplication.willEnterForegroundNotification)) { _ in
                guard !reduceMotion else { return }
                presenter.present(onFinish: {})
            }
    }

    private func notifyFinish() {
        guard !hasNotifiedFinish else { return }
        hasNotifiedFinish = true
        onFinish()
    }
}

@MainActor
private final class LaunchIntroWindowPresenter {
    weak var scene: UIWindowScene? {
        didSet {
            guard scene != nil, let pendingFinish else { return }
            self.pendingFinish = nil
            present(onFinish: pendingFinish)
        }
    }
    private var window: UIWindow?
    private var pendingFinish: (() -> Void)?
    private var activeFinish: (() -> Void)?

    func present(onFinish: @escaping () -> Void) {
        guard let url = LaunchIntroView.videoURL else {
            onFinish()
            return
        }
        guard let scene else {
            pendingFinish = onFinish
            return
        }
        show(in: scene) { window in
            LaunchIntroView(url: url) { [weak self, weak window] in
                self?.dismiss(window)
            }
        }
        activeFinish = onFinish
    }

    func cover() {
        guard let scene else { return }
        show(in: scene) { _ in LaunchIntroView(url: nil, onFinish: {}) }
    }

    private func show(in scene: UIWindowScene, content: (UIWindow) -> LaunchIntroView) {
        finishActive()
        let previous = window
        let window = UIWindow(windowScene: scene)
        window.windowLevel = .alert + 1
        window.backgroundColor = .clear
        let host = UIHostingController(rootView: content(window).ignoresSafeArea())
        host.view.backgroundColor = .clear
        window.rootViewController = host
        window.isHidden = false
        window.layoutIfNeeded()
        CATransaction.flush()
        self.window = window
        previous?.isHidden = true
        previous?.rootViewController = nil
    }

    private func finishActive() {
        let finish = activeFinish
        activeFinish = nil
        finish?()
    }

    private func dismiss(_ window: UIWindow?) {
        guard let window, window === self.window else { return }
        finishActive()
        UIView.animate(withDuration: 0.6, animations: {
            window.alpha = 0
        }, completion: { [weak self] _ in
            window.isHidden = true
            window.rootViewController = nil
            if self?.window === window { self?.window = nil }
        })
    }
}

private struct LaunchIntroSceneReader: UIViewRepresentable {
    let onScene: (UIWindowScene?) -> Void

    func makeUIView(context: Context) -> SceneReaderView {
        let view = SceneReaderView()
        view.isUserInteractionEnabled = false
        view.onScene = onScene
        return view
    }

    func updateUIView(_ view: SceneReaderView, context: Context) {
        view.onScene = onScene
    }

    final class SceneReaderView: UIView {
        var onScene: ((UIWindowScene?) -> Void)?

        override func didMoveToWindow() {
            super.didMoveToWindow()
            onScene?(window?.windowScene)
        }
    }
}
#else
struct LaunchIntroModifier: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isVisible = !LaunchIntroSession.hasPlayed
    @State private var hasNotifiedFinish = false
    let onFinish: () -> Void

    func body(content: Content) -> some View {
        content
            .overlay {
                if isVisible, !reduceMotion, let url = LaunchIntroView.videoURL {
                    LaunchIntroView(url: url, onFinish: finish)
                        .transition(.opacity)
                        .ignoresSafeArea()
                }
            }
            .onAppear {
                LaunchIntroSession.hasPlayed = true
                if !isVisible || reduceMotion || LaunchIntroView.videoURL == nil {
                    isVisible = false
                    notifyFinish()
                }
            }
    }

    private func finish() {
        withAnimation(.easeOut(duration: 0.6)) { isVisible = false }
        notifyFinish()
    }

    private func notifyFinish() {
        guard !hasNotifiedFinish else { return }
        hasNotifiedFinish = true
        onFinish()
    }
}
#endif

extension View {
    func launchIntro(onFinish: @escaping () -> Void = {}) -> some View {
        modifier(LaunchIntroModifier(onFinish: onFinish))
    }
}

@MainActor
@Observable
private final class LaunchIntroPlayback {
    let player: AVPlayer
    private(set) var isPlaying = false
    private(set) var hasEnded = false
    private(set) var hasFailed = false
    @ObservationIgnored private var observations: [NSKeyValueObservation] = []
    @ObservationIgnored private var endObserver: NSObjectProtocol?

    init(url: URL) {
        Self.mixWithOtherAudio()
        let item = AVPlayerItem(url: url)
        let player = AVPlayer(playerItem: item)
        player.isMuted = true
        player.allowsExternalPlayback = false
        player.automaticallyWaitsToMinimizeStalling = false
        player.actionAtItemEnd = .pause
#if os(iOS) || os(tvOS)
        player.preventsDisplaySleepDuringVideoPlayback = false
#endif
        self.player = player
        observations.append(item.observe(\.status, options: [.initial, .new]) { [weak self] item, _ in
            let status = item.status
            Task { @MainActor in
                guard let self else { return }
                switch status {
                case .readyToPlay: self.player.play()
                case .failed: self.hasFailed = true
                default: break
                }
            }
        })
        observations.append(player.observe(\.timeControlStatus, options: [.new]) { [weak self] player, _ in
            let playing = player.timeControlStatus == .playing
            Task { @MainActor in self?.isPlaying = playing || (self?.isPlaying ?? false) }
        })
        endObserver = NotificationCenter.default.addObserver(
            forName: AVPlayerItem.didPlayToEndTimeNotification,
            object: item,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor in self?.hasEnded = true }
        }
    }

    static func mixWithOtherAudio() {
#if os(iOS) || os(tvOS) || os(visionOS)
        try? AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default, options: [.mixWithOthers])
#endif
    }

    func stop() {
        player.pause()
        observations.forEach { $0.invalidate() }
        observations.removeAll()
        if let endObserver { NotificationCenter.default.removeObserver(endObserver) }
        endObserver = nil
    }
}

struct LaunchIntroView: View {
    static var videoURL: URL? {
        Bundle.module.url(forResource: "LaunchIntro", withExtension: "mp4")
    }

    let onFinish: () -> Void
    @State private var playback: LaunchIntroPlayback?
    @State private var hasFinished = false

    init(url: URL?, onFinish: @escaping () -> Void) {
        _playback = State(initialValue: url.map { LaunchIntroPlayback(url: $0) })
        self.onFinish = onFinish
    }

    var body: some View {
        GeometryReader { geometry in
            ZStack(alignment: .top) {
                Color(red: 0.18, green: 0.22, blue: 0.27)
                poster
                    .frame(width: geometry.size.width, height: geometry.size.height)
                    .clipped()
                if let playback {
                    LaunchIntroPlayerView(player: playback.player)
                }
                Color.black.opacity(0.28)
                VStack(spacing: 0) {
                    logo
                        .frame(width: 160, height: 160)
                    Text(verbatim: "Ventus")
                        .font(.system(size: 36, weight: .bold))
                        .padding(.top, 20)
                    Text(verbatim: "Open weather models\nWeather animations\niOS • watchOS • macOS")
                        .font(.system(size: 14))
                        .multilineTextAlignment(.center)
                        .opacity(0.85)
                        .padding(.top, 10)
                    Spacer()
                    Text(verbatim: "© 2023–2026 southfox · MIT License")
                        .font(.system(size: 13))
                        .padding(.bottom, 20)
                }
                .foregroundStyle(.white)
                .padding(.top, topInset(in: geometry.size))
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            }
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: finish)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: "Ventus"))
        .accessibilityHint("Double-tap to skip the intro")
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { finish() }
        .onChange(of: playback?.hasEnded ?? false) { _, ended in if ended { finish() } }
        .onChange(of: playback?.hasFailed ?? false) { _, failed in if failed { finish() } }
        .task {
            guard playback != nil else { return }
            try? await Task.sleep(for: .seconds(4))
            if playback?.isPlaying != true { finish() }
        }
        .task {
            guard playback != nil else { return }
            try? await Task.sleep(for: .seconds(10))
            finish()
        }
        .onDisappear { playback?.stop() }
    }

    @ViewBuilder private var poster: some View {
#if canImport(UIKit)
        if let image = UIImage(named: "LaunchIntroPoster.jpg", in: .module, with: nil) {
            Image(uiImage: image).resizable().scaledToFill()
        }
#elseif canImport(AppKit)
        if let url = Bundle.module.url(forResource: "LaunchIntroPoster", withExtension: "jpg"),
           let image = NSImage(contentsOf: url) {
            Image(nsImage: image).resizable().scaledToFill()
        }
#endif
    }

    @ViewBuilder private var logo: some View {
#if canImport(UIKit)
        if let image = UIImage(named: "VentusLogo", in: .module, with: nil) {
            Image(uiImage: image).resizable().scaledToFit()
        }
#elseif canImport(AppKit)
        if let image = Bundle.module.image(forResource: "VentusLogo") {
            Image(nsImage: image).resizable().scaledToFit()
        }
#endif
    }

    private func topInset(in size: CGSize) -> CGFloat {
#if os(iOS)
        104
#else
        max(40, size.height * 0.22)
#endif
    }

    private func finish() {
        guard !hasFinished else { return }
        hasFinished = true
        onFinish()
    }
}

#if canImport(UIKit)
private struct LaunchIntroPlayerView: UIViewRepresentable {
    let player: AVPlayer

    func makeUIView(context: Context) -> PlayerLayerView {
        let view = PlayerLayerView()
        view.playerLayer.player = player
        view.playerLayer.videoGravity = .resizeAspectFill
        view.isUserInteractionEnabled = false
        return view
    }

    func updateUIView(_ view: PlayerLayerView, context: Context) {}

    final class PlayerLayerView: UIView {
        override static var layerClass: AnyClass { AVPlayerLayer.self }
        var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
    }
}
#elseif canImport(AppKit)
private struct LaunchIntroPlayerView: NSViewRepresentable {
    let player: AVPlayer

    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        let layer = AVPlayerLayer(player: player)
        layer.videoGravity = .resizeAspectFill
        view.layer = layer
        view.wantsLayer = true
        return view
    }

    func updateNSView(_ view: NSView, context: Context) {}
}
#endif
#endif
