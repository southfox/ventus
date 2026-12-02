
import SwiftUI

public struct ForecastGraphColorStop: Sendable {
    public let value: Double
    public let red: Double
    public let green: Double
    public let blue: Double

    public init(_ value: Double, _ red: Double, _ green: Double, _ blue: Double) {
        self.value = value
        self.red = red
        self.green = green
        self.blue = blue
    }

    var color: Color { Color(red: red, green: green, blue: blue) }
}

public enum ForecastGraphScale {
    public static let windKnots: [ForecastGraphColorStop] = [
        .init(0, 0.86, 0.97, 1.00),
        .init(5, 0.55, 0.92, 1.00),
        .init(9, 0.42, 0.93, 0.78),
        .init(13, 0.55, 0.90, 0.35),
        .init(17, 1.00, 0.91, 0.35),
        .init(21, 1.00, 0.66, 0.26),
        .init(25, 0.95, 0.38, 0.36),
        .init(30, 0.86, 0.30, 0.74),
        .init(40, 0.56, 0.30, 0.86)
    ]

    public static let temperatureCelsius: [ForecastGraphColorStop] = [
        .init(-10, 0.62, 0.55, 0.95),
        .init(0, 0.62, 0.82, 1.00),
        .init(5, 0.55, 0.92, 0.95),
        .init(10, 0.70, 0.93, 0.55),
        .init(15, 1.00, 0.93, 0.40),
        .init(20, 1.00, 0.80, 0.30),
        .init(25, 1.00, 0.60, 0.25),
        .init(30, 0.93, 0.33, 0.25),
        .init(35, 0.75, 0.15, 0.20)
    ]

    public static func color(for value: Double, in stops: [ForecastGraphColorStop]) -> Color {
        guard !stops.isEmpty else { return .clear }
        return interpolated(value, in: stops).color
    }

    public static func gradientStops(
        for stops: [ForecastGraphColorStop],
        from lowerValue: Double,
        to upperValue: Double,
        opacity: Double = 1,
        dimsBrightColors: Bool = false
    ) -> [Gradient.Stop] {
        let span = max(upperValue - lowerValue, .ulpOfOne)
        func adjusted(_ stop: ForecastGraphColorStop) -> Color {
            let luminance = 0.2126 * stop.red + 0.7152 * stop.green + 0.0722 * stop.blue
            let alpha = dimsBrightColors && luminance > 0.8 ? min(opacity, 0.3) : opacity
            return stop.color.opacity(alpha)
        }
        var result = [Gradient.Stop(color: adjusted(interpolated(lowerValue, in: stops)), location: 0)]
        for stop in stops where stop.value > lowerValue && stop.value < upperValue {
            result.append(Gradient.Stop(color: adjusted(stop), location: (stop.value - lowerValue) / span))
        }
        result.append(Gradient.Stop(color: adjusted(interpolated(upperValue, in: stops)), location: 1))
        return result
    }

    static func interpolated(_ value: Double, in stops: [ForecastGraphColorStop]) -> ForecastGraphColorStop {
        guard let first = stops.first, let last = stops.last else { return .init(value, 0, 0, 0) }
        if value <= first.value { return .init(value, first.red, first.green, first.blue) }
        if value >= last.value { return .init(value, last.red, last.green, last.blue) }
        guard let upperIndex = stops.firstIndex(where: { $0.value >= value }), upperIndex > 0 else { return last }
        let lower = stops[upperIndex - 1]
        let upper = stops[upperIndex]
        let fraction = (value - lower.value) / max(upper.value - lower.value, .ulpOfOne)
        return .init(
            value,
            lower.red + (upper.red - lower.red) * fraction,
            lower.green + (upper.green - lower.green) * fraction,
            lower.blue + (upper.blue - lower.blue) * fraction
        )
    }
}
