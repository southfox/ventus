#if !os(watchOS)
import SwiftUI

struct LocationSelectionLabel: View {
    let title: String
    let subtitle: String
    var symbol = "mappin.circle"
    var isFavorite = false
    let isSelected: Bool
    var isLoading = false

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: isFavorite ? "star" : symbol)
                .font(.body)
                .foregroundStyle(isFavorite ? AnyShapeStyle(Color.orange) : AnyShapeStyle(.secondary))
                .frame(width: 24)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(isSelected ? Color.accentColor : .primary)
                    .lineLimit(1)
                Text(subtitle.isEmpty ? " " : subtitle)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 8)
            if isLoading {
                ProgressView()
                    .controlSize(.small)
            } else if isSelected {
                Image(systemName: "checkmark.circle.fill")
                    .font(.title3)
                    .foregroundStyle(Color.accentColor)
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

struct LocationSelectionBackground: View {
    let isSelected: Bool
    var cornerRadius: CGFloat = 14

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
            .fill(isSelected ? Color.accentColor.opacity(colorScheme == .dark ? 0.25 : 0.14) : Color.primary.opacity(colorScheme == .dark ? 0.08 : 0.04))
            .overlay {
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .stroke(isSelected ? Color.accentColor : Color.primary.opacity(0.12), lineWidth: isSelected ? 1.5 : 1)
            }
    }
}

struct LocationSelectionCard: View {
    let title: String
    let subtitle: String
    var symbol = "mappin.circle"
    var isFavorite = false
    let isSelected: Bool
    var isLoading = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            LocationSelectionLabel(
                title: title,
                subtitle: subtitle,
                symbol: symbol,
                isFavorite: isFavorite,
                isSelected: isSelected,
                isLoading: isLoading
            )
            .padding(.horizontal, 14)
            .frame(maxWidth: .infinity, minHeight: 60, alignment: .leading)
            .background(LocationSelectionBackground(isSelected: isSelected))
        }
        .buttonStyle(.plain)
    }
}

extension SavedMapLocation {
    var selectionSubtitle: String {
        let parts = [placeDescription, spotID.flatMap { $0 == "0" ? nil : "#\($0)" }]
            .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        return parts.isEmpty ? coordinateText : parts.joined(separator: " · ")
    }
}
#endif
