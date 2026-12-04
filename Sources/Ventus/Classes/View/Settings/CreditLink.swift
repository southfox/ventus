import SwiftUI

struct CreditLink<Label: View>: View {
    let destination: URL
    @ViewBuilder let label: () -> Label

    init(destination: URL, @ViewBuilder label: @escaping () -> Label) {
        self.destination = destination
        self.label = label
    }

    var body: some View {
#if os(watchOS) || os(tvOS)
        VStack(alignment: .leading, spacing: 2) {
            label()
            Text(verbatim: Self.displayText(for: destination))
                .font(.footnote)
                .foregroundStyle(.secondary)
                .lineLimit(2)
        }
#if os(tvOS)
        .focusable()
#endif
#else
        Link(destination: destination, label: label)
#endif
    }

    static func displayText(for url: URL) -> String {
        if url.scheme == "mailto" {
            return url.absoluteString.replacingOccurrences(of: "mailto:", with: "")
        }
        var text = (url.host ?? "") + url.path
        if text.hasPrefix("www.") { text.removeFirst(4) }
        while text.hasSuffix("/") { text.removeLast() }
        return text
    }
}
