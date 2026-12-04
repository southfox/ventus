//
//  ForecastGridModelSelector.swift
//  Ventus package
//
//  Created by Javier Fuchs on 08/01/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if !os(watchOS)
import SwiftUI

struct ForecastGridModelSelector: View {
    @Environment(\.ventusTheme) private var theme
    @Environment(\.colorScheme) private var colorScheme
#if os(iOS)
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
#endif
    let modelSummaryTitle: String
    let modelIDs: [String]
    let selectedModelIDs: [String]
    let modelNamesByID: [String: String]
    var showsSelection = true
    var alwaysShowsOptions = false
    var onToggleComparison: (() -> Void)? = nil
    var isUpdating = false
    var updateFailed = false
    var locationKey = ""
    var modelForecasts: [SpotForecast] = []
    var onReset: (() -> Void)? = nil
    let onToggle: (String) -> Void
    @AppStorage("grid.showsModelOptions") private var showsModelOptions = false
    @State private var pendingSelection: [String]?
    @State private var requestedModelID: String?
    @State private var modelsWithoutData = Set<String>()
    @State private var noDataMessage: String?

    var body: some View {
        if !modelIDs.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                ForecastModelSummary(title: modelSummaryTitle, isActive: onToggleComparison != nil && alwaysShowsOptions, models: modelForecasts, modelNamesByID: modelNamesByID) {
                    if let onToggleComparison {
                        onToggleComparison()
                        return
                    }
                    guard showsSelectionCard, !alwaysShowsOptions else { return }
                    toggleExpanded()
                }

                if showsSelectionCard {
                    selectionCard
                        .transition(.opacity.combined(with: .move(edge: .bottom)))
                }
            }
            .animation(.easeInOut(duration: 0.2), value: showsSelection)
            .onChange(of: selectedModelIDs) { _, _ in
                pendingSelection = nil
            }
            .onChange(of: isUpdating) { _, updating in
                guard !updating else { return }
                if let requestedModelID, !updateFailed, !selectedModelIDs.contains(requestedModelID) {
                    modelsWithoutData.insert(requestedModelID)
                }
                requestedModelID = nil
                pendingSelection = nil
            }
            .onChange(of: locationKey) { _, _ in
                modelsWithoutData = []
                noDataMessage = nil
            }
            .task(id: noDataMessage) {
                guard noDataMessage != nil else { return }
                try? await Task.sleep(for: .seconds(4))
                withAnimation { noDataMessage = nil }
            }
        }
    }

    private var showsSelectionCard: Bool {
        showsSelection && modelIDs.count > 1
    }

    private func toggleExpanded() {
        withAnimation(.easeInOut(duration: 0.2)) {
            showsModelOptions.toggle()
        }
    }

    private var selectionCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                if alwaysShowsOptions {
                    selectionHeader
                } else {
                    Button(action: toggleExpanded) {
                        selectionHeader
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityHint(showsModelOptions ? "Hides the model choices" : "Shows the model choices")
                }
                if canReset {
                    Button("Reset", systemImage: "arrow.counterclockwise", action: reset)
                        .labelStyle(.titleAndIcon)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.accentColor)
                        .buttonStyle(.borderless)
                        .disabled(isSelectionBusy)
                        .accessibilityHint("Selects all available forecast models again")
                }
            }

            if alwaysShowsOptions || showsModelOptions {
#if os(tvOS)
                modelList
#else
                if usesTiles {
                    modelTiles
                } else {
                    modelCapsules
                }
#endif
            } else {
                selectedSummary
            }

            if let noDataMessage {
                Label(noDataMessage, systemImage: "exclamationmark.triangle")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .transition(.opacity)
                    .accessibilityAddTraits(.updatesFrequently)
            }
        }
        .padding(12)
        .background {
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(theme.usesMaterial ? AnyShapeStyle(.thinMaterial) : AnyShapeStyle(Color.primary.opacity(colorScheme == .dark ? 0.12 : 0.05)))
        }
        .ventusGlassEffect(theme: theme, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }

    private var selectionHeader: some View {
        HStack(spacing: 8) {
            Label("Forecast models", systemImage: "square.3.layers.3d")
                .font(.headline)
                .foregroundStyle(.primary)
            Spacer(minLength: 8)
            if isSelectionBusy {
                ProgressView()
                    .controlSize(.small)
            }
            Text("\(displayedSelection.count) selected")
                .font(.subheadline)
                .foregroundStyle(theme.accentColor)
            if !alwaysShowsOptions {
                Image(systemName: "chevron.down")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.accentColor)
                    .rotationEffect(.degrees(showsModelOptions ? 180 : 0))
            }
        }
    }

    private var selectedSummary: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 6) {
                ForEach(options.filter { isSelected($0.identifier) }) { option in
                    summaryChip(option.fullName)
                }
            }
        }
        .accessibilityElement(children: .combine)
    }

    private func summaryChip(_ title: String) -> some View {
        Text(title)
            .font(.subheadline)
            .lineLimit(1)
            .foregroundStyle(theme.accentColor)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(Capsule().fill(theme.accentColor.opacity(0.12)))
    }

    private var usesTiles: Bool {
#if os(iOS)
        horizontalSizeClass == .regular
#else
        true
#endif
    }

    private var options: [ForecastModelChoice] {
        modelIDs.map { identifier in
            let name = modelNamesByID[identifier] ?? "Model \(identifier)"
            return ForecastModelChoice(
                identifier: identifier,
                fullName: name,
                shortName: Self.shortName(name),
                resolution: Self.resolution(name)
            )
        }
    }

    private var displayedSelection: [String] {
        pendingSelection ?? selectedModelIDs
    }

    private var canReset: Bool {
        onReset != nil && Set(displayedSelection) != Set(modelIDs)
    }

    private func reset() {
        pendingSelection = modelIDs
        requestedModelID = nil
        noDataMessage = nil
        modelsWithoutData = []
        onReset?()
    }

    private var isSelectionBusy: Bool {
        isUpdating || pendingSelection != nil
    }

    private func isSelected(_ identifier: String) -> Bool {
        displayedSelection.contains(identifier)
    }

    private func isLocked(_ identifier: String) -> Bool {
        isSelected(identifier) && displayedSelection.count <= 1
    }

    private func toggle(_ identifier: String) {
        guard !isSelectionBusy, !isLocked(identifier) else { return }
        var selection = selectedModelIDs
        if selection.contains(identifier) {
            selection.removeAll { $0 == identifier }
        } else {
            if modelsWithoutData.contains(identifier) {
                let name = options.first { $0.identifier == identifier }?.fullName ?? identifier
                withAnimation {
                    noDataMessage = String(localized: "Windguru has no forecast data from \(name) for this location right now.")
                }
                return
            }
            requestedModelID = identifier
            selection.append(identifier)
        }
        pendingSelection = selection
        onToggle(identifier)
    }

    private var modelCapsules: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(options) { option in
                    ForecastModelChip(
                        title: option.shortName,
                        systemImage: modelsWithoutData.contains(option.identifier) ? "icloud.slash" : nil,
                        isSelected: isSelected(option.identifier),
                        isLocked: isLocked(option.identifier),
                        accentColor: theme.accentColor
                    ) {
                        toggle(option.identifier)
                    }
                    .disabled(isSelectionBusy)
                    .help(option.fullName)
                    .contextMenu {
                        Text(option.fullName)
                    }
                    .accessibilityLabel(option.fullName)
                }
            }
            .padding(.horizontal, 2)
            .padding(.vertical, 2)
        }
    }

    private var modelTiles: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 120, maximum: 220), spacing: 8)], spacing: 8) {
            ForEach(options) { option in
                ForecastModelTile(
                    title: option.shortName,
                    subtitle: modelsWithoutData.contains(option.identifier) ? String(localized: "No data") : option.resolution ?? "",
                    isSelected: isSelected(option.identifier),
                    isLocked: isLocked(option.identifier),
                    accentColor: theme.accentColor
                ) {
                    toggle(option.identifier)
                }
                .disabled(isSelectionBusy)
                .help(option.fullName)
                .accessibilityLabel(option.fullName)
            }
        }
    }

#if os(tvOS)
    private var modelList: some View {
        VStack(spacing: 0) {
            ForecastModelSelectionList(
                models: options.map { ForecastModelOption(identifier: $0.identifier, name: $0.fullName) },
                selectedModelIDs: Set(selectedModelIDs),
                minimumSelectionCount: 1,
                showsDividers: true,
                onToggle: onToggle
            )
            .disabled(isUpdating)
        }
        .font(.subheadline)
        .padding(.vertical, 5)
        .padding(.horizontal, 10)
        .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 10))
    }
#endif

    static func shortName(_ name: String) -> String {
        let trimmed = name.replacing(/\s*[0-9]+(?:[.,][0-9]+)?\s*km\b.*$/, with: "")
            .trimmingCharacters(in: .whitespaces)
        return trimmed.isEmpty ? name : trimmed
    }

    static func resolution(_ name: String) -> String? {
        guard let match = name.firstMatch(of: /([0-9]+(?:[.,][0-9]+)?)\s*km/) else { return nil }
        return "\(match.1) km"
    }
}

private struct ForecastModelChoice: Identifiable {
    let identifier: String
    let fullName: String
    let shortName: String
    let resolution: String?

    var id: String { identifier }
}

private struct ForecastModelChip: View {
    let title: String
    let systemImage: String?
    let isSelected: Bool
    let isLocked: Bool
    let accentColor: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 5) {
                if isSelected {
                    Image(systemName: "checkmark")
                        .font(.caption.bold())
                } else if let systemImage {
                    Image(systemName: systemImage)
                        .font(.caption)
                }
                Text(title)
                    .lineLimit(1)
            }
            .font(.subheadline.weight(.medium))
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .foregroundStyle(isSelected ? Color.white : Color.primary)
            .background {
                Capsule().fill(isSelected ? accentColor : Color.primary.opacity(0.08))
            }
            .overlay {
                Capsule().strokeBorder(Color.primary.opacity(isSelected ? 0 : 0.12))
            }
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .opacity(isLocked ? 0.7 : 1)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .sensoryFeedback(.selection, trigger: isSelected)
    }
}

private struct ForecastModelTile: View {
    let title: String
    let subtitle: String
    let isSelected: Bool
    let isLocked: Bool
    let accentColor: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 4) {
                Text(title)
                    .font(.headline)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Text(subtitle)
                    .font(.subheadline)
                    .opacity(0.8)
            }
            .frame(maxWidth: .infinity, minHeight: 58)
            .padding(.horizontal, 8)
            .foregroundStyle(isSelected ? Color.white : Color.primary)
            .background {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(isSelected ? accentColor : Color.primary.opacity(0.08))
            }
            .overlay(alignment: .topTrailing) {
                if isSelected {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.caption)
                        .padding(6)
                        .foregroundStyle(.white)
                }
            }
            .contentShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(.plain)
        .opacity(isLocked ? 0.7 : 1)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#if DEBUG
#Preview("Forecast grid model selector") {
    ForecastGridModelSelector(
        modelSummaryTitle: "Forecast models (2)",
        modelIDs: ["3", "4", "28"],
        selectedModelIDs: ["3", "28"],
        modelNamesByID: [
            "3": "GFS 13 km",
            "4": "ICON 13 km",
            "28": "ECMWF 9 km"
        ],
        onToggle: { _ in }
    )
    .padding()
}
#endif
#endif
