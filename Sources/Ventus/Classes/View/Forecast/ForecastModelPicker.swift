//
//  ForecastModelPicker.swift
//  Ventus
//
//  Created by Javier on 23/07/2026.
//  Copyright © 2026 Ventus. All rights reserved.

#if !os(watchOS)
import SwiftUI

public struct ForecastModelPicker: View {
    let spotID: String
    let selectedModelIDs: Set<String>
    let usableModelIDs: Set<String>
    let isProUser: Bool
    let onModelSelected: ([String]) -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.ventusTheme) private var theme
    @Environment(\.colorScheme) private var colorScheme
    @StateObject private var viewModel: ForecastModelPickerViewModel

    public init(
        forecastService: ForecastWindguruProtocol,
        spotID: String,
        selectedModelIDs: Set<String>,
        usableModelIDs: Set<String> = [],
        isProUser: Bool = false,
        onModelSelected: @escaping ([String]) -> Void
    ) {
        _viewModel = StateObject(wrappedValue: ForecastModelPickerViewModel(forecastService: forecastService, selectedModelIDs: selectedModelIDs))
        self.spotID = spotID
        self.selectedModelIDs = selectedModelIDs
        self.usableModelIDs = usableModelIDs
        self.isProUser = isProUser
        self.onModelSelected = onModelSelected
    }

    public var body: some View {
        NavigationStack {
            Group {
                if viewModel.isLoading {
                    ProgressView("Loading forecast models…")
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else if let errorMessage = viewModel.errorMessage {
                    ContentUnavailableView("Models unavailable", systemImage: "exclamationmark.triangle", description: Text(errorMessage))
                } else if viewModel.models.isEmpty {
                    ContentUnavailableView("No forecast models", systemImage: "cpu")
                } else {
                    ScrollView {
                        content
                            .frame(maxWidth: 760, alignment: .leading)
                            .padding(.horizontal, horizontalPadding)
                            .padding(.vertical, 12)
                            .frame(maxWidth: .infinity)
                    }
                }
            }
            .navigationTitle("Forecast models")
#if os(iOS)
            .navigationBarTitleDisplayMode(.large)
#endif
#if !os(tvOS)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", action: commit)
                        .disabled(viewModel.selectedIDs.isEmpty)
                }
                ToolbarItem(placement: .primaryAction) {
                    VentusGuideButton(.models)
                        .labelStyle(.iconOnly)
                }
            }
#endif
            .task {
                await viewModel.loadModels(spotID: spotID, selectedModelIDs: selectedModelIDs, usableModelIDs: usableModelIDs, isProUser: isProUser)
            }
        }
    }

    private var horizontalPadding: CGFloat {
#if os(tvOS)
        72
#else
        16
#endif
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 20) {
            VStack(alignment: .leading, spacing: 12) {
                Text("Choose the models used in your weather forecast.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                HStack {
                    Text("\(viewModel.selectedIDs.count) of \(viewModel.models.count) selected")
                        .font(.headline)
                        .foregroundStyle(theme.accentColor)
                        .contentTransition(.numericText())
                    Spacer()
                    Button(viewModel.allSelected ? "Deselect all" : "Select all") {
                        withAnimation(.easeInOut(duration: 0.15)) {
                            if viewModel.allSelected { viewModel.deselectAll() } else { viewModel.selectAll() }
                        }
                    }
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.accentColor)
                    .buttonStyle(.borderless)
                }
            }

            ForEach(sections, id: \.symbol) { section in
                VStack(alignment: .leading, spacing: 10) {
                    if sections.count > 1 {
                        HStack {
                            Label(section.title, systemImage: section.symbol)
                                .font(.headline)
                            Spacer()
                            Text(verbatim: "\(section.models.filter { viewModel.selectedIDs.contains($0.identifier) }.count)/\(section.models.count)")
                                .font(.subheadline.monospacedDigit())
                                .foregroundStyle(.secondary)
                        }
                    }
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: tileMinimumWidth), spacing: 10)], spacing: 10) {
                        ForEach(section.models) { model in
                            ForecastModelTile(
                                model: model,
                                isSelected: viewModel.selectedIDs.contains(model.identifier)
                            ) {
                                withAnimation(.easeInOut(duration: 0.15)) { viewModel.toggle(model.identifier) }
                            }
                        }
                    }
                }
            }

            Divider()

            Button {
                withAnimation(.easeInOut(duration: 0.15)) { viewModel.resetToDefaults() }
            } label: {
                Label("Reset to defaults", systemImage: "arrow.counterclockwise")
                    .font(.body.weight(.medium))
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 14)
                    .background(tileBackground, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            }
            .buttonStyle(.plain)
            .foregroundStyle(theme.accentColor)
            .disabled(viewModel.isDefaultSelection)

            Text(statusText)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity)

#if os(tvOS)
            HStack(spacing: 28) {
                Button("Cancel") { dismiss() }
                Spacer()
                Button("Done", action: commit)
                    .disabled(viewModel.selectedIDs.isEmpty)
            }
            .font(.headline)
#endif
        }
    }

    private var statusText: LocalizedStringKey {
        if viewModel.selectedIDs.isEmpty { return "Select at least one model." }
        return viewModel.hasChanges ? "Tap Done to update the forecast." : "Your selection is up to date."
    }

    private var tileMinimumWidth: CGFloat {
#if os(tvOS)
        300
#else
        150
#endif
    }

    private var tileBackground: AnyShapeStyle {
        theme.usesMaterial ? AnyShapeStyle(.thinMaterial) : AnyShapeStyle(Color.primary.opacity(colorScheme == .dark ? 0.1 : 0.04))
    }

    private struct ModelSection {
        let title: LocalizedStringKey
        let symbol: String
        let models: [ForecastModelOption]
    }

    private var sections: [ModelSection] {
        let marine = viewModel.models.filter(Self.isMarine)
        let atmospheric = viewModel.models.filter { !Self.isMarine($0) }
        guard !marine.isEmpty, !atmospheric.isEmpty else {
            return [ModelSection(title: "Forecast models", symbol: "cpu", models: viewModel.models)]
        }
        return [
            ModelSection(title: "Atmospheric models", symbol: "cloud.sun", models: atmospheric),
            ModelSection(title: "Marine models", symbol: "water.waves", models: marine)
        ]
    }

    private static func isMarine(_ model: ForecastModelOption) -> Bool {
        model.name.range(of: #"wave|\bwam\b|-wam|mfwam|gdwps|ww3|swan"#, options: [.regularExpression, .caseInsensitive]) != nil
    }

    private func commit() {
        guard !viewModel.selectedIDs.isEmpty else { return }
        if viewModel.hasChanges {
            onModelSelected(viewModel.selectedIDs.sorted())
        } else {
            dismiss()
        }
    }
}

private struct ForecastModelTile: View {
    let model: ForecastModelOption
    let isSelected: Bool
    let action: () -> Void

    @Environment(\.ventusTheme) private var theme
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        Button(action: action) {
            HStack(alignment: .top, spacing: 8) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(ForecastGridModelSelector.shortName(model.name))
                        .font(.headline)
                        .foregroundStyle(isSelected ? theme.accentColor : .primary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                    if let resolution = ForecastGridModelSelector.resolution(model.name) {
                        Text("\(resolution) resolution")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)
                    }
                }
                Spacer(minLength: 0)
                Image(systemName: isSelected ? "checkmark.circle.fill" : "circle.fill")
                    .font(.title3)
                    .foregroundStyle(isSelected ? theme.accentColor : Color.secondary.opacity(0.35))
                    .contentTransition(.symbolEffect(.replace))
            }
            .padding(14)
            .frame(maxWidth: .infinity, minHeight: 76, alignment: .topLeading)
            .background {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(isSelected ? AnyShapeStyle(theme.accentColor.opacity(colorScheme == .dark ? 0.25 : 0.14)) : AnyShapeStyle(Color.primary.opacity(colorScheme == .dark ? 0.08 : 0.03)))
            }
            .overlay {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .stroke(isSelected ? theme.accentColor : Color.primary.opacity(0.12), lineWidth: isSelected ? 1.5 : 1)
            }
            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
#if os(tvOS)
        .buttonStyle(.card)
#else
        .buttonStyle(.plain)
#endif
        .accessibilityLabel(model.name)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#if DEBUG
#Preview("Forecast model picker") {
    ForecastModelPicker(
        forecastService: ForecastWindguruMockup(),
        spotID: SavedMapLocationStore.primarySpotID,
        selectedModelIDs: [],
        usableModelIDs: [],
        isProUser: true,
        onModelSelected: { _ in }
    )
}
#endif
#endif
