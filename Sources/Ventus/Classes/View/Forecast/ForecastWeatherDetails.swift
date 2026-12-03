//
//  ForecastWeatherDetails.swift
//  VentusPackage
//
//  Created by Javier on 30/07/2026.
//

#if !os(watchOS)
import SwiftUI

/// The spot's local daylight bounds, shown prominently in the dashboard.
public struct ForecastDaylightSummary: View {
    @Environment(\.ventusTheme) private var theme
    public let forecast: SpotForecast
    public let selectedHour: String?

    public init(forecast: SpotForecast, selectedHour: String? = nil) {
        self.forecast = forecast
        self.selectedHour = selectedHour
    }

    public var body: some View {
        if let sunrise = forecast.sunrise,
           let sunset = forecast.sunset {
            let moon = ForecastMoonCalendar.info(for: forecast, on: forecast.forecastDate(hour: selectedHour) ?? .now)
            HStack(alignment: .top, spacing: 0) {
                item(symbol: "sunrise.fill", value: sunrise, caption: "Sunrise")
                separator
                item(symbol: "sunset.fill", value: sunset, caption: "Sunset")
                if let moon {
                    separator
                    phaseItem(moon)
                    if let moonrise = moon.moonrise {
                        separator
                        item(symbol: "moonrise.fill", value: moonrise.formatted(date: .omitted, time: .shortened), caption: "Moonrise")
                    }
                    if let moonset = moon.moonset {
                        separator
                        item(symbol: "moonset.fill", value: moonset.formatted(date: .omitted, time: .shortened), caption: "Moonset")
                    }
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(.vertical, 12)
            .padding(.horizontal, 6)
            .frame(maxWidth: .infinity)
            .background {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(theme.usesMaterial ? AnyShapeStyle(.thinMaterial) : AnyShapeStyle(theme.accentColor.opacity(0.10)))
            }
            .ventusGlassEffect(theme: theme, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .accessibilityElement(children: .combine)
            .accessibilityIdentifier("forecast.daylight")
        }
    }

    private var separator: some View {
        Rectangle()
            .fill(theme.accentColor.opacity(0.25))
            .frame(width: 1)
            .padding(.vertical, 6)
    }

    private func item(symbol: String, value: String, caption: LocalizedStringKey) -> some View {
        VStack(spacing: 3) {
            Image(systemName: symbol)
                .font(.title3)
                .symbolRenderingMode(.hierarchical)
                .foregroundStyle(theme.accentColor)
                .frame(height: 26)
            Text(value)
                .font(.subheadline.weight(.semibold))
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(caption)
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 2)
    }

    private func phaseItem(_ moon: ForecastMoonInfo) -> some View {
        VStack(spacing: 3) {
            Image(systemName: moon.symbolName)
                .font(.title3)
                .foregroundStyle(theme.accentColor)
                .frame(height: 26)
            Text(moon.phaseName)
                .font(.caption.weight(.semibold))
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .minimumScaleFactor(0.6)
                .fixedSize(horizontal: false, vertical: true)
            Text(moon.illuminationText)
                .font(.caption)
                .foregroundStyle(.secondary)
                .monospacedDigit()
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
        .layoutPriority(1)
        .padding(.horizontal, 2)
    }
}

public struct ForecastWeatherDetails: View {
    @Environment(\.ventusTheme) private var theme
    public let forecast: SpotForecast
    public let selectedHour: String?
    @Binding public var waveHeightUnit: WaveHeightUnit
    @Binding public var precipitationUnit: PrecipitationUnit
    @Binding public var freezingLevelUnit: FreezingLevelUnit
    @Binding public var pressureUnit: PressureUnit
    public let modelForecasts: [SpotForecast]
    public let modelNamesByID: [String: String]
    public let isModelComparisonEnabled: Bool
    @State private var showsCloudLayers = false
    @Environment(\.forecastDetailRowSpacing) private var rowSpacing

    public init(
        forecast: SpotForecast,
        selectedHour: String?,
        waveHeightUnit: Binding<WaveHeightUnit>,
        precipitationUnit: Binding<PrecipitationUnit>,
        freezingLevelUnit: Binding<FreezingLevelUnit>,
        pressureUnit: Binding<PressureUnit>,
        modelForecasts: [SpotForecast] = [],
        modelNamesByID: [String: String] = [:],
        isModelComparisonEnabled: Bool = false
    ) {
        self.forecast = forecast
        self.selectedHour = selectedHour
        _waveHeightUnit = waveHeightUnit
        _precipitationUnit = precipitationUnit
        _freezingLevelUnit = freezingLevelUnit
        _pressureUnit = pressureUnit
        self.modelForecasts = modelForecasts
        self.modelNamesByID = modelNamesByID
        self.isModelComparisonEnabled = isModelComparisonEnabled
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: rowSpacing) {
            cloudCover(
                total: weather?.cloudCoverTotal(hh: hour),
                high: weather?.cloudCoverHigh(hh: hour),
                mid: weather?.cloudCoverMid(hh: hour),
                low: weather?.cloudCoverLow(hh: hour)
            )
            sourceRows { percent($0.forecast?.cloudCoverTotal(hh: hour)) }
            relativeHumidity(weather?.relativeHumidity(hh: hour))
            sourceRows { percent($0.forecast?.relativeHumidity(hh: hour)) }
            waveRows
            precipitationRow
            sourceRows { precipitation(for: $0.forecast) }
            freezingLevelRow
            sourceRows { freezingLevel(for: $0.forecast) }
            pressureRow
            sourceRows { pressure(for: $0.forecast) }
        }
        .font(.body)
        .labelStyle(ForecastDetailLabelStyle())
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var hour: String? { selectedHour ?? forecast.currentForecastHour }
    private var weather: Forecast? { forecast.forecast }

    private var precipitationRow: some View {
        ForecastUnitSelector(
            "Precipitation unit",
            selection: $precipitationUnit,
            unitTitle: \.label
        ) {
            LabeledContent {
                HStack(spacing: 6) {
                    precipitationIndicator
                    Text(precipitation)
                }
            } label: {
                Label("Precipitation", systemImage: "cloud.rain")
                    .foregroundStyle(theme.accentColor)
            }
        }
    }

    @ViewBuilder private var waveRows: some View {
        if let waveHeight = weather?.waveHeight(hh: hour) {
            ForecastUnitSelector(
                "Wave height unit",
                selection: $waveHeightUnit,
                unitTitle: \.label
            ) {
                LabeledContent { Text(waveHeightText(waveHeight)) } label: {
                    Label("Wave", systemImage: "water.waves")
                        .foregroundStyle(theme.accentColor)
                }
            }
        }

        if let period = weather?.wavePeriod(hh: hour) {
            LabeledContent { Text("\(period.forecastFormatted()) s") } label: {
                Label("Wave period", systemImage: "waveform")
            }
        }

        if let direction = weather?.waveDirection(hh: hour) {
            LabeledContent {
                Image(systemName: "arrow.right")
                    .rotationEffect(.degrees(direction))
                    .accessibilityLabel("\(Int(direction.rounded())) degrees")
            } label: {
                Label("Wave direction", systemImage: "arrow.triangle.turn.up.right.diamond")
            }
        }
    }

    private var freezingLevelRow: some View {
        ForecastUnitSelector(
            "Freezing level unit",
            selection: $freezingLevelUnit,
            unitTitle: \.label
        ) {
            LabeledContent { Text(freezingLevel) } label: {
                Label("Freezing level", systemImage: "ruler")
                    .foregroundStyle(theme.accentColor)
            }
        }
    }

    private var pressureRow: some View {
        ForecastUnitSelector(
            "Pressure unit",
            selection: $pressureUnit,
            unitTitle: \.label
        ) {
            LabeledContent { Text(pressure) } label: {
                Label("Sea level pressure", systemImage: "gauge.medium")
                    .foregroundStyle(theme.accentColor)
            }
        }
    }

    private func cloudCover(total: Int?, high: Int?, mid: Int?, low: Int?) -> some View {
        LabeledContent {
            if showsCloudLayers {
                HStack(alignment: .bottom, spacing: 8) {
                    cloudColumn("High", value: high)
                    cloudColumn("Mid", value: mid)
                    cloudColumn("Low", value: low)
                }
                .frame(maxWidth: 180)
            } else {
                Text(percent(total))
                    .monospacedDigit()
            }
        } label: {
            Button {
                showsCloudLayers.toggle()
            } label: {
                Label("Cloud cover", systemImage: "cloud.fill")
                    .foregroundStyle(theme.accentColor)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Cloud cover")
            .accessibilityHint(showsCloudLayers ? "Shows total cloud cover" : "Shows high, mid, and low cloud cover")
        }
    }

    private func relativeHumidity(_ value: Int?) -> some View {
        LabeledContent {
            HStack(spacing: 8) {
                ProgressView(value: Double(min(max(value ?? 0, 0), 100)), total: 100)
                    .tint(.cyan)
                    .frame(minWidth: 40, idealWidth: 120, maxWidth: 120)
                Text(percent(value)).monospacedDigit().frame(minWidth: 40, alignment: .trailing)
            }
        } label: {
            Label("Relative humidity", systemImage: "humidity")
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
    }

    private func cloudColumn(_ title: String, value: Int?) -> some View {
        VStack(spacing: 4) {
            Text(title).font(.caption2).foregroundStyle(.secondary)
            Text(percent(value)).monospacedDigit().frame(maxWidth: .infinity).padding(.vertical, 4)
                .background(Color.gray.opacity(0.12 + Double(min(max(value ?? 0, 0), 100)) / 100 * 0.48))
                .clipShape(.rect(cornerRadius: 4))
        }
        .frame(maxWidth: .infinity)
    }

    private var precipitation: String {
        precipitation(for: weather)
    }

    private func precipitation(for source: Forecast?) -> String {
        let millimeters = source?.precipitation(hh: hour) ?? source?.precipitation1(hh: hour) ?? 0
        let converted = Precipitation(millimeters: millimeters).value(in: precipitationUnit)
        return "\(converted.formatted(.number.precision(.fractionLength(0)))) \(precipitationUnit.label)"
    }

    @ViewBuilder private var precipitationIndicator: some View {
        let dropCount = precipitationValue > 0 ? min(max(Int(ceil(precipitationValue / 2)), 1), 4) : 0
        let phase = forecast.precipitationPhase(hh: hour)
        if precipitationValue > 0, phase == .snow {
            Image(systemName: "snowflake").foregroundStyle(.cyan).accessibilityLabel("Snow")
        } else if precipitationValue > 0, phase == .sleet {
            Image(systemName: "cloud.sleet.fill").foregroundStyle(.cyan).accessibilityLabel("Sleet")
        } else if dropCount > 0 {
            HStack(spacing: 2) {
                ForEach(0..<dropCount, id: \.self) { _ in Image(systemName: "drop.fill") }
            }
            .foregroundStyle(.blue)
            .accessibilityLabel("Precipitation intensity \(dropCount) of 4")
        }
    }

    private var precipitationValue: Double { weather?.precipitation(hh: hour) ?? weather?.precipitation1(hh: hour) ?? 0 }
    private var freezingLevel: String {
        freezingLevel(for: weather)
    }
    private func freezingLevel(for source: Forecast?) -> String {
        guard let value = source?.freezingLevelHeightInMeters(hh: hour) else { return "—" }
        return "\(FreezingLevel(meters: value).value(in: freezingLevelUnit).formatted(.number.precision(.fractionLength(0)))) \(freezingLevelUnit.label)"
    }
    private var pressure: String {
        pressure(for: weather)
    }
    private func pressure(for source: Forecast?) -> String {
        guard let value = source?.seaLevelPressure(hh: hour) else { return "—" }
        let precision = pressureUnit == .inchesOfMercury ? 2 : 0
        return "\(AtmosphericPressure(hectopascals: value).value(in: pressureUnit).forecastFormatted(precision: precision)) \(pressureUnit.label)"
    }
    private func waveHeightText(_ height: Double) -> String {
        "\(WaveHeight(meters: height).value(in: waveHeightUnit).formatted(.number.precision(.fractionLength(1)))) \(waveHeightUnit.label)"
    }
    private func percent(_ value: Int?) -> String { value.map { "\($0)%" } ?? "—" }

    private func sourceRows(value: @escaping (SpotForecast) -> String) -> some View {
        ForecastModelSourceRows(
            forecasts: modelForecasts,
            modelNamesByID: modelNamesByID,
            isEnabled: isModelComparisonEnabled,
            sourceValue: value
        )
    }
}
@MainActor
private enum ForecastComponentPreviewData {
    static let forecast = ForecastWindguruMockup().dashboardPreviewForecast
}

@MainActor
private struct ForecastComponentPreview<Content: View>: View {
    let content: (SpotForecast, String?) -> Content
    @ViewBuilder var body: some View {
        if let forecast = ForecastComponentPreviewData.forecast {
            content(forecast, "29").padding()
        } else {
            ContentUnavailableView("Preview forecast unavailable", systemImage: "exclamationmark.triangle")
        }
    }
}

#Preview("Weather details") { ForecastComponentPreview { forecast, hour in ForecastWeatherDetails(forecast: forecast, selectedHour: hour, waveHeightUnit: .constant(.meters), precipitationUnit: .constant(.millimeters), freezingLevelUnit: .constant(.meters), pressureUnit: .constant(.hectopascals)) } }

#endif
