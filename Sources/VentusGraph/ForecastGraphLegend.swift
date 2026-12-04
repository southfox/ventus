//
//  ForecastGraphLegendItem.swift
//  VentusGraph package
//
//  Created by Javier on 08/02/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

import SwiftUI

struct ForecastGraphSwatch: View {
    enum Style { case line, area, dot, bar, arrow, gradient([Gradient.Stop]), gradientDot([Gradient.Stop]) }

    var color: Color = .clear
    let style: Style

    var body: some View {
        content.frame(width: 22, height: 12)
    }

    @ViewBuilder private var content: some View {
        switch style {
        case .line:
            Capsule().fill(color).frame(height: 3)
        case .area:
            RoundedRectangle(cornerRadius: 2).fill(color)
        case .dot:
            Circle().fill(color)
        case .bar:
            RoundedRectangle(cornerRadius: 1).fill(color).frame(width: 5)
        case .arrow:
            Image(systemName: "arrow.down").foregroundStyle(color)
        case .gradient(let stops):
            RoundedRectangle(cornerRadius: 2)
                .fill(LinearGradient(stops: stops, startPoint: .leading, endPoint: .trailing))
        case .gradientDot(let stops):
            Circle()
                .fill(LinearGradient(stops: stops, startPoint: .leading, endPoint: .trailing))
                .frame(width: 12)
        }
    }
}

struct ForecastGraphLegendItem: View {
    let label: Text
    var color: Color = .clear
    let style: ForecastGraphSwatch.Style
    var isHidden = false

    var body: some View {
        HStack(spacing: 5) {
            ForecastGraphSwatch(color: color, style: style)
                .opacity(isHidden ? 0.3 : 1)
            label
                .lineLimit(1)
                .strikethrough(isHidden)
                .opacity(isHidden ? 0.5 : 1)
        }
        .accessibilityElement(children: .combine)
    }
}
