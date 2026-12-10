import Foundation

struct ForecastHourCondition: Sendable, Equatable {
    var precipitation: Double = 0
    var phase: PrecipitationPhase = .rain
    var oktas: Int = 0
    var beaufort: Int = 0
    var isFoggy = false
    var temperature: Double = 15
    var isNight = false
    var isMoonVisible = false
}

struct ForecastConditionIcon: Sendable, Equatable {
    let symbolName: String
    let showsWindBadge: Bool
}

enum ForecastConditionIconResolver {
    static let wetHourThreshold = 0.2
    static let rainShareThreshold = 0.25
    static let rainTotalThreshold = 5.0
    static let heavyRainTotal = 20.0
    static let heavyRainHour = 8.0
    static let drizzleTotal = 2.0
    static let drizzleDayTotal = 1.0
    static let snowShareThreshold = 0.2
    static let snowTotalThreshold = 2.0
    static let galeBeaufort = 8
    static let galeShareThreshold = 0.25
    static let stormBeaufort = 10
    static let strongBeaufort = 6
    static let strongShareThreshold = 1.0 / 3.0
    static let fogShareThreshold = 1.0 / 3.0
    static let hotTemperature = 30.0

    static func icon(for hours: [ForecastHourCondition]) -> ForecastConditionIcon {
        guard !hours.isEmpty else { return ForecastConditionIcon(symbolName: "sun.max.fill", showsWindBadge: false) }
        let count = Double(hours.count)
        let isNight = hours.allSatisfy(\.isNight)
        let nightHours = hours.filter(\.isNight)
        let isMoonVisible = isNight && nightHours.filter(\.isMoonVisible).count * 2 >= nightHours.count
        let averageOktas = Double(hours.map(\.oktas).reduce(0, +)) / count
        let isMostlyClear = averageOktas <= 4.5

        func share(_ predicate: (ForecastHourCondition) -> Bool) -> Double {
            Double(hours.filter(predicate).count) / count
        }

        let stormHours = hours.filter { $0.beaufort >= stormBeaufort }
        if stormHours.count >= min(2, hours.count), let peak = stormHours.map(\.beaufort).max(),
           let symbol = SpotForecast.windSymbolName(forBeaufort: peak) {
            return ForecastConditionIcon(symbolName: symbol, showsWindBadge: false)
        }

        let wetHours = hours.filter { $0.precipitation >= wetHourThreshold }
        let frozen: (ForecastHourCondition) -> Bool = { $0.phase == .snow || $0.phase == .sleet }
        let frozenHours = wetHours.filter(frozen)
        let frozenTotal = frozenHours.map(\.precipitation).reduce(0, +)
        let isGale = share { $0.beaufort >= galeBeaufort } >= galeShareThreshold
        let showsBadge = share { $0.beaufort >= strongBeaufort } >= strongShareThreshold

        if Double(frozenHours.count) / count >= snowShareThreshold || frozenTotal >= snowTotalThreshold {
            if isGale { return ForecastConditionIcon(symbolName: "wind.snow", showsWindBadge: false) }
            let isSleet = frozenHours.filter { $0.phase == .sleet }.count * 2 > frozenHours.count
            return ForecastConditionIcon(symbolName: isSleet ? "cloud.sleet.fill" : "cloud.snow.fill", showsWindBadge: showsBadge)
        }

        let liquidHours = hours.filter { $0.precipitation > 0 && !frozen($0) }
        let rainTotal = liquidHours.map(\.precipitation).reduce(0, +)
        let isSteadyDrizzle = rainTotal >= drizzleDayTotal && Double(liquidHours.count) / count >= rainShareThreshold
        if Double(wetHours.count) / count >= rainShareThreshold || rainTotal >= rainTotalThreshold || isSteadyDrizzle {
            let heaviestHour = wetHours.map(\.precipitation).max() ?? 0
            let symbol: String
            if rainTotal >= heavyRainTotal || heaviestHour >= heavyRainHour {
                symbol = "cloud.heavyrain.fill"
            } else if isMostlyClear {
                symbol = isNight ? (isMoonVisible ? "cloud.moon.rain.fill" : "cloud.rain.fill") : "cloud.sun.rain.fill"
            } else if rainTotal < drizzleTotal {
                symbol = "cloud.drizzle.fill"
            } else {
                symbol = "cloud.rain.fill"
            }
            return ForecastConditionIcon(symbolName: symbol, showsWindBadge: showsBadge)
        }

        if isGale {
            return ForecastConditionIcon(symbolName: "wind", showsWindBadge: false)
        }

        if share(\.isFoggy) >= fogShareThreshold {
            return ForecastConditionIcon(symbolName: "cloud.fog.fill", showsWindBadge: showsBadge)
        }

        let symbol: String
        switch averageOktas {
        case ..<2.5:
            if isNight {
                symbol = isMoonVisible ? "moon.stars.fill" : "sparkles"
            } else {
                let isHot = (hours.map(\.temperature).max() ?? 0) >= hotTemperature
                symbol = isHot ? "sun.haze.fill" : "sun.max.fill"
            }
        case ..<4.5:
            symbol = isNight ? (isMoonVisible ? "cloud.moon.fill" : "cloud") : "cloud.sun.fill"
        case ..<7.5:
            symbol = "cloud"
        default:
            symbol = "cloud.fill"
        }
        return ForecastConditionIcon(symbolName: symbol, showsWindBadge: showsBadge)
    }
}

extension SpotForecast {
    func hourCondition(hour: String?) -> ForecastHourCondition {
        let date = forecastDate(hour: hour) ?? Date()
        let isNight = !isDaylight(at: date)
        let cloudCover = forecast?.cloudCoverTotal(hh: hour) ?? 0
        let humidity = forecast?.relativeHumidity(hh: hour) ?? 0
        let windSpeed = forecast?.windSpeed(hh: hour) ?? 0
        let precipitation = forecast?.precipitationPerHour(hh: hour)
            ?? forecast?.precipitation(hh: hour)
            ?? forecast?.precipitation1(hh: hour)
            ?? 0
        return ForecastHourCondition(
            precipitation: precipitation,
            phase: precipitationPhase(hh: hour),
            oktas: Int((Double(cloudCover) / 100 * 8).rounded()),
            beaufort: Knots(windSpeed).bft ?? 0,
            isFoggy: humidity >= 95 && cloudCover >= 80,
            temperature: forecast?.temperature(hh: hour) ?? forecast?.temperatureReal(hh: hour) ?? 0,
            isNight: isNight,
            isMoonVisible: isNight && isMoonVisible(at: date)
        )
    }

    func conditionIcon(hours: [String]) -> ForecastConditionIcon {
        ForecastConditionIconResolver.icon(for: hours.map { hourCondition(hour: $0) })
    }

    func isMoonVisible(at date: Date) -> Bool {
        guard let info = ForecastMoonCalendar.info(for: self, on: date), info.illumination >= 0.1 else { return false }
        switch (info.moonrise, info.moonset) {
        case let (rise?, set?):
            return rise < set ? (rise <= date && date < set) : (date >= rise || date < set)
        case let (rise?, nil):
            return date >= rise
        case let (nil, set?):
            return date < set
        case (nil, nil):
            return true
        }
    }
}
