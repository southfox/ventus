//
//  Forecast.swift
//  Ventus
//
//  Created by Javier Fuchs on 10/7/15.
//  Copyright © 2023 Fuchs. All rights reserved.
//

import Foundation

/*
 *  Forecast
 *
 *  Discussion:
 *    Model object representing forecast information, temperature, cloud cover (total, high, 
 *    middle and lower), relative humidity, wind gusts, sea level pressure, feezing level, 
 *    precipitations, wind (speed and direction)
 *
 *  {
 *     "initstamp": 1444197600,
 *     "TMP": { },
 *     "TCDC": { },
 *     "HCDC": { },
 *     "MCDC": { },
 *     "LCDC": { },
 *     "RH": { },
 *     "GUST": { },
 *     "SLP": { },
 *     "FLHGT": { },
 *     "APCP": { },
 *     "WINDSPD": { },
 *     "WINDDIR": { },
 *     "WINDIRNAME": { },
 *     "TMPE": { },
 *     "initdate": "2015-10-07 06:00:00",
 *     "model_name": "GFS 27 km"
 *  }
 */

enum TypeOfWeather: String {
    case TMP // temperature
    case TCDC //  Cloud cover (%) Total
    case HCDC //  Cloud cover (%) High
    case MCDC //  Cloud cover (%) Mid
    case LCDC //  Cloud cover (%) Low
    case RH //  Relative humidity: relative humidity in percent
    case GUST //  Wind gusts (knots)
    case SLP //  sea level pressure
    case FLHGT //  Freezing Level height in meters (0 degree isoterm)
    case APCP //  Precip. (mm/3h)
    case APCP1 // Precip. (mm/1h)
    case APCP6
    case WINDSPD //  Wind speed (knots)
    case WINDDIR //  Wind direction
    case WINDIRNAME //  wind direction (name)
    case TMPE //  temperature in 2 meters above ground with correction to real altitude of the spot.
    case HTSGW // Significant combined wave height (m)
    case WVHGT // Wind-wave height (m)
    case WVPER // Wind-wave period (s)
    case WVDIR // Wind-wave direction (degrees)
    case PERPW // Peak wave period (s)
    case DIRPW // Peak wave direction (degrees)
    case APCP_MAX
    case APCP1_MAX
}

public class Forecast: Object, Mappable {
    var initStamp: Int = 0
    var weathers: [String: TimeWeather]?
    var initdate: String?
    var model_name: String?
    public var gmtHourOffset: Int = 0

    required public convenience init?(map: [String: Any]?) throws {
        self.init()
        try mapping(map: map)
    }
    
    public override func mapping(map: [String: Any]?) throws {
        try super.mapping(map: map)
        initStamp = map?["initstamp"] as? Int ?? 0
        initdate = map?["initdate"] as? String
        model_name = map?["model_name"] as? String
        weathers = try map?
            .filter {$0.key != "model_name" && $0.key != "initstamp" && $0.key != "initdate"}
            .compactMapValues { try TimeWeather(map: $0 as? [String: Any]) }
    }
    
    public var description: String {
        [
            "\(type(of:self))",
            initStamp.toString,
            initdate,
            model_name,
            weathers?
                .compactMap {"\($0.key): {\($0.value.description)}"}
                .joined(separator: "\n")
        ]
            .compactMap { $0 }
            .joined(separator: "\n")
    }
}

public extension Forecast {

    var availableHours: [String] {
        if let windSpeedHours = weathers?[TypeOfWeather.WINDSPD.rawValue]?.orderedKeys,
           !windSpeedHours.isEmpty {
            return windSpeedHours
        }
        return weathers?.values.first(where: { !$0.orderedKeys.isEmpty })?.orderedKeys ?? []
    }

    var stepIntervalHours: Int {
        let offsets = availableHours.compactMap(Int.init).sorted()
        guard offsets.count > 1 else { return 1 }
        let intervals = zip(offsets.dropFirst(), offsets).map { $0 - $1 }
        return intervals.reduce(0, greatestCommonDivisor)
    }

    var cadenceDescription: String {
        guard availableHours.count > 1 else { return "One forecast time".localized }
        let interval = stepIntervalHours
        return interval == 1 ? "Hourly".localized : "Every %lld hours".localized(formatArguments: [interval])
    }

    private func greatestCommonDivisor(_ lhs: Int, _ rhs: Int) -> Int {
        var a = abs(lhs)
        var b = abs(rhs)
        while b != 0 {
            (a, b) = (b, a % b)
        }
        return a
    }
    
    /// WINDIRNAME: wind direction (name)
    func windDirectionName(hh: String?) -> String? {
        weathers?[TypeOfWeather.WINDIRNAME.rawValue]?.value(hh: hh)
    }
    
    /// WINDDIR: Wind direction
    func windDirection(hh: String?) -> Double? {
        weathers?[TypeOfWeather.WINDDIR.rawValue]?.value(hh: hh)
    }
    
    /// WINDSPD:  Wind speed (knots)
    func windSpeed(hh: String?) -> Double? {
        weathers?[TypeOfWeather.WINDSPD.rawValue]?.value(hh: hh)
    }
    
    /// TMP:  temperature
    func temperature(hh: String?) -> Double? {
        plausibleCelsius(weathers?[TypeOfWeather.TMP.rawValue]?.value(hh: hh))
    }

    /// TMPE:  temperature in 2 meters above ground with correction to real altitude of the spot.
    func temperatureReal(hh: String?) -> Double? {
        plausibleCelsius(weathers?[TypeOfWeather.TMPE.rawValue]?.value(hh: hh))
    }
    
    /// TCDC: Cloud cover (%) Total
    func cloudCoverTotal(hh: String?) -> Int? {
        weathers?[TypeOfWeather.TCDC.rawValue]?.value(hh: hh)
    }

    /// HCDC: Cloud cover (%) High
    func cloudCoverHigh(hh: String?) -> Int? {
        weathers?[TypeOfWeather.HCDC.rawValue]?.value(hh: hh)
    }

    /// MCDC: Cloud cover (%) Mid
    func cloudCoverMid(hh: String?) -> Int? {
        weathers?[TypeOfWeather.MCDC.rawValue]?.value(hh: hh)
    }

    /// LCDC: Cloud cover (%) Low
    func cloudCoverLow(hh: String?) -> Int? {
        weathers?[TypeOfWeather.LCDC.rawValue]?.value(hh: hh)
    }

    /// RH: Relative humidity: relative humidity in percent
    func relativeHumidity(hh: String?) -> Int? {
        weathers?[TypeOfWeather.RH.rawValue]?.value(hh: hh)
    }
    
    /// GUST:  Wind gusts (knots)
    func windGusts(hh: String?) -> Double? {
        Knots(weathers?[TypeOfWeather.GUST.rawValue]?.value(hh: hh)).kmh
    }

    /// GUST: Wind gusts in knots, for use with a selected wind-speed unit.
    func windGustsKnots(hh: String?) -> Double? {
        weathers?[TypeOfWeather.GUST.rawValue]?.value(hh: hh)
    }
    
    /// SLP: sea level pressure
    func seaLevelPressure(hh: String?) -> Double? {
        weathers?[TypeOfWeather.SLP.rawValue]?.value(hh: hh)
    }
    
    /// FLHGT: Freezing Level height in meters (0 degree isoterm)
    func freezingLevelHeightInMeters(hh: String?) -> Double? {
        weathers?[TypeOfWeather.FLHGT.rawValue]?.value(hh: hh)
    }

    func windChill(hh: String?) -> Double? {
        guard let celsius = temperature(hh: hh) ?? temperatureReal(hh: hh),
              let windSpeedKnots = windSpeed(hh: hh) else { return nil }
        let kmh = windSpeedKnots * 1.852
        guard celsius <= 10, kmh > 4.8 else { return nil }
        let windFactor = pow(kmh, 0.16)
        return 13.12 + 0.6215 * celsius - 11.37 * windFactor + 0.3965 * celsius * windFactor
    }

    /// APCP:  Precip. (mm/3h)
    func precipitation(hh: String?) -> Double? {
        weathers?[TypeOfWeather.APCP.rawValue]?.value(hh: hh)
    }

    /// APCP1: Precip. (mm/1h)
    func precipitation1(hh: String?) -> Double? {
        weathers?[TypeOfWeather.APCP1.rawValue]?.value(hh: hh)
    }

    func precipitation6(hh: String?) -> Double? {
        weathers?[TypeOfWeather.APCP6.rawValue]?.value(hh: hh)
    }

    func precipitationPerHour(hh: String?) -> Double? {
        if let hourly = precipitation1(hh: hh) { return hourly }
        if let threeHours = precipitation(hh: hh) { return threeHours / 3 }
        if let sixHours = precipitation6(hh: hh) { return sixHours / 6 }
        return nil
    }

    func precipitationCeilingPerHour(hh: String?) -> Double? {
        if let hourly: Double = weathers?[TypeOfWeather.APCP1_MAX.rawValue]?.value(hh: hh) { return hourly }
        if let threeHours: Double = weathers?[TypeOfWeather.APCP_MAX.rawValue]?.value(hh: hh) { return threeHours / 3 }
        return nil
    }

    func precipitationCeiling(hh: String?) -> Double? {
        weathers?[TypeOfWeather.APCP1_MAX.rawValue]?.value(hh: hh)
            ?? weathers?[TypeOfWeather.APCP_MAX.rawValue]?.value(hh: hh)
    }

    /// Significant combined wave height, with wind-wave height as a fallback.
    func waveHeight(hh: String?) -> Double? {
        weathers?[TypeOfWeather.HTSGW.rawValue]?.value(hh: hh)
            ?? weathers?[TypeOfWeather.WVHGT.rawValue]?.value(hh: hh)
    }

    func wavePeriod(hh: String?) -> Double? {
        weathers?[TypeOfWeather.PERPW.rawValue]?.value(hh: hh)
            ?? weathers?[TypeOfWeather.WVPER.rawValue]?.value(hh: hh)
    }

    func waveDirection(hh: String?) -> Double? {
        weathers?[TypeOfWeather.DIRPW.rawValue]?.value(hh: hh)
            ?? weathers?[TypeOfWeather.WVDIR.rawValue]?.value(hh: hh)
    }
    
    var initializationStamp: Int {
        initStamp
    }
    var initializationDate: Date? {
        DateTime(initdate, gmtHourOffset: gmtHourOffset)?.asDate
    }
    var modelName: String? {
        guard let name = model_name,
              let match = name.firstMatch(of: /^(?:Ventus Mix|Consensus|Forecast models) \((\d+)[^)]*\)$/),
              let count = Int(match.1) else { return model_name }
        return "Forecast models (%lld)".localized(formatArguments: [count])
    }
    var numberOfWeathers: Int {
        weathers?.count ?? 0
    }
}

/// Reject corrupt temperature values returned by an upstream model. The range is
/// deliberately wider than any surface forecast we expect to show, while keeping
/// invalid encoded values from leaking into the grid or weather calculations.
private func plausibleCelsius(_ value: Double?) -> Double? {
    guard let value, value.isFinite, (-100.0 ... 100.0).contains(value) else { return nil }
    return value
}
