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

struct LaunchIntroModifier: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var playID: UUID? = LaunchIntroSession.hasPlayed ? nil : UUID()
    @State private var hasNotifiedFinish = false
    let onFinish: () -> Void

    func body(content: Content) -> some View {
        content
            .overlay {
                if let playID, !reduceMotion, let url = LaunchIntroView.videoURL {
                    LaunchIntroView(url: url, onFinish: finish)
                        .id(playID)
                        .transition(.opacity)
                        .ignoresSafeArea()
                }
            }
            .onAppear {
                LaunchIntroSession.hasPlayed = true
                if playID == nil || reduceMotion || LaunchIntroView.videoURL == nil {
                    playID = nil
                    notifyFinish()
                }
            }
#if canImport(UIKit)
            .onReceive(NotificationCenter.default.publisher(for: UIApplication.willEnterForegroundNotification)) { _ in
                guard !reduceMotion, LaunchIntroView.videoURL != nil else { return }
                var transaction = Transaction()
                transaction.disablesAnimations = true
                withTransaction(transaction) { playID = UUID() }
            }
#endif
    }

    private func finish() {
        withAnimation(.easeOut(duration: 0.6)) { playID = nil }
        notifyFinish()
    }

    private func notifyFinish() {
        guard !hasNotifiedFinish else { return }
        hasNotifiedFinish = true
        onFinish()
    }
}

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
        let item = AVPlayerItem(url: url)
        let player = AVPlayer(playerItem: item)
        player.isMuted = true
        player.automaticallyWaitsToMinimizeStalling = false
        player.actionAtItemEnd = .pause
#if !os(macOS)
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
    @State private var playback: LaunchIntroPlayback
    @State private var hasFinished = false

    init(url: URL, onFinish: @escaping () -> Void) {
        _playback = State(initialValue: LaunchIntroPlayback(url: url))
        self.onFinish = onFinish
    }

    var body: some View {
        GeometryReader { geometry in
            ZStack(alignment: .top) {
                Color(red: 0.18, green: 0.22, blue: 0.27)
                poster
                    .frame(width: geometry.size.width, height: geometry.size.height)
                    .clipped()
                LaunchIntroPlayerView(player: playback.player)
                Color.black.opacity(0.28)
                VStack(spacing: 0) {
                    logo
                        .frame(width: 160, height: 160)
                    Text(verbatim: "Ventus")
                        .font(.system(size: 36, weight: .bold))
                        .padding(.top, 20)
                    Text(verbatim: "Windguru forecasts\nWeather animations\niOS • watchOS • macOS")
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
        .onChange(of: playback.hasEnded) { _, ended in if ended { finish() } }
        .onChange(of: playback.hasFailed) { _, failed in if failed { finish() } }
        .task {
            try? await Task.sleep(for: .seconds(4))
            if !playback.isPlaying { finish() }
        }
        .task {
            try? await Task.sleep(for: .seconds(10))
            finish()
        }
        .onDisappear { playback.stop() }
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
