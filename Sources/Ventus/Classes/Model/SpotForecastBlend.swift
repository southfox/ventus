import Foundation

public extension SpotForecast {
    static let blendedModelID = "ventus-mix"

    static func blended(
        _ forecasts: [SpotForecast],
        fineTune: WindguruFineTune = .current,
        precipitationMode: PrecipitationMixMode = ForecastPrecipitationPreferences.mixMode
    ) throws -> SpotForecast? {
        guard let base = forecasts.first,
              forecasts.count > 1,
              forecasts.allSatisfy({ $0.forecast != nil }) else {
            return forecasts.first
        }

        let sources = forecasts.compactMap(\.forecast)
        let weights = fineTuneWeights(for: forecasts, fineTune: fineTune)

        guard let baseInitStamp = base.forecast?.initStamp, baseInitStamp > 0 else {
            return forecasts.first
        }
        // sourceHourMaps[i]: canonical (base-relative) hour -> that source's own native hour key
        let sourceHourMaps: [[String: String]] = sources.map { source in
            guard source.initStamp > 0 else { return [:] }
            let initStampDelta = TimeInterval(source.initStamp - baseInitStamp)
            return source.availableHours.reduce(into: [String: String]()) { map, nativeHour in
                guard let offset = Int(nativeHour) else { return }
                let canonicalOffset = ((initStampDelta + TimeInterval(offset) * 3_600) / 3_600).rounded()
                map[String(Int(canonicalOffset))] = nativeHour
            }
        }

        let availableHours = Set(sourceHourMaps.flatMap(\.keys))
        guard !availableHours.isEmpty else { return base }

        let weatherKeys = Set(sources.flatMap { $0.weathers.map { Array($0.keys) } ?? [] })
        var blendedWeather = [String: [String: Any]]()
        for key in weatherKeys where key != TypeOfWeather.WINDIRNAME.rawValue {
            var valuesByHour = [String: Any]()
            var ceilingByHour = [String: Any]()
            for hour in availableHours {
                var values = [Double]()
                var valueWeights = [Double]()
                var weightedSum = 0.0
                var weightTotal = 0.0
                for (index, source) in sources.enumerated() {
                    guard let nativeHour = sourceHourMaps[index][hour],
                          let value = numericValue(source.weathers?[key]?.info[nativeHour], for: key) else { continue }
                    values.append(value)
                    valueWeights.append(weights[index])
                    weightedSum += value * weights[index]
                    weightTotal += weights[index]
                }
                guard !values.isEmpty else { continue }
                let average: Double
                if circularDirectionWeatherKeys.contains(key) {
                    average = circularMean(values, weights: valueWeights)
                } else if precipitationWeatherKeys.contains(key) {
                    average = precipitationMode == .fineTune && weightTotal > 0 ? weightedSum / weightTotal : median(values)
                    ceilingByHour[hour] = values.max() ?? average
                } else {
                    average = weightTotal > 0 ? weightedSum / weightTotal : values.reduce(0, +) / Double(values.count)
                }
                valuesByHour[hour] = integerWeatherKeys.contains(key)
                    ? Int(average.rounded())
                    : average
            }
            if !valuesByHour.isEmpty { blendedWeather[key] = valuesByHour }
            if !ceilingByHour.isEmpty { blendedWeather["\(key)_MAX"] = ceilingByHour }
        }

        if let directions = blendedWeather[TypeOfWeather.WINDDIR.rawValue] {
            blendedWeather[TypeOfWeather.WINDIRNAME.rawValue] = directions.reduce(into: [:]) { result, item in
                result[item.key] = WindDirection(value: Int(item.value as? Double ?? 0)).description
            }
        }

        let mixName = "Forecast models (\(forecasts.count))"
        var model: [String: Any] = blendedWeather
        model["initdate"] = base.forecast?.initdate ?? ""
        model["initstamp"] = base.forecast?.initStamp ?? 0
        model["model_name"] = mixName
        let map: [String: Any] = [
            "id_spot": base.id_spot ?? "",
            "spotname": base.spotname ?? "",
            "country": base.country ?? "",
            "id_country": base.id_country,
            "lat": base.latitude,
            "lon": base.longitude,
            "alt": base.altitude,
            "tz": base.tz ?? "",
            "gmt_hour_offset": base.gmt_hour_offset,
            "sunrise": base.sunrise ?? "",
            "sunset": base.sunset ?? "",
            "models": base.models,
            "forecast": [SpotForecast.blendedModelID: model]
        ]
        return try SpotForecast(map: map)
    }
}

private func numericValue(_ value: Any?, for weatherKey: String) -> Double? {
    let number: Double?
    switch value {
    case let value as Double:
        number = value
    case let value as Int:
        number = Double(value)
    case let value as NSNumber:
        number = value.doubleValue
    default:
        number = nil
    }
    guard let number, number.isFinite else { return nil }
    if weatherKey == TypeOfWeather.TMP.rawValue || weatherKey == TypeOfWeather.TMPE.rawValue {
        return (-100.0 ... 100.0).contains(number) ? number : nil
    }
    return number
}

private let integerWeatherKeys: Set<String> = [
    TypeOfWeather.TCDC.rawValue,
    TypeOfWeather.HCDC.rawValue,
    TypeOfWeather.MCDC.rawValue,
    TypeOfWeather.LCDC.rawValue,
    TypeOfWeather.RH.rawValue
]

private let circularDirectionWeatherKeys: Set<String> = [
    TypeOfWeather.WINDDIR.rawValue,
    TypeOfWeather.WVDIR.rawValue,
    TypeOfWeather.DIRPW.rawValue
]

private let precipitationWeatherKeys: Set<String> = [
    TypeOfWeather.APCP.rawValue,
    TypeOfWeather.APCP1.rawValue
]

private func median(_ values: [Double]) -> Double {
    let sorted = values.sorted()
    let mid = sorted.count / 2
    return sorted.count.isMultiple(of: 2) ? (sorted[mid - 1] + sorted[mid]) / 2 : sorted[mid]
}

func fineTuneWeights(for forecasts: [SpotForecast], fineTune: WindguruFineTune) -> [Double] {
    let stamps = forecasts.map { $0.forecast?.initStamp ?? 0 }
    let newest = stamps.max() ?? 0
    let weights = zip(forecasts, stamps).map { forecast, stamp in
        let age = stamp > 0 && newest > 0 ? Double(newest - stamp) / 3_600 : 0
        return fineTune.weight(id: forecast.model, name: forecast.forecast?.modelName, ageHours: age)
    }
    return weights.contains(where: { $0 > 0 }) ? weights : Array(repeating: 1, count: forecasts.count)
}

private func circularMean(_ degrees: [Double], weights: [Double]) -> Double {
    let pairs = zip(degrees.map { $0 * .pi / 180 }, weights)
    let angle = atan2(pairs.map { sin($0) * $1 }.reduce(0, +), pairs.map { cos($0) * $1 }.reduce(0, +)) * 180 / .pi
    return angle >= 0 ? angle : angle + 360
}
