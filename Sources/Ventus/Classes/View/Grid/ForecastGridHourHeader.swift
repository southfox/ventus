//
//  ForecastGridHourHeader.swift
//  Ventus package
//
//  Created by Javier Fuchs on 08/01/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if !os(watchOS)
import SwiftUI

struct ForecastGridHourHeader: View {
    let hours: [String]
    let columnWidth: CGFloat
    let columnSpacing: CGFloat
    let height: CGFloat
    let day: (String) -> String
    let time: (String) -> String
    let weatherSymbols: (String) -> [String]
    let daylightSymbol: (String) -> String?
    let precipitationAgreement: (String) -> ForecastPrecipitationAgreement?
    let precipitationSymbol: (String) -> String
    let daylightOverlay: (String) -> Color
    let selectedHour: String?
    let onSelectHour: (String) -> Void
    var isCompact = false
    var showsSymbols = true
    var firstHoursOfDay: Set<String> = []
#if os(tvOS)
    @FocusState private var focusedHour: String?
#endif

    var body: some View {
        LazyHStack(spacing: columnSpacing) {
            ForEach(hours, id: \.self) { hour in
#if os(tvOS)
                ForecastGridHourCell(
                    hour: hour,
                    columnWidth: columnWidth,
                    height: height,
                    day: day,
                    time: time,
                    weatherSymbols: weatherSymbols,
                    daylightSymbol: daylightSymbol,
                    precipitationAgreement: precipitationAgreement,
                    precipitationSymbol: precipitationSymbol,
                    daylightOverlay: daylightOverlay,
                    isSelected: selectedHour == hour,
                    onSelect: onSelectHour,
                    focusedHour: $focusedHour,
                    isFirstHourOfDay: firstHoursOfDay.contains(hour)
                )
#else
                ForecastGridHourCell(
                    hour: hour,
                    columnWidth: columnWidth,
                    height: height,
                    day: day,
                    time: time,
                    weatherSymbols: weatherSymbols,
                    daylightSymbol: daylightSymbol,
                    precipitationAgreement: precipitationAgreement,
                    precipitationSymbol: precipitationSymbol,
                    daylightOverlay: daylightOverlay,
                    isSelected: selectedHour == hour,
                    onSelect: onSelectHour,
                    isCompact: isCompact,
                    showsSymbols: showsSymbols,
                    isFirstHourOfDay: firstHoursOfDay.contains(hour)
                )
#endif
            }
        }
#if os(tvOS)
        .onChange(of: focusedHour) { _, hour in
            guard let hour else { return }
            onSelectHour(hour)
        }
#endif
    }
}

struct ForecastGridHourCell: View {
    @Environment(\.ventusTheme) private var theme
    @Environment(\.colorScheme) private var colorScheme
    let hour: String
    let columnWidth: CGFloat
    let height: CGFloat
    let day: (String) -> String
    let time: (String) -> String
    let weatherSymbols: (String) -> [String]
    let daylightSymbol: (String) -> String?
    let precipitationAgreement: (String) -> ForecastPrecipitationAgreement?
    let precipitationSymbol: (String) -> String
    let daylightOverlay: (String) -> Color
    let isSelected: Bool
    let onSelect: (String) -> Void
#if os(tvOS)
    let focusedHour: FocusState<String?>.Binding
#endif
    var isCompact = false
    var showsSymbols = true
    var isFirstHourOfDay = false

    private var timeRowHeight: CGFloat {
#if os(tvOS)
        34
#else
        isCompact ? 16 : 22
#endif
    }

    var body: some View {
        Button {
            onSelect(hour)
        } label: {
            VStack(spacing: isCompact ? 1 : 2) {
                let agreement = precipitationAgreement(hour)
                let isMoonPhase = daylightSymbol(hour)?.hasPrefix("moonphase.") == true
                let showsPrecipitationInWeatherRow = showsSymbols && !isMoonPhase && weatherSymbols(hour).isEmpty && (agreement?.percentage ?? 0) > 0
                let spreadsWeatherSymbols = showsSymbols && !isMoonPhase &&
                    (agreement?.percentage ?? 0) == 0 &&
                    weatherSymbols(hour).count > 1
                Text(time(hour))
                    .font(timeFont)
                    .foregroundStyle(isSelected ? Color.white : eventTint)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .allowsTightening(true)
                    .padding(.horizontal, timeHorizontalPadding)
                    .padding(.vertical, isCompact ? 1 : 2)
                    .background {
                        if isSelected {
                            Capsule().fill(accentColor)
                        }
                    }
                    .frame(width: max(0, columnWidth - 2), height: timeRowHeight)
                if showsSymbols {
                    HStack(spacing: 2) {
                        if let daylightSymbol = daylightSymbol(hour) {
                            Image(systemName: daylightSymbol)
                                .font(isCompact ? .footnote : .title3)
                                .foregroundStyle(daylightSymbol.hasPrefix("moon") ? .indigo : .orange)
                        }
                        if !isMoonPhase {
                            let displayedWeatherSymbols = spreadsWeatherSymbols
                                ? weatherSymbols(hour).prefix(1)
                                : weatherSymbols(hour).prefix(3)
                            let n = displayedWeatherSymbols.count + (showsPrecipitationInWeatherRow ? 1 : 0)
                            ForEach(displayedWeatherSymbols, id: \.self) { symbol in
                                Image(systemName: symbol)
                                    .font(weatherSymbolFont(count: n))
                            }
                            if showsPrecipitationInWeatherRow {
                                Image(systemName: precipitationSymbol(hour))
                                    .font(weatherSymbolFont(count: n))
                            }
                        }
                    }
                    .font(.caption2)
                    .symbolRenderingMode(.hierarchical)
                    .foregroundStyle(.secondary)
                    .frame(height: isCompact ? 16 : 22)
                }
                if showsSymbols, isMoonPhase, agreement?.percentage == 0 {
                    HStack(spacing: 2) {
                        ForEach(weatherSymbols(hour).prefix(1), id: \.self) { symbol in
                            Image(systemName: symbol)
                        }
                    }
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .frame(height: isCompact ? 10 : 11)
                } else if spreadsWeatherSymbols {
                    HStack(spacing: 2) {
                        ForEach(weatherSymbols(hour).dropFirst().prefix(2), id: \.self) { symbol in
                            Image(systemName: symbol)
                        }
                    }
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .frame(height: isCompact ? 10 : 11)
                } else if let agreement, agreement.percentage > 0 {
                    HStack(spacing: 0) {
                        Text("\(agreement.percentage)%")
                            .lineLimit(1)
                            .minimumScaleFactor(0.6)
                        if !showsPrecipitationInWeatherRow {
                            Image(systemName: precipitationSymbol(hour))
                                .imageScale(.small)
                        }
                    }
                        .frame(maxWidth: max(0, columnWidth - 4))
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.cyan.opacity(agreement.isLow ? 0.7 : 1))
                        .accessibilityLabel(agreement.accessibilityLabel)
                        .frame(height: isCompact ? 10 : 11)
                } else if isSelected {
                    Circle()
                        .fill(accentColor)
                        .frame(width: 5, height: 5)
                        .frame(height: isCompact ? 10 : 11)
                } else {
                    Color.clear.frame(height: isCompact ? 10 : 11)
                }
            }
            .frame(width: columnWidth, height: height)
            .background {
                if theme.usesMaterial {
                    Rectangle().fill(.thinMaterial)
                } else {
                    Color.secondary.opacity(colorScheme == .dark ? 0.20 : 0.12)
                }
            }
            .ventusGlassEffect(theme: theme, in: Rectangle())
            .overlay {
                if daylightSymbol(hour) == nil {
                    Rectangle().fill(daylightOverlay(hour))
                }
            }
            .overlay(alignment: .leading) {
                if isFirstHourOfDay {
                    Rectangle()
                        .fill(accentColor.opacity(0.45))
                        .frame(width: 1)
                }
            }
            .animation(.snappy(duration: 0.2), value: isSelected)
        }
        .buttonStyle(.plain)
        .contentShape(Rectangle())
#if os(tvOS)
        .focused(focusedHour, equals: hour)
#endif
        .foregroundStyle(accentColor)
        .accessibilityLabel("\(day(hour)), \(time(hour))\(daylightSymbol(hour).map { ", \(eventAccessibilityName($0))" } ?? "")\(precipitationAgreement(hour).map { ", \($0.accessibilityLabel)" } ?? ""), \(weatherSymbols(hour).count) weather symbol\(weatherSymbols(hour).count == 1 ? "" : "s")")
        .accessibilityHint(isSelected ? "Selected forecast hour" : "Select forecast hour")
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }

    private var accentColor: Color { theme.accentColor(for: colorScheme) }

    private var timeHorizontalPadding: CGFloat {
        guard isSelected else { return 1 }
        let isEvent = time(hour).contains(":")
        if isCompact { return isEvent ? 3 : 5 }
        return isEvent ? 4 : 8
    }

    private var eventTint: Color {
        guard !showsSymbols, let symbol = daylightSymbol(hour) else { return accentColor }
        return symbol.hasPrefix("moon") ? .indigo : .orange
    }

    private func weatherSymbolFont(count: Int) -> Font {
        if isCompact { return count == 1 ? .footnote : .caption2 }
        return count == 1 ? .title3 : .caption
    }

    private var timeFont: Font {
#if os(tvOS)
        .headline
#else
        isSelected
            ? (isCompact ? .caption.bold() : .subheadline.bold())
            : (isCompact ? .caption.weight(.semibold) : .subheadline.weight(.semibold))
#endif
    }

    private func hasPrecipitation(_ hour: String) -> Bool {
        weatherSymbols(hour).contains { $0.contains("snow") || $0.contains("rain") || $0.contains("drizzle") }
    }

    private func eventAccessibilityName(_ symbolName: String) -> String {
        switch symbolName {
        case "sunrise.fill": "sunrise"
        case "sunset.fill": "sunset"
        case "moonrise.fill": "moonrise"
        case "moonset.fill": "moonset"
        default: symbolName.hasPrefix("moonphase.") ? "moon phase" : symbolName
        }
    }
}

#if DEBUG
#Preview("Forecast grid hour header") {
    ScrollView(.horizontal) {
        ForecastGridHourHeader(
            hours: ["0", "1", "2", "3"],
            columnWidth: 56,
            columnSpacing: 0,
            height: 64,
            day: { _ in "Sat 1" },
            time: { hour in "\(hour)h" },
            weatherSymbols: { _ in ["cloud.sun.fill", "wind"] },
            daylightSymbol: { hour in hour == "1" ? "sunrise.fill" : nil },
            precipitationAgreement: { hour in
                hour == "2" ? ForecastPrecipitationAgreement(rainyModelCount: 1, modelCount: 4) : nil
            },
            precipitationSymbol: { _ in "cloud.rain.fill" },
            daylightOverlay: { _ in .clear },
            selectedHour: "1",
            onSelectHour: { _ in }
        )
    }
    .padding()
}
#endif
#endif
