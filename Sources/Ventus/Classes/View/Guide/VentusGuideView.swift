import SwiftUI

public struct VentusGuideView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var path: [VentusGuideChapter]

    public init(initialChapter: VentusGuideChapter? = nil) {
        _path = State(initialValue: initialChapter.map { [$0] } ?? [])
    }

    public var body: some View {
        NavigationStack(path: $path) {
            VentusGuideIndex()
                .navigationTitle("Ventus Guide".localized)
                .navigationDestination(for: VentusGuideChapter.self) { chapter in
                    VentusGuideChapterView(chapter: chapter, path: $path)
                }
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Done".localized) { dismiss() }
#if os(macOS)
                            .keyboardShortcut(.cancelAction)
#endif
                    }
                }
        }
#if os(macOS)
        .frame(minWidth: 560, minHeight: 600)
#endif
        .trackScreenView("Guide")
    }
}

private struct VentusGuideIndex: View {
    private var columns: [GridItem] {
#if os(watchOS)
        [GridItem(.flexible())]
#else
        [GridItem(.adaptive(minimum: 240), spacing: 16)]
#endif
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                NavigationLink(value: VentusGuideChapter.welcome) {
                    HStack(alignment: .top, spacing: 14) {
                        VentusGuideIllustrationView(illustration: .welcome)
                            .frame(width: 96, height: 72)
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Start here".localized)
                                .font(.headline)
                            Text(VentusGuideChapter.welcome.summary.localized)
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                                .multilineTextAlignment(.leading)
                        }
                        Spacer(minLength: 0)
                    }
                    .padding()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(.plain)

                LazyVGrid(columns: columns, alignment: .leading, spacing: 16) {
                    ForEach(VentusGuideChapter.indexChapters) { chapter in
                        NavigationLink(value: chapter) {
                            VentusGuideCard(chapter: chapter)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .frame(maxWidth: 900, alignment: .leading)
            .padding()
            .frame(maxWidth: .infinity)
        }
    }
}

private struct VentusGuideCard: View {
    let chapter: VentusGuideChapter

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Image(systemName: chapter.symbol)
                .font(.title2)
                .foregroundStyle(.tint)
                .accessibilityHidden(true)
            Text(chapter.title.localized)
                .font(.headline)
            Text(chapter.summary.localized)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding()
        .frame(maxWidth: .infinity, minHeight: 120, alignment: .topLeading)
        .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

private struct VentusGuideChapterView: View {
    let chapter: VentusGuideChapter
    @Binding var path: [VentusGuideChapter]

    private var chapters: [VentusGuideChapter] { VentusGuideChapter.available }
    private var index: Int { chapters.firstIndex(of: chapter) ?? 0 }
    private var previous: VentusGuideChapter? { index > 0 ? chapters[index - 1] : nil }
    private var next: VentusGuideChapter? { index + 1 < chapters.count ? chapters[index + 1] : nil }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                VentusGuideIllustrationView(illustration: chapter.illustration)
                    .frame(maxWidth: .infinity)
                    .frame(height: illustrationHeight)
                    .padding()
                    .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                    .accessibilityHidden(true)

                Text(chapter.summary.localized)
                    .font(.title3)
                    .foregroundStyle(.secondary)

                ForEach(chapter.pages) { page in
                    HStack(alignment: .top, spacing: 12) {
                        Image(systemName: page.symbol)
                            .font(.title3)
                            .foregroundStyle(.tint)
                            .frame(width: 28)
                            .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(page.title.localized)
                                .font(.headline)
                            Text(page.detail.localized)
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    .accessibilityElement(children: .combine)
                }

                Text(String(format: "Chapter %d of %d".localized, index + 1, chapters.count))
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                HStack {
                    if let previous {
                        Button {
                            move(to: previous)
                        } label: {
                            Label(previous.title.localized, systemImage: "chevron.left")
                        }
                        .buttonStyle(.bordered)
                        .accessibilityHint("Previous chapter".localized)
                    }
                    Spacer(minLength: 8)
                    if let next {
                        Button {
                            move(to: next)
                        } label: {
                            HStack(spacing: 4) {
                                Text(next.title.localized)
                                Image(systemName: "chevron.right")
                            }
                        }
                        .buttonStyle(.borderedProminent)
                        .accessibilityHint("Next chapter".localized)
                    } else {
                        Button("All chapters".localized) {
                            path = []
                        }
                        .buttonStyle(.borderedProminent)
                    }
                }
            }
            .frame(maxWidth: 720, alignment: .leading)
            .padding()
            .frame(maxWidth: .infinity)
        }
        .navigationTitle(chapter.title.localized)
    }

    private var illustrationHeight: CGFloat {
#if os(watchOS)
        90
#else
        180
#endif
    }

    private func move(to chapter: VentusGuideChapter) {
        if path.isEmpty {
            path = [chapter]
        } else {
            path[path.count - 1] = chapter
        }
    }
}

public struct VentusGuideButton: View {
    private let chapter: VentusGuideChapter
    private let title: String?
    @State private var showsGuide = false

    public init(_ chapter: VentusGuideChapter, title: String? = nil) {
        self.chapter = chapter
        self.title = title
    }

    public var body: some View {
        Button {
            showsGuide = true
        } label: {
            Label(title ?? "Guide".localized, systemImage: "questionmark.circle")
        }
        .help(String(format: "Open the guide: %@".localized, chapter.title.localized))
        .accessibilityLabel(title ?? String(format: "Open the guide: %@".localized, chapter.title.localized))
        .sheet(isPresented: $showsGuide) {
            VentusGuideView(initialChapter: chapter)
        }
    }
}

#if DEBUG
#Preview("Guide") {
    VentusGuideView()
}

#Preview("Chapter") {
    VentusGuideView(initialChapter: .graph)
}
#endif
