//
//  ForecastPrecipitationAgreement.swift
//  Ventus
//

import Foundation

/// The fraction of currently selected forecast models that predict measurable
/// precipitation. This is model agreement, not a provider-issued PoP value.
public struct ForecastPrecipitationAgreement: Sendable {
    public let rainyModelCount: Int
    public let modelCount: Int

    public var percentage: Int {
        Int((Double(rainyModelCount) / Double(modelCount) * 100).rounded())
    }

    public var isLow: Bool { percentage <= 25 }
    public var accessibilityLabel: String {
        "Rain model agreement: \(percentage) percent. \(rainyModelCount) of \(modelCount) models predict measurable precipitation."
    }
}

public extension Collection where Element == SpotForecast {
    /// Returns an agreement only when two or more selected models have usable
    /// precipitation values. Values below 0.1 mm are treated as a trace.
    func precipitationAgreement(
        hour: String?,
        relativeTo base: SpotForecast? = nil,
        threshold: Double = 0.1
    ) -> ForecastPrecipitationAgreement? {
        let precipitation = compactMap { source in
            source.forecast?.precipitationPerHour(hh: source.nativeHour(hour, relativeTo: base))
        }
        guard precipitation.count >= 2 else { return nil }
        return ForecastPrecipitationAgreement(
            rainyModelCount: precipitation.count(where: { $0 >= threshold }),
            modelCount: precipitation.count
        )
    }
}

public extension SpotForecast {
    func nativeHour(_ hour: String?, relativeTo base: SpotForecast?) -> String? {
        guard let hour,
              let base,
              let sourceInitStamp = forecast?.initStamp, sourceInitStamp > 0,
              let baseInitStamp = base.forecast?.initStamp, baseInitStamp > 0,
              let offset = Int(hour) else { return hour }
        let seconds = TimeInterval(offset) * 3_600 + TimeInterval(baseInitStamp - sourceInitStamp)
        return String(Int((seconds / 3_600).rounded()))
    }
}

public extension ForecastPrecipitationAgreement {
    static func headerSymbols(_ symbols: [String], agreement: ForecastPrecipitationAgreement?) -> [String] {
        guard let agreement, agreement.percentage > 0 else { return symbols }
        return symbols.filter { symbol in
            !symbol.contains("rain") &&
            !symbol.contains("drizzle") &&
            !symbol.contains("snow") &&
            !symbol.contains("sleet")
        }
    }
}
