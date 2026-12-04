#if !os(watchOS)
import SwiftUI

extension EnvironmentValues {
    @Entry var forecastDetailRowSpacing: CGFloat = 10
}

struct ForecastCardBackground: ViewModifier {
    @Environment(\.ventusTheme) private var theme
    @Environment(\.colorScheme) private var colorScheme
    var cornerRadius: CGFloat = 18

    func body(content: Content) -> some View {
        content
            .background {
                if theme.usesMaterial {
                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous).fill(.thinMaterial)
                } else {
                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                        .fill(theme.backgroundColor(for: colorScheme).opacity(theme == .system ? 0.45 : 0.82))
                }
            }
            .overlay {
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .stroke(Color.primary.opacity(colorScheme == .dark ? 0.14 : 0.08))
            }
            .ventusGlassEffect(theme: theme, in: RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }
}

extension View {
    func forecastCard(cornerRadius: CGFloat = 18) -> some View {
        modifier(ForecastCardBackground(cornerRadius: cornerRadius))
    }
}

struct ForecastDetailRowStyle: LabeledContentStyle {
    func makeBody(configuration: Configuration) -> some View {
        VStack(spacing: 0) {
            HStack(spacing: 12) {
                configuration.label
                Spacer(minLength: 8)
                configuration.content
                    .monospacedDigit()
            }
            .padding(.vertical, 10)
            .frame(minHeight: 44)
            Divider()
        }
    }
}

struct ForecastDetailCard<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            content
        }
        .labeledContentStyle(ForecastDetailRowStyle())
        .environment(\.forecastDetailRowSpacing, 0)
        .padding(.bottom, -1)
        .clipped()
        .padding(.horizontal, 16)
        .padding(.vertical, 4)
        .frame(maxWidth: .infinity, alignment: .leading)
        .forecastCard()
    }
}
#endif
