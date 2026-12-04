import SwiftUI

public enum ForecastGraphLayer: String, CaseIterable, Identifiable, Sendable {
    case wind, gusts, cloud, humidity, pressure, temperature, rain, direction, wave

    public var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .wind: "Wind"
        case .gusts: "Gusts"
        case .cloud: "Cloud cover"
        case .humidity: "Humidity"
        case .pressure: "Pressure"
        case .temperature: "Temperature"
        case .rain: "Rain"
        case .direction: "Wind direction"
        case .wave: "Wave"
        }
    }

    var detail: LocalizedStringKey {
        switch self {
        case .wind: "Average wind speed, drawn as the dark line."
        case .gusts: "Strongest gusts, drawn as the colored area. Colors follow your wind scale."
        case .cloud: "Cloud cover by layer: high clouds hang from the top, mid clouds in the middle and low clouds rise from the bottom."
        case .humidity: "Relative humidity, from 0 to 100 percent."
        case .pressure: "Sea level pressure, scaled to the range of this forecast."
        case .temperature: "Air temperature. Bubble colors follow your temperature scale."
        case .rain: "Precipitation for each step, in millimeters."
        case .direction: "Arrows point where the wind blows to."
        case .wave: "Significant wave height."
        }
    }
}

struct ForecastGraphLayerVisibility {
    var hidden: Set<ForecastGraphLayer>

    init(rawValue: String) {
        hidden = Set(rawValue.split(separator: ",").compactMap { ForecastGraphLayer(rawValue: String($0)) })
    }

    var rawValue: String {
        hidden.map(\.rawValue).sorted().joined(separator: ",")
    }

    func shows(_ layer: ForecastGraphLayer) -> Bool { !hidden.contains(layer) }

    mutating func toggle(_ layer: ForecastGraphLayer) {
        if hidden.contains(layer) { hidden.remove(layer) } else { hidden.insert(layer) }
    }

    mutating func isolate(_ layer: ForecastGraphLayer, among layers: [ForecastGraphLayer]) {
        let others = Set(layers).subtracting([layer])
        if hidden.isSuperset(of: others), !hidden.contains(layer) {
            hidden = []
        } else {
            hidden = others
        }
    }
}

struct ForecastGraphFlowLayout: Layout {
    var spacing: CGFloat = 12
    var lineSpacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(subviews: subviews, width: proposal.width ?? .infinity)
        let height = rows.last.map { $0.y + $0.height } ?? 0
        let width = rows.map(\.width).max() ?? 0
        return CGSize(width: proposal.width ?? width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let rows = arrange(subviews: subviews, width: bounds.width)
        for row in rows {
            for item in row.items {
                subviews[item.index].place(
                    at: CGPoint(x: bounds.minX + item.x, y: bounds.minY + row.y + (row.height - item.size.height) / 2),
                    proposal: ProposedViewSize(item.size)
                )
            }
        }
    }

    private struct Item { let index: Int; let x: CGFloat; let size: CGSize }
    private struct Row { var y: CGFloat; var height: CGFloat = 0; var width: CGFloat = 0; var items: [Item] = [] }

    private func arrange(subviews: Subviews, width: CGFloat) -> [Row] {
        var rows = [Row(y: 0)]
        for index in subviews.indices {
            let size = subviews[index].sizeThatFits(.unspecified)
            var row = rows[rows.count - 1]
            if !row.items.isEmpty, row.width + spacing + size.width > width {
                rows.append(Row(y: row.y + row.height + lineSpacing))
                row = rows[rows.count - 1]
            }
            let x = row.items.isEmpty ? 0 : row.width + spacing
            row.items.append(Item(index: index, x: x, size: size))
            row.width = x + size.width
            row.height = max(row.height, size.height)
            rows[rows.count - 1] = row
        }
        return rows
    }
}
