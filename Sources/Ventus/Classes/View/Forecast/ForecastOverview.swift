//
//  ForecastOverview.swift
//  VentusPackage
//
//  Created by Javier on 30/07/2026.
//  

#if !os(watchOS)
import SwiftUI

public struct ForecastOverview: View {
    @Environment(\.ventusTheme) private var theme
    public let forecast: SpotForecast
    public let selectedHour: String?
    public let coordinateLocationName: String?
    public let modelForecasts: [SpotForecast]
    public let modelNamesByID: [String: String]
    public let isModelComparisonEnabled: Bool
    public let showsLocationHeader: Bool
    public let showsModelSummary: Bool
    public let isCompact: Bool
    @Binding public var temperatureUnit: TemperatureUnit
    @State private var showsTemperatureSources = false
    @AppStorage(ForecastPrecipitationPreferences.agreementKey, store: ForecastPrecipitationPreferences.store)
    private var showsRainAgreement = false
    private let onSelectLocation: () -> Void
    private let onSelectModel: () -> Void
    private let onShowMap: () -> Void
    private let onLocationVisibilityChange: ((Bool) -> Void)?
    private let modelInfoURL: URL

    public init(
        forecast: SpotForecast,
        selectedHour: String?,
        temperatureUnit: Binding<TemperatureUnit>,
        coordinateLocationName: String? = nil,
        modelForecasts: [SpotForecast] = [],
        modelNamesByID: [String: String] = [:],
        isModelComparisonEnabled: Bool = false,
        showsLocationHeader: Bool = true,
        showsModelSummary: Bool = true,
        isCompact: Bool = false,
        modelInfoURL: URL = URL(string: "https://www.windguru.cz/help.php?sec=models")!,
        onSelectLocation: @escaping () -> Void,
        onSelectModel: @escaping () -> Void,
        onShowMap: @escaping () -> Void = {},
        onLocationVisibilityChange: ((Bool) -> Void)? = nil
    ) {
        self.forecast = forecast
        self.selectedHour = selectedHour
        self.coordinateLocationName = coordinateLocationName
        self.modelForecasts = modelForecasts
        self.modelNamesByID = modelNamesByID
        self.isModelComparisonEnabled = isModelComparisonEnabled
        self.showsLocationHeader = showsLocationHeader
        self.showsModelSummary = showsModelSummary
        self.isCompact = isCompact
        _temperatureUnit = temperatureUnit
        self.modelInfoURL = modelInfoURL
        self.onSelectLocation = onSelectLocation
        self.onSelectModel = onSelectModel
        self.onShowMap = onShowMap
        self.onLocationVisibilityChange = onLocationVisibilityChange
    }

    public var body: some View {
        if isCompact {
            compactBody
        } else {
            heroBody
        }
    }

    private var heroBody: some View {
        VStack(spacing: 18) {
            VStack(spacing: 6) {
                if showsLocationHeader {
                    ForecastLocationHeader(
                        locationName: locationName,
                        onSelectLocation: onSelectLocation,
                        onShowMap: onShowMap
                    )
                    .onScrollVisibilityChange(threshold: 0.2) { isVisible in
                        onLocationVisibilityChange?(isVisible)
                    }
                    if forecast.isCoordinateLocation {
                        Text(forecast.coordinateSummary)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                }
                HStack(spacing: 10) {
                    if showsModelSummary {
                        ForecastModelSummary(
                            title: forecast.forecast?.modelName ?? "Forecast model",
                            modelInfoURL: modelInfoURL,
                            models: modelForecasts,
                            modelNamesByID: modelNamesByID,
                            onSelect: onSelectModel
                        )
                        heroSeparator(height: 18)
                    }
                    Text(forecast.forecast?.cadenceDescription ?? "Forecast cadence unavailable")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .lineLimit(1)
                .minimumScaleFactor(0.75)
            }

            HStack(spacing: 14) {
                Image(systemName: forecast.weatherSymbolName(hour: selectedHour))
                    .font(.system(size: 44))
                    .symbolRenderingMode(.hierarchical)
                heroSeparator(height: 56)
                ForecastUnitSelector(
                    "Temperature unit",
                    selection: $temperatureUnit,
                    unitTitle: \.label
                ) {
                    HStack(spacing: 4) {
                        ThermalLabel(temperature, celsius: currentCelsius)
                        Text(temperatureUnit.label)
                    }
                    .font(.system(size: 48, weight: .semibold))
                    .foregroundStyle(theme.accentColor)
                    .lineLimit(1)
                    .fixedSize()
                }
                .layoutPriority(1)
                .accessibilityLabel("Temperature")
                if supportsModelComparison {
                    Button("Compare temperature", systemImage: showsTemperatureSources ? "rectangle.compress.vertical" : "rectangle.expand.vertical") {
                        showsTemperatureSources.toggle()
                    }
                    .labelStyle(.iconOnly)
                    .foregroundStyle(theme.accentColor)
                }
            }

            if let range = dailyTemperatureRange {
                dailyTemperatureLabels(range)
                    .padding(.top, -8)
            }

            if precipitationAgreement != nil || realTemperature != nil {
                HStack(spacing: 18) {
                    if let precipitationAgreement {
                        Label(String(format: "%lld%% of models".localized, precipitationAgreement.percentage), systemImage: "cloud.rain.fill")
                            .font(.title3.weight(.semibold))
                            .foregroundStyle(.cyan.opacity(precipitationAgreement.isLow ? 0.7 : 1))
                            .accessibilityLabel(precipitationAgreement.accessibilityLabel)
                    }
                    if precipitationAgreement != nil, realTemperature != nil {
                        heroSeparator(height: 28)
                    }
                    if let realTemperature {
                        feelsLike(realTemperature)
                    }
                }
            }

            if showsTemperatureSources {
                ForEach(Array(modelForecasts.enumerated()), id: \.offset) { _, source in
                    HStack {
                        Label(modelName(for: source), systemImage: "cpu")
                            .foregroundStyle(.secondary)
                        Spacer()
                        Text(temperature(for: source)).monospacedDigit()
                    }
                    .font(.caption)
                }
            }
        }
        .frame(maxWidth: .infinity)
    }

    private func heroSeparator(height: CGFloat) -> some View {
        Rectangle()
            .fill(Color.secondary.opacity(0.35))
            .frame(width: 1, height: height)
    }

    private func feelsLike(_ value: String) -> some View {
        let palette = TemperatureColorScale.palette(forCelsius: realTemperatureCelsius)
        return HStack(spacing: 6) {
            Image(systemName: "thermometer.variable.and.figure")
                .symbolRenderingMode(.palette)
                .foregroundStyle(palette.primary, palette.secondary)
                .font(.title3)
            Text("Feels like")
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.title3.weight(.semibold))
                .foregroundStyle(theme.accentColor)
                .monospacedDigit()
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Real temperature \(value)")
    }

    private var compactBody: some View {
        VStack(spacing: isCompact ? 6 : 16) {
            VStack(spacing: 4) {
                if showsLocationHeader {
                    ForecastLocationHeader(
                        locationName: locationName,
                        onSelectLocation: onSelectLocation,
                        onShowMap: onShowMap
                    )

                    if forecast.isCoordinateLocation {
                        Text(forecast.coordinateSummary)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }

                if showsModelSummary {
                    ForecastModelSummary(
                        title: forecast.forecast?.modelName ?? "Forecast model",
                        modelInfoURL: modelInfoURL,
                        models: modelForecasts,
                        modelNamesByID: modelNamesByID,
                        onSelect: onSelectModel
                    )
                }

                Text(forecast.forecast?.cadenceDescription ?? "Forecast cadence unavailable")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Image(systemName: forecast.weatherSymbolName(hour: selectedHour))
            .font(.system(size: isCompact ? 20 : 42))
            .symbolRenderingMode(.hierarchical)

            if let precipitationAgreement {
                Label("\(precipitationAgreement.percentage)%", systemImage: "cloud.rain.fill")
                    .font(isCompact ? .caption2.weight(.semibold) : .subheadline.weight(.semibold))
                    .foregroundStyle(.cyan.opacity(precipitationAgreement.isLow ? 0.7 : 1))
                    .accessibilityLabel(precipitationAgreement.accessibilityLabel)
            }

            VStack(spacing: isCompact ? 2 : 8) {
                HStack(spacing: isCompact ? 6 : 12) {
                    ForecastUnitSelector(
                        "Temperature unit",
                        selection: $temperatureUnit,
                        unitTitle: \.label
                    ) {
                        HStack(spacing: isCompact ? 3 : 6) {
                            ThermalLabel(temperature, celsius: currentCelsius)
                            Text(temperatureUnit.label)
                        }
                        .font(.system(size: isCompact ? 22 : 44, weight: .semibold))
                        .foregroundStyle(theme.accentColor)
                    }
                    .accessibilityLabel("Temperature")

                    if let range = dailyTemperatureRange {
                        dailyTemperatureLabels(range)
                    }

                    if supportsModelComparison {
                        Button("Compare temperature", systemImage: showsTemperatureSources ? "rectangle.compress.vertical" : "rectangle.expand.vertical") {
                            showsTemperatureSources.toggle()
                        }
                        .labelStyle(.iconOnly)
                        .foregroundStyle(theme.accentColor)
                    }
                }

                if let realTemperature {
                    RealTemperatureLabel(realTemperature, celsius: realTemperatureCelsius)
                        .font(isCompact ? .caption.weight(.medium) : .title3.weight(.medium))
                        .foregroundStyle(theme.accentColor)
                        .accessibilityLabel("Real temperature")
                }

                if showsTemperatureSources {
                    ForEach(Array(modelForecasts.enumerated()), id: \.offset) { _, source in
                        HStack {
                            Label(modelName(for: source), systemImage: "cpu")
                                .foregroundStyle(.secondary)
                            Spacer()
                            Text(temperature(for: source)).monospacedDigit()
                        }
                        .font(.caption)
                    }
                }
            }
        }
    }

    private var currentCelsius: Double {
        let hour = selectedHour ?? forecast.currentForecastHour
        return forecast.forecast?.temperature(hh: hour) ?? forecast.forecast?.temperatureReal(hh: hour) ?? 0
    }

    private var precipitationAgreement: ForecastPrecipitationAgreement? {
        guard showsRainAgreement else { return nil }
        return modelForecasts.precipitationAgreement(hour: selectedHour ?? forecast.currentForecastHour, relativeTo: forecast)
    }

    private var temperature: String {
        temperatureValue(for: forecast)
    }

    private func temperature(for source: SpotForecast) -> String {
        "\(temperatureValue(for: source))\(temperatureUnit.label)"
    }

    private func temperatureValue(for source: SpotForecast) -> String {
        let hour = selectedHour ?? source.currentForecastHour
        guard let value = source.forecast?.temperature(hh: hour) ?? source.forecast?.temperatureReal(hh: hour) else { return "—" }
        return Temperature(celsius: value).value(in: temperatureUnit).forecastFormatted(precision: 0)
    }

    private var realTemperature: String? {
        let hour = selectedHour ?? forecast.currentForecastHour
        guard let value = forecast.forecast?.temperatureReal(hh: hour) else { return nil }
        return Temperature(celsius: value).value(in: temperatureUnit).forecastFormatted(precision: 0)
    }

    private var realTemperatureCelsius: Double {
        let hour = selectedHour ?? forecast.currentForecastHour
        return forecast.forecast?.temperatureReal(hh: hour) ?? 0
    }

    private var dailyTemperatureRange: (low: Double, high: Double)? {
        forecast.dailyTemperatureRange(hour: selectedHour)
    }

    @ViewBuilder
    private func dailyTemperatureLabels(_ dayRange: (low: Double, high: Double)) -> some View {
        HStack(spacing: isCompact ? 4 : 14) {
            Label(
                Temperature(celsius: dayRange.low).value(in: temperatureUnit).forecastFormatted(precision: 0),
                systemImage: "thermometer.low"
            )
            Label(
                Temperature(celsius: dayRange.high).value(in: temperatureUnit).forecastFormatted(precision: 0),
                systemImage: "thermometer.high"
            )
        }
        .font(isCompact ? .caption2 : .title3)
        .foregroundStyle(.secondary)
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Daily low \(dayRange.low.forecastFormatted(precision: 0)), high \(dayRange.high.forecastFormatted(precision: 0)).")
    }

    private var supportsModelComparison: Bool { isModelComparisonEnabled && modelForecasts.count > 1 }

    private func modelName(for source: SpotForecast) -> String {
        guard let identifier = source.model else { return source.forecast?.modelName ?? "Forecast model" }
        return modelNamesByID[identifier] ?? source.forecast?.modelName ?? "Model \(identifier)"
    }

    private var locationName: String {
        forecast.locationDisplayName(coordinateLocationName: coordinateLocationName)
    }
}

#Preview("Forecast overview") {
    if let forecast = ForecastWindguruMockup().dashboardPreviewForecast {
        ForecastOverview(
            forecast: forecast,
            selectedHour: "29",
            temperatureUnit: .constant(.celsius),
            onSelectLocation: {},
            onSelectModel: {},
            onShowMap: {}
        )
        .padding()
    } else {
        ContentUnavailableView("Preview forecast unavailable", systemImage: "exclamationmark.triangle")
    }
}

#endif
