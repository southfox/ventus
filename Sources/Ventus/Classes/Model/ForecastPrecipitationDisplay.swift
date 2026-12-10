import Foundation

public enum PrecipitationMixMode: String, CaseIterable, Identifiable, Sendable {
    case median
    case average = "fineTune"

    public var id: Self { self }

    public var title: String {
        switch self {
        case .median: "Median of models"
        case .average: "Average of models"
        }
    }
}

public enum ForecastPrecipitationPreferences {
    public static let didChange = Notification.Name("ForecastPrecipitationPreferencesDidChange")
    public static let agreementKey = "forecastShowsRainModelAgreement"
    public static let mixModeKey = "forecastPrecipitationMixMode"
    public static var store: UserDefaults { UserDefaults(suiteName: "group.org.forescoop.shared") ?? .standard }

    public static var showsRainAgreement: Bool {
        get { defaults().object(forKey: agreementKey) as? Bool ?? false }
        set {
            defaults().set(newValue, forKey: agreementKey)
            NotificationCenter.default.post(name: didChange, object: nil)
        }
    }

    public static var mixMode: PrecipitationMixMode {
        get { defaults().string(forKey: mixModeKey).flatMap(PrecipitationMixMode.init(rawValue:)) ?? .median }
        set {
            defaults().set(newValue.rawValue, forKey: mixModeKey)
            NotificationCenter.default.post(name: didChange, object: nil)
        }
    }

    private static func defaults() -> UserDefaults { store }
}

public struct ForecastPrecipitationDisplay: Equatable, Sendable {
    public enum Kind: Equatable, Sendable {
        case unavailable
        case none
        case trace
        case amount
        case otherModels
    }

    public let kind: Kind
    public let value: Double?
    public let text: String

    public static let measurableMillimeters = 0.1

    public static func make(
        millimetersPerHour: Double?,
        ceilingMillimetersPerHour: Double? = nil,
        unit: PrecipitationUnit,
        format: (Double, Int) -> String = { value, precision in
            value.formatted(.number.precision(.fractionLength(precision)).locale(Locale(identifier: "en_US_POSIX")))
        }
    ) -> ForecastPrecipitationDisplay {
        guard let millimetersPerHour, millimetersPerHour.isFinite, millimetersPerHour >= 0 else {
            return ForecastPrecipitationDisplay(kind: .unavailable, value: nil, text: "—")
        }
        let precision = unit == .inches ? 2 : 1
        let smallest = pow(10, -Double(precision))
        let converted = Precipitation(millimeters: millimetersPerHour).value(in: unit)
        if converted >= smallest / 2 {
            return ForecastPrecipitationDisplay(kind: .amount, value: converted, text: format(converted, precision))
        }
        if let ceilingMillimetersPerHour, ceilingMillimetersPerHour >= measurableMillimeters {
            let ceiling = max(Precipitation(millimeters: ceilingMillimetersPerHour).value(in: unit), smallest)
            return ForecastPrecipitationDisplay(kind: .otherModels, value: ceiling, text: "≤" + format(ceiling, precision))
        }
        if millimetersPerHour > 0 {
            return ForecastPrecipitationDisplay(kind: .trace, value: converted, text: "<" + format(smallest, precision))
        }
        return ForecastPrecipitationDisplay(kind: .none, value: 0, text: "")
    }
}
