#if canImport(WidgetKit) && !os(watchOS)
import SwiftUI

struct ForecastDailyTableView: View {
    let days: [ForecastWidgetDay]
    let theme: VentusTheme
    var compact = false

    @Environment(\.colorScheme) private var colorScheme

    private var range: ClosedRange<Double> {
        let lower = days.map(\.lowValue).min() ?? 0
        let upper = max(days.map(\.highValue).max() ?? lower, lower + 1)
        return lower...upper
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Label("10-Day Forecast".localized, systemImage: "calendar")
                    .font(compact ? .subheadline.weight(.semibold) : .headline)
                    .foregroundStyle(theme.accentColor(for: colorScheme))
                Spacer()
                if compact, let unit = windUnit {
                    Text(unit)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .padding(.horizontal, padding)
            .padding(.top, compact ? 12 : 14)

            Grid(alignment: .leading, horizontalSpacing: compact ? 8 : 16, verticalSpacing: 0) {
                ForEach(Array(days.enumerated()), id: \.element.id) { index, day in
                    if index > 0 {
                        Divider().gridCellUnsizedAxes(.horizontal)
                    }
                    row(day)
                }
            }
            .padding(.horizontal, padding)
            .padding(.bottom, compact ? 6 : 10)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(theme.usesMaterial ? AnyShapeStyle(.thinMaterial) : AnyShapeStyle(Color.primary.opacity(colorScheme == .dark ? 0.08 : 0.04)))
        }
    }

    private var padding: CGFloat { compact ? 12 : 16 }

    private var windUnit: String? {
        guard let wind = days.first?.wind, let space = wind.firstIndex(of: " ") else { return nil }
        return String(wind[wind.index(after: space)...])
    }

    private func row(_ day: ForecastWidgetDay) -> some View {
        GridRow {
            Text(dayTitle(day.label))
                .font(compact ? .subheadline.weight(.semibold) : .body.weight(.semibold))
                .lineLimit(1)
                .frame(minWidth: compact ? 50 : 72, alignment: .leading)
            Image(systemName: day.symbolName)
                .font(compact ? .body : .title3)
                .symbolRenderingMode(.hierarchical)
                .frame(width: compact ? 24 : 32)
            Text(day.low)
                .font(compact ? .subheadline : .body)
                .foregroundStyle(.secondary)
                .monospacedDigit()
                .frame(minWidth: compact ? 30 : 40, alignment: .trailing)
            ForecastDailyTemperatureBar(low: day.lowValue, high: day.highValue, range: range, trackColor: theme.accentColor(for: colorScheme).opacity(0.16))
                .frame(height: compact ? 5 : 6)
                .frame(minWidth: compact ? 40 : 120, maxWidth: .infinity)
                .gridColumnAlignment(.center)
            Text(day.high)
                .font(compact ? .subheadline.weight(.semibold) : .body.weight(.semibold))
                .monospacedDigit()
                .frame(minWidth: compact ? 30 : 40, alignment: .leading)
            if compact {
                compactWind(day)
            } else {
                Rectangle()
                    .fill(.secondary.opacity(0.35))
                    .frame(width: 1, height: 22)
                windMetric(symbol: "wind", value: day.wind, degrees: day.windDirectionDegrees)
                windMetric(symbol: "wind.circle", value: day.gust, degrees: nil)
            }
        }
        .padding(.vertical, compact ? 7 : 9)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(dayTitle(day.label)), low \(day.low), high \(day.high), wind \(day.wind ?? "—"), gusts \(day.gust ?? "—")")
    }

    private func windMetric(symbol: String, value: String?, degrees: Double?) -> some View {
        HStack(spacing: 6) {
            if let degrees {
                Text(WindDirectionDisplayMode.arrow.text(forWindFrom: degrees))
                    .frame(width: 14)
            }
            Image(systemName: symbol)
                .frame(width: 20)
            Text(value ?? "—")
                .monospacedDigit()
                .lineLimit(1)
        }
        .font(.subheadline)
        .foregroundStyle(.secondary)
        .frame(minWidth: 96, alignment: .leading)
    }

    private func compactWind(_ day: ForecastWidgetDay) -> some View {
        HStack(spacing: 3) {
            if let degrees = day.windDirectionDegrees {
                Text(WindDirectionDisplayMode.arrow.text(forWindFrom: degrees))
                    .frame(width: 12)
            }
            Text(number(day.wind))
                .foregroundStyle(.primary)
            Text(verbatim: "/")
            Text(number(day.gust))
        }
        .font(.caption.monospacedDigit())
        .foregroundStyle(.secondary)
        .lineLimit(1)
        .frame(minWidth: 62, alignment: .leading)
    }

    private func number(_ value: String?) -> String {
        value.map { String($0.split(separator: " ").first ?? "—") } ?? "—"
    }

    private func dayTitle(_ label: String) -> String {
        label.prefix(1).uppercased() + label.dropFirst()
    }
}

struct ForecastDailyTemperatureBar: View {
    let low: Double
    let high: Double
    let range: ClosedRange<Double>
    let trackColor: Color

    var body: some View {
        GeometryReader { proxy in
            let width = max(proxy.size.width, 1)
            let span = max(range.upperBound - range.lowerBound, 1)
            let lowFraction = min(max((low - range.lowerBound) / span, 0), 1)
            let highFraction = min(max((high - range.lowerBound) / span, 0), 1)
            let segmentWidth = max(width * CGFloat(highFraction - lowFraction), 6)
            let leading = min(max(width * CGFloat(lowFraction), 0), width - segmentWidth)
            ZStack(alignment: .leading) {
                Capsule().fill(trackColor)
                LinearGradient(
                    colors: [
                        Color(red: 0.36, green: 0.78, blue: 0.98),
                        Color(red: 0.42, green: 0.85, blue: 0.62),
                        .yellow, .orange, .red
                    ],
                    startPoint: .leading,
                    endPoint: .trailing
                )
                .mask(alignment: .leading) {
                    Capsule().frame(width: segmentWidth).offset(x: leading)
                }
            }
        }
    }
}
#endif
