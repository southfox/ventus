import SwiftUI

struct ForecastGraphInspector: View {
    let point: ForecastGraphPoint
    let title: String
    let layers: [ForecastGraphLayer]
    let swatch: (ForecastGraphLayer) -> (color: Color, style: ForecastGraphSwatch.Style)
    let windUnitLabel: String
    let waveUnitLabel: String
    let temperatureUnitLabel: String

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.tint)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
            HStack(alignment: .center) {
                Text(number(point.temperature, digits: 0) + temperatureUnitLabel)
                    .font(.system(size: 30, weight: .semibold).monospacedDigit())
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Spacer(minLength: 8)
                weatherImage
                    .font(.title)
            }
            .accessibilityElement(children: .combine)
            if !rowLayers.isEmpty {
                Divider()
                VStack(spacing: 7) {
                    ForEach(rowLayers) { layer in
                        row(layer)
                    }
                }
            }
        }
        .padding(14)
        .frame(width: 236, alignment: .leading)
        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(Color.primary.opacity(colorScheme == .dark ? 0.18 : 0.1))
        }
        .shadow(color: .black.opacity(0.15), radius: 12, y: 4)
        .accessibilityElement(children: .contain)
    }

    private var rowLayers: [ForecastGraphLayer] {
        layers.filter { $0 != .temperature && ($0 != .wave || point.wave != nil) }
    }

    private func row(_ layer: ForecastGraphLayer) -> some View {
        let swatch = swatch(layer)
        return HStack(spacing: 8) {
            ForecastGraphSwatch(color: swatch.color, style: swatch.style)
            Text(layer.title)
                .foregroundStyle(.secondary)
                .lineLimit(1)
            Spacer(minLength: 8)
            value(for: layer)
                .monospacedDigit()
                .lineLimit(1)
        }
        .font(.subheadline)
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private func value(for layer: ForecastGraphLayer) -> some View {
        switch layer {
        case .wind: Text(verbatim: "\(number(point.wind, digits: 0)) \(windUnitLabel)")
        case .gusts: Text(verbatim: "\(number(point.gust, digits: 0)) \(windUnitLabel)")
        case .cloud: Text(verbatim: "\(number(point.cloudCover, digits: 0))%")
        case .humidity: Text(verbatim: "\(number(point.humidity, digits: 0))%")
        case .pressure: Text(verbatim: point.pressure > 0 ? "\(number(point.pressure, digits: 0)) hPa" : "—")
        case .temperature: Text(verbatim: number(point.temperature, digits: 0) + temperatureUnitLabel)
        case .rain: Text(verbatim: "\(number(point.precipitation, digits: point.precipitation > 0 && point.precipitation < 10 ? 1 : 0)) mm")
        case .direction:
            if let direction = point.direction {
                HStack(spacing: 4) {
                    Image(systemName: "arrow.down").rotationEffect(.degrees(direction))
                    Text(verbatim: Self.cardinal(for: direction))
                }
            } else {
                Text(verbatim: "—")
            }
        case .wave: Text(verbatim: point.wave.map { "\(number($0, digits: 1)) \(waveUnitLabel)" } ?? "—")
        }
    }

    @ViewBuilder private var weatherImage: some View {
        let cloud = Color.secondary
        switch weatherSymbol {
        case "cloud.rain.fill":
            Image(systemName: weatherSymbol).symbolRenderingMode(.palette).foregroundStyle(cloud, .blue)
        case "cloud.fill":
            Image(systemName: weatherSymbol).foregroundStyle(cloud)
        case "cloud.sun.fill":
            Image(systemName: weatherSymbol).symbolRenderingMode(.palette).foregroundStyle(cloud, .orange)
        case "cloud.moon.fill":
            Image(systemName: weatherSymbol).symbolRenderingMode(.palette).foregroundStyle(cloud, .indigo)
        case "moon.stars.fill":
            Image(systemName: weatherSymbol).foregroundStyle(.indigo)
        default:
            Image(systemName: weatherSymbol).foregroundStyle(.orange)
        }
    }

    private var weatherSymbol: String {
        if point.precipitation >= 0.3 { return "cloud.rain.fill" }
        if point.cloudCover >= 75 { return "cloud.fill" }
        if point.cloudCover >= 30 { return point.isNight ? "cloud.moon.fill" : "cloud.sun.fill" }
        return point.isNight ? "moon.stars.fill" : "sun.max.fill"
    }

    private func number(_ value: Double, digits: Int) -> String {
        value.formatted(.number.precision(.fractionLength(digits)).grouping(.never))
    }

    static func cardinal(for degrees: Double) -> String {
        let names = ["N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"]
        let normalized = (degrees.truncatingRemainder(dividingBy: 360) + 360).truncatingRemainder(dividingBy: 360)
        return names[Int((normalized / 22.5).rounded()) % 16]
    }
}
