//
//  ForecastOverviewWidgetView.swift
//  Ventus package
//
//  Created by Javier Fuchs on 08/22/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if canImport(WidgetKit) && !os(watchOS)
import SwiftUI
import WidgetKit

struct ForecastOverviewWidgetView: View, ForecastConditionsCard {
    let entry: ForecastWidgetEntry
    let theme: VentusTheme
    var hourly: ForecastOverviewHourly?
    var temperatureUnit: Binding<TemperatureUnit> = .constant(.celsius)
    var showsInlineDailyTemperatureRange = false
    var usesDailyTable = false
    var showsLocationHeader = true
    var onSelectLocation: () -> Void = {}
    var onShowMap: () -> Void = {}

    @Environment(\.colorScheme) var colorScheme
#if os(iOS)
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.verticalSizeClass) private var verticalSizeClass
#endif

    var body: some View {
        styledContent
            .background { widgetBackground }
    }

    @ViewBuilder private var styledContent: some View {
        Group {
            if let errorMessage = entry.errorMessage {
                errorCard(errorMessage)
            } else {
                content
            }
        }
        .foregroundStyle(theme.primaryTextColor(for: colorScheme))
        .tint(theme.accentColor(for: colorScheme))
        .modifier(ForecastWidgetFontDesign(design: theme.fontDesign))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityDescription)
        .accessibilityHint("Open Ventus for the full forecast.")
        .accessibilityIdentifier("forecast.widget")
    }

    private var stacksSections: Bool {
#if os(iOS)
        horizontalSizeClass == .compact && verticalSizeClass == .regular
#else
        false
#endif
    }

    @ViewBuilder private var content: some View {
        if stacksSections {
            stackedContent
        } else {
            columnContent
        }
    }

    private var columnContent: some View {
        VStack(alignment: .leading, spacing: 16) {
            weatherHeader
            Divider()
            hourlySection
            Divider()
            conditionsSection(columns: 2)
            Divider()
            insightCard
            if usesDailyTable {
                dailyTable(compact: false)
            } else {
                Divider()
                dailySection(columns: 1)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
    }

    private var stackedContent: some View {
        VStack(alignment: .leading, spacing: 16) {
            weatherHeader
            Divider()
            hourlySection
            Divider()
            conditionsSection(columns: 1)
            Divider()
            insightCard
            if usesDailyTable {
                dailyTable(compact: true)
            } else {
                Divider()
                dailySection(columns: 1)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .fixedSize(horizontal: false, vertical: true)
    }

    private func dailyTable(compact: Bool) -> some View {
        ForecastDailyTableView(days: Array(entry.daily.dropFirst().prefix(10)), theme: theme, compact: compact)
    }

    private func dailySection(columns: Int) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Label("10-Day Forecast".localized, systemImage: "calendar")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(theme.accentColor(for: colorScheme))
            dailyForecast(limit: 10, columns: columns)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func conditionsSection(columns: Int) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Label("Conditions", systemImage: "list.bullet.rectangle")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(theme.accentColor(for: colorScheme))
            LazyVGrid(
                columns: Array(repeating: GridItem(.flexible(), spacing: 24, alignment: .leading), count: columns),
                alignment: .leading,
                spacing: 10
            ) {
                conditionRow("Wind", symbol: "wind", value: entry.wind)
                conditionRow("Gusts", symbol: "wind.circle", value: entry.gust)
                conditionRow(
                    "Direction",
                    symbol: "location.north.line",
                    value: "\(WindDirectionDisplayMode.arrow.text(forWindFrom: entry.windDirectionDegrees)) \(Int(entry.windDirectionDegrees.rounded()))°"
                )
                conditionRow("Rain", symbol: "drop.fill", value: entry.rain)
                conditionRow("Humidity", symbol: "humidity", value: entry.humidity)
                conditionRow("Clouds", symbol: "cloud.fill", value: entry.cloudCover)
                conditionRow("Pressure", symbol: "gauge.medium", value: entry.pressure)
                if let windChill = entry.windChill {
                    conditionRow("Wind Chill", symbol: "thermometer.snowflake", value: windChill)
                }
                if let wave = entry.wave {
                    conditionRow("Wave", symbol: "water.waves", value: wave)
                }
            }
        }
    }

    private func conditionRow(_ title: LocalizedStringKey, symbol: String, value: String) -> some View {
        HStack {
            Label {
                Text(title)
                    .foregroundStyle(.secondary)
            } icon: {
                Image(systemName: symbol)
                    .foregroundStyle(theme.accentColor(for: colorScheme))
                    .frame(width: 24, alignment: .center)
            }
            Spacer(minLength: 8)
            Text(value)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
        .font(.subheadline.weight(.medium))
        .accessibilityElement(children: .combine)
    }

    private var insightCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Label("Forecast insight".localized, systemImage: "sparkles")
                .font(.headline)
                .foregroundStyle(theme.accentColor(for: colorScheme))
            VStack(alignment: .leading, spacing: 10) {
                ForEach(Array(entry.insight.markdownSections.enumerated()), id: \.offset) { _, section in
                    Text(markdown: section)
                        .font(.subheadline)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
    }

    private var weatherHeader: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 4) {
                if showsLocationHeader {
                    ForecastLocationHeader(
                        locationName: entry.locationName,
                        onSelectLocation: onSelectLocation,
                        onShowMap: onShowMap
                    )
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                }
                if !showsInlineDailyTemperatureRange, entry.low != entry.high {
                    HStack(spacing: 10) {
                        Label(entry.low, systemImage: "thermometer.low")
                        Label(entry.high, systemImage: "thermometer.high")
                    }
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
                    .accessibilityElement(children: .combine)
                    .accessibilityLabel("Daily low \(entry.low), high \(entry.high)")
                }
                ForecastUnitSelector(
                    "Temperature unit",
                    selection: temperatureUnit,
                    unitTitle: \.label
                ) {
                    HStack(spacing: 10) {
                        ThermalLabel(temperatureNumber(entry.temperature), celsius: entry.temperatureCelsius)
                            .font(.system(.title, design: .rounded).weight(.light))
                            .minimumScaleFactor(0.5)
                        if entry.temperatureCelsius != entry.realTemperatureCelsius {
                            RealTemperatureLabel(temperatureNumber(entry.realTemperature), celsius: entry.realTemperatureCelsius)
                                .font(.system(.title, design: .rounded).weight(.light))
                                .minimumScaleFactor(0.5)
                        }
                        if entry.low != entry.high, showsInlineDailyTemperatureRange {
                            Label(temperatureNumber(entry.low), systemImage: "thermometer.low")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                            Label(temperatureNumber(entry.high), systemImage: "thermometer.high")
                                .font(.caption)
                        }
                        Text(temperatureUnit.wrappedValue.label)
                            .font(.system(.title, design: .rounded).weight(.light))
                            .foregroundStyle(theme.accentColor(for: colorScheme))
                            .minimumScaleFactor(0.5)
                    }
                }
                .accessibilityLabel("Temperature")
                .font(.caption)
                .foregroundStyle(.secondary)
            }
        }
    }

    private func temperatureNumber(_ value: String) -> String {
        value.replacingOccurrences(of: "°", with: "")
    }

    @ViewBuilder private var hourlySection: some View {
        if let hourly, !hourly.hours.isEmpty {
            ForecastTodayHourlyView(
                hourly: hourly,
                accentColor: theme.accentColor(for: colorScheme)
            )
        } else {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 25) {
                    ForEach(entry.hourly) { hour in
                        hourlyForecastHour(hour)
                    }
                }
            }
        }
    }
}

struct ForecastTodayHourlyView: View {
    let hourly: ForecastOverviewHourly
    let accentColor: Color
    @State private var scrollProgress: CGFloat = 0
    @State private var isScrollable = false
#if os(iOS)
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.verticalSizeClass) private var verticalSizeClass
#endif

    private var isCompactPortrait: Bool {
#if os(iOS)
        horizontalSizeClass == .compact && verticalSizeClass == .regular
#else
        false
#endif
    }

    private let labelWidth: CGFloat = 92
    private let columnWidth: CGFloat = 64
    private let timeHeight: CGFloat = 22
    private let symbolHeight: CGFloat = 28
    private let temperatureHeight: CGFloat = 28
    private let rowHeight: CGFloat = 24

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Label("Hourly forecast", systemImage: "clock")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(accentColor)
                Spacer()
                Text("\(hourly.hours.count) hours")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            HStack(alignment: .top, spacing: 0) {
                labelColumn
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(alignment: .top, spacing: 0) {
                        ForEach(Array(hourly.hours.enumerated()), id: \.element.id) { index, hour in
                            column(hour)
                                .overlay(alignment: .trailing) {
                                    if index < hourly.hours.count - 1, !hour.isNow, !hourly.hours[index + 1].isNow {
                                        separator
                                    }
                                }
                        }
                    }
                }
                .onScrollGeometryChange(for: [CGFloat].self) { geometry in
                    [geometry.contentOffset.x, geometry.contentSize.width, geometry.containerSize.width]
                } action: { _, values in
                    let range = values[1] - values[2]
                    isScrollable = range > 1
                    scrollProgress = range > 1 ? min(max(values[0] / range, 0), 1) : 1
                }
            }

            if isScrollable {
                VStack(spacing: 8) {
                    GeometryReader { geometry in
                        let visible = max(geometry.size.width * 0.3, 24)
                        Capsule()
                            .fill(accentColor.opacity(0.18))
                            .overlay(alignment: .leading) {
                                Capsule()
                                    .fill(accentColor.opacity(0.7))
                                    .frame(width: visible)
                                    .offset(x: (geometry.size.width - visible) * scrollProgress)
                            }
                    }
                    .frame(height: 4)
                    Label("Swipe to explore hourly forecast", systemImage: "arrow.left.arrow.right")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .accessibilityHidden(true)
            }

            if hourly.sunrise != nil || hourly.sunset != nil || hourly.moon != nil {
                Divider()
                if isCompactPortrait {
                    compactAstronomy
                } else {
                    regularAstronomy
                }
            }

        }
    }

    private var compactAstronomy: some View {
        VStack(spacing: 12) {
            HStack(alignment: .top) {
                if let sunrise = hourly.sunrise {
                    verticalItem("Sunrise", symbol: "sunrise.fill", time: sunrise, color: .orange)
                }
                if let sunset = hourly.sunset {
                    verticalItem("Sunset", symbol: "sunset.fill", time: sunset, color: .orange)
                }
                if let moonrise = hourly.moonrise {
                    verticalItem("Moonrise", symbol: "moonrise.fill", time: moonrise, color: .indigo)
                }
                if let moonset = hourly.moonset {
                    verticalItem("Moonset", symbol: "moonset.fill", time: moonset, color: .indigo)
                }
            }
            if let moon = hourly.moon {
                HStack {
                    moonPhase(moon)
                    Spacer()
                }
                .foregroundStyle(.indigo)
            }
        }
        .font(.subheadline.weight(.medium))
    }

    private func verticalItem(_ title: LocalizedStringKey, symbol: String, time: String, color: Color) -> some View {
        VStack(spacing: 4) {
            Image(systemName: symbol)
                .font(.title3)
            Text(time)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .foregroundStyle(color)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(title))
        .accessibilityValue(time)
    }

    private var regularAstronomy: some View {
        VStack(spacing: 10) {
            if hourly.sunrise != nil || hourly.sunset != nil {
                HStack {
                    if let sunrise = hourly.sunrise {
                        astronomyItem("Sunrise", symbol: "sunrise.fill", time: sunrise)
                    }
                    Spacer()
                    if let sunset = hourly.sunset {
                        astronomyItem("Sunset", symbol: "sunset.fill", time: sunset)
                    }
                }
                .foregroundStyle(.orange)
            }
            if let moon = hourly.moon {
                HStack {
                    moonPhase(moon)
                    Spacer()
                    HStack(spacing: 10) {
                        if let moonrise = hourly.moonrise {
                            Label(moonrise, systemImage: "moonrise.fill")
                                .accessibilityLabel("Moonrise \(moonrise)")
                        }
                        if let moonset = hourly.moonset {
                            Label(moonset, systemImage: "moonset.fill")
                                .accessibilityLabel("Moonset \(moonset)")
                        }
                    }
                    .monospacedDigit()
                }
                .foregroundStyle(.indigo)
            }
        }
        .font(.subheadline.weight(.medium))
    }

    private func moonPhase(_ moon: ForecastMoonInfo) -> some View {
        Label {
            Text("\(moon.phaseName) · \(moon.illuminationText)")
        } icon: {
            Image(systemName: moon.symbolName)
                .frame(width: 24, alignment: .center)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.8)
    }

    private func astronomyItem(_ title: LocalizedStringKey, symbol: String, time: String) -> some View {
        HStack(spacing: 6) {
            Label {
                Text(title)
            } icon: {
                Image(systemName: symbol)
                    .frame(width: 24, alignment: .center)
            }
            Text(time)
                .monospacedDigit()
        }
        .accessibilityElement(children: .combine)
    }

    private var labelColumn: some View {
        VStack(alignment: .leading, spacing: 0) {
            Color.clear.frame(height: timeHeight + symbolHeight)
            rowLabel("Temp. \(hourly.temperatureUnit)", height: temperatureHeight)
            rowLabel("Wind (\(hourly.windUnit))", height: rowHeight)
            rowLabel("Gusts (\(hourly.windUnit))", height: rowHeight)
            rowLabel("Direction", height: rowHeight)
            rowLabel("0° level (\(hourly.freezingLevelUnit))", height: rowHeight)
            if hourly.showsPrecipitation {
                rowLabel("Precip. (\(hourly.precipitationUnit))", height: rowHeight)
            }
        }
        .padding(.vertical, 6)
        .frame(width: labelWidth, alignment: .leading)
    }

    private func rowLabel(_ title: LocalizedStringKey, height: CGFloat) -> some View {
        Text(title)
            .font(.caption)
            .foregroundStyle(.secondary)
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .frame(height: height, alignment: .leading)
    }

    private func column(_ hour: ForecastOverviewHour) -> some View {
        VStack(spacing: 0) {
            Text(hour.isNow ? String(localized: "Now") : hour.timeLabel)
                .font(.footnote.weight(hour.isNow ? .bold : .semibold))
                .lineLimit(1)
                .frame(height: timeHeight)
            Image(systemName: hour.symbolName)
                .font(.body)
                .symbolRenderingMode(.hierarchical)
                .frame(height: symbolHeight)
            Text(hour.temperatureValue)
                .font(.headline)
                .frame(height: temperatureHeight)
            value(hour.windValue)
            value(hour.gustValue)
            Text(WindDirectionDisplayMode.arrow.text(forWindFrom: hour.windDirectionDegrees))
                .font(.subheadline)
                .frame(height: rowHeight)
                .accessibilityLabel("\(Int(hour.windDirectionDegrees.rounded()))°")
            value(hour.freezingLevelValue)
            if hourly.showsPrecipitation {
                HStack(spacing: 3) {
                    if let symbol = hour.precipitationSymbolName {
                        Image(systemName: symbol)
                            .font(.caption2)
                            .foregroundStyle(.cyan)
                    }
                    Text(hour.precipitationValue ?? "")
                }
                .font(.footnote.weight(.medium))
                .monospacedDigit()
                .frame(height: rowHeight)
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(width: columnWidth)
        .padding(.vertical, 6)
        .background {
            if hour.isNow {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(accentColor.opacity(0.12))
            }
        }
        .accessibilityElement(children: .combine)
    }

    private func value(_ text: String) -> some View {
        Text(text)
            .font(.footnote.weight(.medium))
            .monospacedDigit()
            .frame(height: rowHeight)
    }

    private var separator: some View {
        Rectangle()
            .fill(.clear)
            .frame(width: 1)
            .overlay {
                Rectangle()
                    .stroke(style: StrokeStyle(lineWidth: 1, dash: [2, 4]))
                    .foregroundStyle(.secondary.opacity(0.4))
            }
            .padding(.vertical, 10)
    }
}

#if DEBUG
#Preview("Overview widget card") {
    ForecastOverviewWidgetView(entry: .stormPreview, theme: .ocean)
        .frame(width: 720, height: 500)
        .padding()
        .background(.blue.gradient)
}
#endif
#endif
