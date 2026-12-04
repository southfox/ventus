#if canImport(WidgetKit) && (os(watchOS) || os(iOS))
import SwiftUI
import WidgetKit

struct ForecastAccessoryWidgetView: View {
    let entry: ForecastWidgetEntry
    let family: WidgetFamily

    var body: some View {
        switch family {
        case .accessoryCircular:
            circular
        case .accessoryInline:
            inline
#if os(watchOS)
        case .accessoryCorner:
            corner
#endif
        default:
            rectangular
        }
    }

    private var circular: some View {
        ZStack {
            AccessoryWidgetBackground()
            Circle()
                .stroke(.secondary.opacity(0.35), lineWidth: 3)
                .padding(2)
            Circle()
                .trim(from: 0, to: windFraction)
                .stroke(.tint, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .padding(2)
                .widgetAccentable()
            VStack(spacing: 0) {
                Image(systemName: entry.symbolName)
                    .font(.system(size: 12))
                    .symbolRenderingMode(.multicolor)
                    .widgetAccentable()
                Text(shortTemperature)
                    .font(.system(size: 17, weight: .semibold, design: .rounded))
                    .minimumScaleFactor(0.6)
                HStack(spacing: 1) {
                    Text(windArrow)
                    Text(wind.value)
                }
                .font(.system(size: 10, weight: .medium, design: .rounded))
                .foregroundStyle(.secondary)
                .minimumScaleFactor(0.6)
            }
            .lineLimit(1)
            .padding(5)
        }
    }

    private var rectangular: some View {
        VStack(alignment: .leading, spacing: 1) {
            Label {
                Text(entry.locationName)
            } icon: {
                Image(systemName: "mappin.circle.fill")
            }
            .font(.caption.weight(.semibold))
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .widgetAccentable()
            HStack(alignment: .center, spacing: 6) {
                Image(systemName: entry.symbolName)
                    .font(.title3)
                    .symbolRenderingMode(.multicolor)
                    .widgetAccentable()
                Text(shortTemperature)
                    .font(.system(size: 26, weight: .semibold, design: .rounded))
                    .minimumScaleFactor(0.6)
                Rectangle()
                    .fill(.secondary.opacity(0.4))
                    .frame(width: 1)
                    .padding(.vertical, 2)
                VStack(alignment: .leading, spacing: 1) {
                    HStack(spacing: 2) {
                        Text(windArrow)
                        Text(entry.wind)
                            .fontWeight(.semibold)
                        Text("G \(gust.value)")
                            .foregroundStyle(.secondary)
                    }
                    HStack(spacing: 2) {
                        Image(systemName: "drop.fill")
                            .foregroundStyle(.tint)
                            .widgetAccentable()
                        Text(entry.rain)
                    }
                }
                .font(.caption2)
                .minimumScaleFactor(0.6)
            }
            .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var inline: some View {
        Label {
            Text("\(windArrow) \(entry.wind) · \(shortTemperature)")
        } icon: {
            Image(systemName: "wind")
        }
    }

#if os(watchOS)
    private var corner: some View {
        ZStack {
            AccessoryWidgetBackground()
            Image(systemName: entry.symbolName)
                .font(.title3)
                .symbolRenderingMode(.multicolor)
                .widgetAccentable()
        }
        .widgetLabel {
            Text("\(shortTemperature) · \(windArrow) \(entry.wind)")
        }
    }
#endif

    private var shortTemperature: String {
        var text = entry.temperature
        if text.hasSuffix("C") || text.hasSuffix("F") { text.removeLast() }
        return text
    }

    private var windArrow: String {
        WindDirectionDisplayMode.arrow.text(forWindFrom: entry.windDirectionDegrees)
    }

    private var wind: (value: String, unit: String?) { Self.measurement(entry.wind) }
    private var gust: (value: String, unit: String?) { Self.measurement(entry.gust) }

    private var windFraction: CGFloat {
        guard let value = Double(wind.value.replacingOccurrences(of: ",", with: ".")) else { return 0 }
        return CGFloat(min(max(value / Self.fullScale(for: wind.unit), 0.04), 1))
    }

    private static func measurement(_ text: String) -> (value: String, unit: String?) {
        let components = text.split(whereSeparator: \Character.isWhitespace)
        guard let value = components.first else { return ("—", nil) }
        let unit = components.dropFirst().joined(separator: " ")
        return (String(value), unit.isEmpty ? nil : unit)
    }

    private static func fullScale(for unit: String?) -> Double {
        switch unit?.lowercased() {
        case "mph": 45
        case "km/h", "kmh": 75
        case "m/s": 20
        case "bft": 12
        default: 40
        }
    }
}
#endif
