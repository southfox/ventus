//
//  ForecastModelSummary.swift
//  Ventus package
//
//  Created by Javier Fuchs on 08/02/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if !os(watchOS)
import SwiftUI

struct ForecastModelSummary: View {
    let title: String
    let onSelect: () -> Void
    let modelInfoURL: URL
    let models: [SpotForecast]
    let modelNamesByID: [String: String]
    let isActive: Bool
    @State private var showsInfo = false

    init(
        title: String,
        isActive: Bool = false,
        modelInfoURL: URL = URL(string: "https://www.windguru.cz/help.php?sec=models")!,
        models: [SpotForecast] = [],
        modelNamesByID: [String: String] = [:],
        onSelect: @escaping () -> Void
    ) {
        self.title = title
        self.isActive = isActive
        self.modelInfoURL = modelInfoURL
        self.models = models
        self.modelNamesByID = modelNamesByID
        self.onSelect = onSelect
    }

    var body: some View {
        HStack(spacing: 6) {
            Button(action: onSelect) {
                Label(title, systemImage: "cpu")
                    .font(.headline)
                    .foregroundStyle(isActive ? AnyShapeStyle(.tint) : AnyShapeStyle(.secondary))
            }
            .buttonStyle(.plain)

            Button {
                showsInfo = true
            } label: {
                Image(systemName: "info.circle")
                    .foregroundStyle(.secondary)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("About the forecast models")
            .accessibilityHint("Explains how Ventus combines the models")
#if os(tvOS)
            .sheet(isPresented: $showsInfo) {
                ForecastMixInfoView(models: models, modelNamesByID: modelNamesByID, modelInfoURL: modelInfoURL)
            }
#else
            .popover(isPresented: $showsInfo) {
                ForecastMixInfoView(models: models, modelNamesByID: modelNamesByID, modelInfoURL: modelInfoURL)
                    .presentationDetents([.medium, .large])
            }
#endif
        }
    }
}

struct ForecastMixInfoView: View {
    let models: [SpotForecast]
    let modelNamesByID: [String: String]
    let modelInfoURL: URL
    @Environment(\.dismiss) private var dismiss

    private struct Row: Identifiable {
        let id: Int
        let name: String
        let runDate: Date?
        let share: Double?
    }

    private var rows: [Row] {
        let fineTune = WindguruFineTune.current
        let weights = models.count > 1 ? fineTuneWeights(for: models, fineTune: fineTune) : []
        let total = weights.reduce(0, +)
        return models.enumerated().map { index, source in
            let name = source.model.flatMap { modelNamesByID[$0] } ?? source.forecast?.modelName ?? "Model \(source.model ?? "")"
            let stamp = source.forecast?.initStamp ?? 0
            return Row(
                id: index,
                name: name,
                runDate: stamp > 0 ? Date(timeIntervalSince1970: TimeInterval(stamp)) : nil,
                share: total > 0 ? weights[index] / total : nil
            )
        }
        .sorted { ($0.share ?? 0) > ($1.share ?? 0) }
    }

    var body: some View {
        NavigationStack {
            List {
                if models.count > 1 {
                    Section {
                        Text("Ventus combines the selected models into one forecast with Windguru's default fine-tune. Each hour is a weighted average of the models that have a value for that hour. Ventus uses these weights as Windguru sets them and doesn't change them.")
                        explanation("square.grid.3x3", "Resolution", "Finer models count more: a 3 km model weighs about four times a 13 km one.")
                        explanation("clock.arrow.circlepath", "Freshness", "Older runs count less. A run 12 hours behind the newest weighs half; after \(Int(WindguruFineTune.current.cutoffHours)) hours it is left out.")
                        explanation("slider.horizontal.3", "Preference", "Windguru's own preference for each model, as set in its default fine-tune.")
                        explanation("location.north.line", "Directions and rain", "Wind and wave directions are averaged as vectors. Rain uses the median of the models, and the highest value is kept as the maximum.")
                    } header: {
                        Text("Windguru's default fine-tune")
                    }
                }

                Section {
                    ForEach(rows) { row in
                        HStack(alignment: .firstTextBaseline) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(row.name)
                                    .font(.body.weight(.medium))
                                if let runDate = row.runDate {
                                    Text("Run \(runDate.formatted(.relative(presentation: .named).locale(AppLanguageStore.currentLocale)))")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            Spacer()
                            if let share = row.share {
                                Text(share, format: .percent.precision(.fractionLength(0)).locale(AppLanguageStore.currentLocale))
                                    .font(.body.monospacedDigit().weight(.semibold))
                                    .foregroundStyle(share > 0 ? .primary : .secondary)
                            }
                        }
                        .accessibilityElement(children: .combine)
                    }
                } header: {
                    Text(models.count > 1 ? "Selected models" : "Forecast model")
                } footer: {
                    if models.count > 1 {
                        Text("The share is each model's weight for the newest hours. Hours where a model has no value are shared among the others.")
                            .fixedSize(horizontal: false, vertical: true)
                            .lineLimit(nil)
                    }
                }

                Section {
                    CreditLink(destination: modelInfoURL) {
                        Label("About each model on windguru.cz", systemImage: "safari")
                    }
                }
            }
            .navigationTitle(models.count > 1 ? "Forecast models" : "Forecast model")
#if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
#endif
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .frame(minWidth: 320, idealWidth: 420, idealHeight: 560)
    }

    private func explanation(_ symbol: String, _ title: LocalizedStringKey, _ detail: LocalizedStringKey) -> some View {
        Label {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.subheadline.weight(.semibold))
                Text(detail).font(.subheadline).foregroundStyle(.secondary)
            }
        } icon: {
            Image(systemName: symbol)
        }
    }
}

#Preview("Forecast model summary") {
    ForecastModelSummary(title: "Forecast models (4)") {}
        .padding()
}
#endif
