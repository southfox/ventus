//
//  SharedForecastSnapshot.swift
//  Ventus package
//
//  Created by Javier Fuchs on 08/15/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

import Foundation
#if canImport(WidgetKit)
import WidgetKit
#endif

public struct SharedForecastSnapshot: Codable, Sendable {
    public struct Hour: Codable, Sendable {
        public let label: String
        public let symbolName: String
        public let temperature: String

        public init(label: String, symbolName: String, temperature: String) {
            self.label = label
            self.symbolName = symbolName
            self.temperature = temperature
        }
    }

    public struct Day: Codable, Sendable {
        public let label: String
        public let symbolName: String
        public let low: String
        public let high: String
        public let lowValue: Double
        public let highValue: Double
        public let wind: String?
        public let gust: String?
        public let windDirectionDegrees: Double?
        public let showsWindBadge: Bool?

        public init(label: String, symbolName: String, low: String, high: String, lowValue: Double, highValue: Double, wind: String? = nil, gust: String? = nil, windDirectionDegrees: Double? = nil, showsWindBadge: Bool? = nil) {
            self.showsWindBadge = showsWindBadge
            self.label = label
            self.symbolName = symbolName
            self.low = low
            self.high = high
            self.lowValue = lowValue
            self.highValue = highValue
            self.wind = wind
            self.gust = gust
            self.windDirectionDegrees = windDirectionDegrees
        }
    }

    public let date: Date
    public let locationName: String
    public let temperature: String
    public let temperatureCelsius: Double
    public let temperatureUnitLabel: String?
    public let rawTemperature: String
    public let rawTemperatureCelsius: Double
    public let realTemperature: String
    public let realTemperatureCelsius: Double
    public let wind: String
    public let gust: String
    public let windDirection: String
    public let windDirectionDegrees: Double
    public let rain: String
    public let humidity: String
    public let cloudCover: String
    public let pressure: String
    public let wave: String?
    public let windChill: String?
    public let symbolName: String
    public let condition: String
    public let high: String
    public let highCelsius: Double
    public let low: String
    public let lowCelsius: Double
    public let insight: String
    public let hourly: [Hour]
    public let daily: [Day]

    public init(
        date: Date,
        locationName: String,
        temperature: String,
        temperatureCelsius: Double,
        temperatureUnitLabel: String? = nil,
        rawTemperature: String,
        rawTemperatureCelsius: Double,
        realTemperature: String,
        realTemperatureCelsius: Double,
        wind: String,
        gust: String,
        windDirection: String,
        windDirectionDegrees: Double,
        rain: String,
        humidity: String,
        cloudCover: String,
        pressure: String,
        wave: String? = nil,
        windChill: String? = nil,
        symbolName: String,
        condition: String,
        high: String,
        highCelsius: Double,
        low: String,
        lowCelsius: Double,
        insight: String,
        hourly: [Hour],
        daily: [Day]
    ) {
        self.date = date
        self.locationName = locationName
        self.temperature = temperature
        self.temperatureCelsius = temperatureCelsius
        self.temperatureUnitLabel = temperatureUnitLabel
        self.rawTemperature = rawTemperature
        self.rawTemperatureCelsius = rawTemperatureCelsius
        self.realTemperature = realTemperature
        self.realTemperatureCelsius = realTemperatureCelsius
        self.wind = wind
        self.gust = gust
        self.windDirection = windDirection
        self.windDirectionDegrees = windDirectionDegrees
        self.rain = rain
        self.humidity = humidity
        self.cloudCover = cloudCover
        self.pressure = pressure
        self.wave = wave
        self.windChill = windChill
        self.symbolName = symbolName
        self.condition = condition
        self.high = high
        self.highCelsius = highCelsius
        self.low = low
        self.lowCelsius = lowCelsius
        self.insight = insight
        self.hourly = hourly
        self.daily = daily
    }
}

public extension SharedForecastSnapshot {
    static func make(from forecast: SpotForecast, units: ForecastUnitPreferences, gridHourStepStore: GridHourStepStoring, coordinateLocationName: String? = nil) -> SharedForecastSnapshot {
        let hour = forecast.currentForecastHour
        let temperature = forecast.forecast?.temperature(hh: hour) ?? forecast.forecast?.temperatureReal(hh: hour) ?? 0
        let rawTemperature = forecast.forecast?.temperature(hh: hour)
        let realTemperature = forecast.forecast?.temperatureReal(hh: hour)
        let wind = forecast.forecast?.windSpeed(hh: hour) ?? 0
        let gust = forecast.forecast?.windGustsKnots(hh: hour) ?? 0
        let rain = forecast.forecast?.precipitation1(hh: hour) ?? forecast.forecast?.precipitation(hh: hour) ?? 0
        let humidity = forecast.forecast?.relativeHumidity(hh: hour) ?? 0
        let cloudCover = forecast.forecast?.cloudCoverTotal(hh: hour) ?? 0
        let pressure = forecast.forecast?.seaLevelPressure(hh: hour) ?? 0
        let wave = forecast.forecast?.waveHeight(hh: hour)
        let windChill = forecast.forecast?.windChill(hh: hour)
        let hourly = hourlyForecast(for: forecast, currentHour: hour, unit: units.temperatureUnit, gridHourStepStore: gridHourStepStore)
        let daily = dailyForecast(for: forecast, temperatureUnit: units.temperatureUnit, windSpeedUnit: units.windSpeedUnit)
        let today = daily.first
        let dailyRange = forecast.dailyTemperatureRange(hour: hour)

        return SharedForecastSnapshot(
            date: .now,
            locationName: forecast.locationDisplayName(coordinateLocationName: coordinateLocationName),
            temperature: temperatureText(temperature, unit: units.temperatureUnit),
            temperatureCelsius: temperature,
            temperatureUnitLabel: units.temperatureUnit.label,
            rawTemperature: rawTemperature.map { temperatureText($0, unit: units.temperatureUnit) } ?? "—",
            rawTemperatureCelsius: rawTemperature ?? temperature,
            realTemperature: realTemperature.map { temperatureText($0, unit: units.temperatureUnit) } ?? "—",
            realTemperatureCelsius: realTemperature ?? temperature,
            wind: windText(wind, unit: units.windSpeedUnit),
            gust: windText(gust, unit: units.windSpeedUnit),
            windDirection: forecast.forecast?.windDirectionName(hh: hour) ?? "—",
            windDirectionDegrees: forecast.forecast?.windDirection(hh: hour) ?? 0,
            rain: precipitationText(rain, unit: units.precipitationUnit),
            humidity: "\(humidity)%",
            cloudCover: "\(cloudCover)%",
            pressure: pressureText(pressure, unit: units.pressureUnit),
            wave: wave.map { waveHeightText($0, unit: units.waveHeightUnit) },
            windChill: windChill.map { temperatureText($0, unit: units.temperatureUnit) },
            symbolName: forecast.widgetWeatherSymbolName(hour: hour),
            condition: conditionText(for: forecast, hour: hour),
            high: today?.high ?? temperatureText(temperature, unit: units.temperatureUnit),
            highCelsius: dailyRange?.high ?? temperature,
            low: today?.low ?? temperatureText(temperature, unit: units.temperatureUnit),
            lowCelsius: dailyRange?.low ?? temperature,
            insight: ForecastIntelligenceText.summary(
                forecast: forecast,
                hour: hour,
                temperatureUnit: units.temperatureUnit,
                windSpeedUnit: units.windSpeedUnit,
                precipitationUnit: units.precipitationUnit,
                freezingLevelUnit: units.freezingLevelUnit,
                pressureUnit: units.pressureUnit
            ),
            hourly: hourly,
            daily: daily
        )
    }

    private static func hourlyForecast(for forecast: SpotForecast, currentHour: String?, unit: TemperatureUnit, gridHourStepStore: GridHourStepStoring) -> [Hour] {
        let currentOffset = Int(currentHour ?? "") ?? 0
        let items = forecast.steppedForecastHours(anchorHour: currentHour, step: gridHourStepStore.load())
            .compactMap { hour -> (hour: String, offset: Int)? in Int(hour).map { (hour, $0) } }
            .filter { $0.offset >= currentOffset }
            .sorted { $0.offset < $1.offset }
            .prefix(10)
            .map { item -> (date: Date, celsius: Double, hour: Hour) in
                let date = forecast.forecastDate(hour: item.hour) ?? .now
                let label = item.hour == currentHour ? "now".localized : date.formatted(.dateTime.hour(.defaultDigits(amPM: .abbreviated)))
                let celsius = forecast.forecast?.temperatureReal(hh: item.hour) ?? forecast.forecast?.temperature(hh: item.hour) ?? 0
                return (
                    date: date,
                    celsius: celsius,
                    hour: Hour(
                        label: label,
                        symbolName: forecast.widgetWeatherSymbolName(hour: item.hour),
                        temperature: temperatureText(celsius, unit: unit)
                    )
                )
            }
        return forecast.insertingDaylightEvents(
            into: items,
            date: { $0.date },
            make: { previous, next, eventDate, symbolName in
                let celsius = (previous.celsius + next.celsius) / 2
                let label = eventDate.formatted(.dateTime.hour(.defaultDigits(amPM: .abbreviated)).minute())
                return (date: eventDate, celsius: celsius, hour: Hour(label: label, symbolName: symbolName, temperature: temperatureText(celsius, unit: unit)))
            }
        ).map(\.hour)
    }

    private static func dailyForecast(for forecast: SpotForecast, temperatureUnit: TemperatureUnit, windSpeedUnit: WindSpeedUnit) -> [Day] {
        let calendar = Calendar.current
        let currentOffset = Int(forecast.currentForecastHour ?? "") ?? 0
        let grouped = Dictionary(grouping: forecast.availableForecastHours) { hour in
            calendar.startOfDay(for: forecast.forecastDate(hour: hour) ?? .now)
        }
        let today = calendar.startOfDay(for: .now)
        let dates = grouped.keys.filter { $0 >= today }.sorted().prefix(10)
        return dates.compactMap { date in
            guard let allHours = grouped[date] else { return nil }
            let hours = calendar.isDateInToday(date)
                ? allHours.filter { (Int($0) ?? 0) >= currentOffset }
                : allHours
            guard !hours.isEmpty else { return nil }
            let temperatures = hours.compactMap { hour in
                (forecast.forecast?.temperatureReal(hh: hour) ?? forecast.forecast?.temperature(hh: hour)).map { Temperature(celsius: $0).value(in: temperatureUnit) }
            }
            guard let low = temperatures.min(), let high = temperatures.max() else { return nil }
            let representativeHour = representativeHour(among: hours, forecast: forecast)
            let label = calendar.isDateInToday(date)
                ? "\("today".localized) \(calendar.component(.day, from: date))"
                : date.forecastShortWeekdayAndDay()
            let icon = forecast.widgetConditionIcon(hours: hours)
            return Day(
                label: label,
                symbolName: icon.symbolName,
                low: temperatureText(low, unit: temperatureUnit, converted: true),
                high: temperatureText(high, unit: temperatureUnit, converted: true),
                lowValue: low,
                highValue: high,
                wind: windText(forecast.forecast?.windSpeed(hh: representativeHour) ?? 0, unit: windSpeedUnit),
                gust: windText(forecast.forecast?.windGustsKnots(hh: representativeHour) ?? 0, unit: windSpeedUnit),
                windDirectionDegrees: forecast.forecast?.windDirection(hh: representativeHour),
                showsWindBadge: icon.showsWindBadge
            )
        }
    }

    private static func representativeHour(among hours: [String], forecast: SpotForecast) -> String {
        let sortedHours = hours.sorted { (Int($0) ?? 0) < (Int($1) ?? 0) }
        var calendar = Calendar.current
        calendar.timeZone = forecast.timezone ?? .current
        return sortedHours.min { lhs, rhs in
            let lhsHour = calendar.component(.hour, from: forecast.forecastDate(hour: lhs) ?? .now)
            let rhsHour = calendar.component(.hour, from: forecast.forecastDate(hour: rhs) ?? .now)
            return abs(lhsHour - 12) < abs(rhsHour - 12)
        } ?? sortedHours[sortedHours.count / 2]
    }

    private static func conditionText(for forecast: SpotForecast, hour: String?) -> String {
        let symbols = forecast.weatherSymbolNames(hour: hour)
        if symbols.contains(where: { $0.contains("snow") }) { return "Snow".localized }
        if symbols.contains(where: { $0.contains("rain") || $0.contains("drizzle") }) { return "Rain".localized }
        if symbols.contains(where: { $0.contains("fog") }) { return "Foggy".localized }
        if symbols.contains("cloud.fill") { return "Overcast".localized }
        if symbols.contains(where: { $0.hasPrefix("cloud.sun") || $0.hasPrefix("cloud.moon") }) { return "Partly cloudy".localized }
        if symbols.contains("cloud") { return "Cloudy".localized }
        if symbols.contains(where: { $0.hasPrefix("wind") || $0.hasPrefix("tornado") || $0.hasPrefix("tropicalstorm") || $0.hasPrefix("hurricane") }) { return "Windy".localized }
        return "Clear".localized
    }

    private static func temperatureText(_ celsius: Double, unit: TemperatureUnit, converted: Bool = false) -> String {
        let value = converted ? celsius : Temperature(celsius: celsius).value(in: unit)
        return "\(value.forecastFormatted(precision: 0))°"
    }

    private static func windText(_ knots: Double, unit: WindSpeedUnit) -> String {
        guard let value = Knots(knots).value(in: unit) else { return "—" }
        return "\(value.formatted(.number.precision(.fractionLength(0)))) \(unit.widgetLabel)"
    }

    private static func precipitationText(_ millimeters: Double, unit: PrecipitationUnit) -> String {
        let value = Precipitation(millimeters: millimeters).value(in: unit)
        return "\(value.formatted(.number.precision(.fractionLength(0)))) \(unit.label)"
    }

    private static func pressureText(_ hectopascals: Double, unit: PressureUnit) -> String {
        let value = AtmosphericPressure(hectopascals: hectopascals).value(in: unit)
        return "\(value.formatted(.number.precision(.fractionLength(0)))) \(unit.label)"
    }

    private static func waveHeightText(_ meters: Double, unit: WaveHeightUnit) -> String {
        let value = WaveHeight(meters: meters).value(in: unit)
        return "\(value.formatted(.number.precision(.fractionLength(0)))) \(unit.label)"
    }
}

public protocol SharedForecastSnapshotStoring: Sendable {
    func save(_ snapshot: SharedForecastSnapshot)
    func load() -> SharedForecastSnapshot?
    func clear()
}

public final class SharedForecastSnapshotStore: SharedForecastSnapshotStoring {
    private static let appGroupIdentifier = "group.org.forescoop.shared"
    private static let fileName = "CurrentForecastSnapshot.json"

    public init() {}

    private var fileURL: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: Self.appGroupIdentifier)?
            .appending(path: Self.fileName)
    }

    public func save(_ snapshot: SharedForecastSnapshot) {
        guard let fileURL, let data = try? JSONEncoder().encode(snapshot) else { return }
        try? data.write(to: fileURL, options: .atomic)
#if canImport(WidgetKit)
        WidgetCenter.shared.reloadAllTimelines()
#endif
    }

    public func load() -> SharedForecastSnapshot? {
        guard let fileURL, let data = try? Data(contentsOf: fileURL) else { return nil }
        return try? JSONDecoder().decode(SharedForecastSnapshot.self, from: data)
    }

    public func clear() {
        guard let fileURL else { return }
        try? FileManager.default.removeItem(at: fileURL)
#if canImport(WidgetKit)
        WidgetCenter.shared.reloadAllTimelines()
#endif
    }
}
