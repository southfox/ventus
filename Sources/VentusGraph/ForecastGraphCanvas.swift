//
//  ForecastGraphCanvas.swift
//  VentusGraph package
//
//  Created by Javier on 08/02/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

import SwiftUI

public struct ForecastGraphCanvas: View {
    public let points: [ForecastGraphPoint]
    public let comparisonSeries: [ForecastGraphSeries]
    @Binding public var selectedID: String?
    public let windUnitLabel: String
    public let windToKnots: Double
    public let windColorStops: [ForecastGraphColorStop]
    public let temperatureColorStops: [ForecastGraphColorStop]
    public let temperatureUnitLabel: String
    public let temperatureToCelsius: @Sendable (Double) -> Double

    @Environment(\.colorScheme) private var colorScheme
    @State private var scrollPosition = ScrollPosition(edge: .leading)
    @State private var didScrollToSelection = false

    public init(
        points: [ForecastGraphPoint],
        comparisonSeries: [ForecastGraphSeries] = [],
        selectedID: Binding<String?>,
        windUnitLabel: String,
        windToKnots: Double = 1,
        windColorStops: [ForecastGraphColorStop] = ForecastGraphScale.windKnots,
        temperatureColorStops: [ForecastGraphColorStop] = ForecastGraphScale.temperatureCelsius,
        temperatureUnitLabel: String = "°C",
        temperatureToCelsius: @escaping @Sendable (Double) -> Double = { $0 }
    ) {
        self.points = points
        self.comparisonSeries = comparisonSeries
        _selectedID = selectedID
        self.windUnitLabel = windUnitLabel
        self.windToKnots = windToKnots
        self.windColorStops = windColorStops.count > 1 ? windColorStops : ForecastGraphScale.windKnots
        self.temperatureColorStops = temperatureColorStops.count > 1 ? temperatureColorStops : ForecastGraphScale.temperatureCelsius
        self.temperatureUnitLabel = temperatureUnitLabel
        self.temperatureToCelsius = temperatureToCelsius
    }

    static let hourWidth: CGFloat = 16
    static let horizontalInset: CGFloat = 14

    private var samples: [ForecastGraphPoint] { points.filter { !$0.isAstronomyEvent } }
    private var events: [ForecastGraphPoint] { points.filter(\.isAstronomyEvent) }
    private var startDate: Date { samples.first?.date ?? .now }
    private var endDate: Date { samples.last?.date ?? .now }
    private var hourSpan: Double { max(endDate.timeIntervalSince(startDate) / 3_600, 1) }
    private var width: CGFloat { Self.horizontalInset * 2 + CGFloat(hourSpan) * Self.hourWidth }
    private var hasWaveData: Bool {
        points.contains { $0.wave != nil } || comparisonSeries.contains { $0.points.contains { $0.wave != nil } }
    }
    private var minimumHeight: CGFloat { hasWaveData ? 560 : 460 }

    private func x(for date: Date) -> CGFloat {
        Self.horizontalInset + CGFloat(date.timeIntervalSince(startDate) / 3_600) * Self.hourWidth
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            legend
            if !comparisonSeries.isEmpty {
                HStack(spacing: 10) {
                    ForEach(Array(comparisonSeries.enumerated()), id: \.element.id) { index, series in
                        ForecastGraphLegendItem(label: Text(series.name), color: comparisonColor(for: index), style: .line)
                    }
                }
                .font(.caption2)
            }
            ScrollView(.horizontal) {
                Canvas(opaque: false, colorMode: .linear, rendersAsynchronously: true) { context, size in
                    draw(in: &context, size: size)
                }
                .frame(width: width)
                .frame(minHeight: minimumHeight, maxHeight: .infinity)
                .contentShape(Rectangle())
#if !os(tvOS)
                .simultaneousGesture(SpatialTapGesture().onEnded { value in
                    selectSample(at: value.location.x)
                })
#endif
            }
            .scrollPosition($scrollPosition)
            .scrollIndicators(.hidden)
            .onScrollGeometryChange(for: CGFloat.self) { geometry in
                geometry.containerSize.width
            } action: { _, viewportWidth in
                scrollToSelection(viewportWidth: viewportWidth)
            }
        }
        .accessibilityLabel(hasWaveData
            ? "Wind, gust, cloud cover, humidity, pressure, temperature, precipitation and wave forecast graph"
            : "Wind, gust, cloud cover, humidity, pressure, temperature and precipitation forecast graph")
    }

    private var legend: some View {
        LazyVGrid(
            columns: [GridItem(.adaptive(minimum: 122), alignment: .leading)],
            alignment: .leading,
            spacing: 7
        ) {
            ForecastGraphLegendItem(label: Text("Wind"), color: .primary, style: .line)
            ForecastGraphLegendItem(label: Text("Gusts · low → strong"), style: .gradient(ForecastGraphScale.gradientStops(for: windColorStops, from: 0, to: 35)))
            ForecastGraphLegendItem(label: Text("Cloud cover"), color: .gray.opacity(0.55), style: .area)
            ForecastGraphLegendItem(label: Text("Humidity"), color: .green, style: .line)
            ForecastGraphLegendItem(label: Text("Pressure"), color: .blue, style: .line)
            ForecastGraphLegendItem(label: Text("Temperature (\(temperatureUnitLabel))"), style: .gradientDot(ForecastGraphScale.gradientStops(for: temperatureColorStops, from: 5, to: 30)))
            ForecastGraphLegendItem(label: Text("Rain"), color: .blue.opacity(0.6), style: .bar)
            ForecastGraphLegendItem(label: Text("Wind direction"), color: .primary, style: .arrow)
            if hasWaveData {
                ForecastGraphLegendItem(label: Text("Wave"), color: .indigo, style: .area)
            }
        }
        .font(.caption2)
        .foregroundStyle(.secondary)
    }

    private func selectSample(at locationX: CGFloat) {
        guard !samples.isEmpty else { return }
        let date = startDate.addingTimeInterval(Double((locationX - Self.horizontalInset) / Self.hourWidth) * 3_600)
        guard let nearest = samples.min(by: { abs($0.date.timeIntervalSince(date)) < abs($1.date.timeIntervalSince(date)) }) else { return }
        selectedID = nearest.id
    }

    private func scrollToSelection(viewportWidth: CGFloat) {
        guard !didScrollToSelection, viewportWidth > 0,
              let selected = samples.first(where: { $0.id == selectedID }) else { return }
        didScrollToSelection = true
        let target = x(for: selected.date) - viewportWidth / 3
        let maximum = max(width - viewportWidth, 0)
        scrollPosition.scrollTo(x: min(max(target, 0), maximum))
    }

    private struct Layout {
        let axis: CGRect
        let wind: CGRect
        let weather: CGRect
        let wave: CGRect?
        var top: CGFloat { wind.minY }
        var bottom: CGFloat { wave?.maxY ?? weather.maxY }
    }

    private func layout(for size: CGSize) -> Layout {
        let axis = CGRect(x: 0, y: 0, width: size.width, height: 36)
        let waveHeight: CGFloat = hasWaveData ? 90 : 0
        let available = max(size.height - axis.maxY - waveHeight - (hasWaveData ? 24 : 0) - 8, 300)
        let windHeight = (available - 30) * 0.5
        let wind = CGRect(x: 0, y: axis.maxY + 6, width: size.width, height: windHeight)
        let weather = CGRect(x: 0, y: wind.maxY + 30, width: size.width, height: available - 30 - windHeight)
        let wave = hasWaveData ? CGRect(x: 0, y: weather.maxY + 24, width: size.width, height: waveHeight) : nil
        return Layout(axis: axis, wind: wind, weather: weather, wave: wave)
    }

    private var typicalStep: Double {
        guard samples.count > 1 else { return 1 }
        let steps = zip(samples, samples.dropFirst()).map { $1.date.timeIntervalSince($0.date) / 3_600 }.sorted()
        return max(steps[steps.count / 2], 0.25)
    }

    private var labelStride: Int {
        max(Int((3 / typicalStep).rounded()), 1)
    }

    private func labelIndices(offset: Int = 0, every multiplier: Int = 1) -> [Int] {
        let stride = labelStride * multiplier
        let calendar = Calendar.autoupdatingCurrent
        let anchor = samples.firstIndex { calendar.component(.hour, from: $0.date) % 3 == 0 } ?? 0
        return samples.indices.filter { index in
            let distance = index - anchor - offset * labelStride
            return distance >= 0 && distance % stride == 0
        }
    }

    private func draw(in context: inout GraphicsContext, size: CGSize) {
        guard !samples.isEmpty else { return }
        let layout = layout(for: size)
        drawNightShading(in: &context, layout: layout)
        drawTimeAxis(in: &context, layout: layout)
        drawAstronomyEvents(in: &context, layout: layout)
        drawWindPanel(in: &context, layout: layout)
        drawWeatherPanel(in: &context, layout: layout)
        if let wave = layout.wave {
            drawWavePanel(in: &context, rect: wave)
        }
        if let selected = samples.first(where: { $0.id == selectedID }) {
            var selection = Path()
            selection.move(to: CGPoint(x: x(for: selected.date), y: layout.top))
            selection.addLine(to: CGPoint(x: x(for: selected.date), y: layout.bottom))
            context.stroke(selection, with: .color(.accentColor), style: StrokeStyle(lineWidth: 1.5, dash: [4, 4]))
        }
    }

    private func drawNightShading(in context: inout GraphicsContext, layout: Layout) {
        var intervals = [(start: Date, end: Date)]()
        for sample in samples where sample.isNight {
            if let last = intervals.last, sample.date.timeIntervalSince(last.end) <= 3 * 3_600 {
                intervals[intervals.count - 1].end = sample.date
            } else {
                intervals.append((sample.date, sample.date))
            }
        }
        for interval in intervals {
            let minX = max(x(for: interval.start.addingTimeInterval(-1_800)), Self.horizontalInset)
            let maxX = min(x(for: interval.end.addingTimeInterval(1_800)), x(for: endDate))
            let rect = CGRect(x: minX, y: layout.axis.minY, width: max(maxX - minX, 0), height: layout.bottom - layout.axis.minY)
            context.fill(Path(rect), with: .color(.secondary.opacity(0.09)))
        }
    }

    private func drawTimeAxis(in context: inout GraphicsContext, layout: Layout) {
        let calendar = Calendar.autoupdatingCurrent
        var day = calendar.startOfDay(for: startDate)
        while day <= endDate {
            let dayX = x(for: day)
            if day > startDate {
                var line = Path()
                line.move(to: CGPoint(x: dayX, y: layout.axis.minY))
                line.addLine(to: CGPoint(x: dayX, y: layout.bottom))
                context.stroke(line, with: .color(.secondary.opacity(0.45)), style: StrokeStyle(lineWidth: 1, dash: [3, 3]))
            }
            let labelX = max(dayX, Self.horizontalInset) + 4
            if labelX < x(for: endDate) - 30 {
                context.draw(
                    Text(dayLabel(for: day)).font(.caption.weight(.semibold)).foregroundStyle(.primary),
                    at: CGPoint(x: labelX, y: 9),
                    anchor: .leading
                )
            }
            guard let next = calendar.date(byAdding: .day, value: 1, to: day) else { break }
            day = next
        }

        var hour = calendar.dateInterval(of: .hour, for: startDate)?.start ?? startDate
        while hour <= endDate {
            let component = calendar.component(.hour, from: hour)
            if hour >= startDate, component % 3 == 0 {
                context.draw(
                    Text(hourLabel(for: hour)).font(.caption2.monospacedDigit()).foregroundStyle(.secondary),
                    at: CGPoint(x: x(for: hour), y: 27)
                )
            }
            hour = hour.addingTimeInterval(3_600)
        }
    }

    private func drawAstronomyEvents(in context: inout GraphicsContext, layout: Layout) {
        for event in events {
            guard let symbolName = astronomySymbolName(for: event.id) else { continue }
            let eventX = x(for: event.date)
            guard eventX >= Self.horizontalInset, eventX <= x(for: endDate) else { continue }
            let color: Color = event.id.hasPrefix("moon:") ? .indigo : .orange
            context.draw(
                Text(Image(systemName: symbolName)).font(.caption2).foregroundStyle(color),
                at: CGPoint(x: eventX, y: layout.wind.minY + 6)
            )
        }
    }

    private func drawWindPanel(in context: inout GraphicsContext, layout: Layout) {
        let rect = layout.wind
        let allGusts = samples.map(\.gust) + comparisonSeries.flatMap { $0.points.map(\.gust) }
        let maximum = max((allGusts.max() ?? 1) * 1.18, 10 / max(windToKnots, .ulpOfOne))
        let plotTop = rect.minY + 18
        let y: (Double) -> CGFloat = { rect.maxY - CGFloat(max($0, 0) / maximum) * (rect.maxY - plotTop) }
        let xs = samples.map { x(for: $0.date) }

        var gustArea = smoothPath(samples.map(\.gust), xs: xs, y: y)
        gustArea.addLine(to: CGPoint(x: xs[xs.count - 1], y: rect.maxY))
        gustArea.addLine(to: CGPoint(x: xs[0], y: rect.maxY))
        gustArea.closeSubpath()
        let stops = ForecastGraphScale.gradientStops(
            for: windColorStops,
            from: 0,
            to: maximum * windToKnots,
            opacity: colorScheme == .dark ? 0.72 : 0.85
        )
        context.fill(gustArea, with: .linearGradient(
            Gradient(stops: stops),
            startPoint: CGPoint(x: 0, y: rect.maxY),
            endPoint: CGPoint(x: 0, y: plotTop)
        ))

        var baseline = Path()
        baseline.move(to: CGPoint(x: xs[0], y: rect.maxY))
        baseline.addLine(to: CGPoint(x: xs[xs.count - 1], y: rect.maxY))
        context.stroke(baseline, with: .color(.secondary.opacity(0.35)), lineWidth: 1)

        for (seriesIndex, series) in comparisonSeries.enumerated() {
            let valuesByID = Dictionary(series.points.map { ($0.id, $0.wind) }, uniquingKeysWith: { first, _ in first })
            let values = samples.map { valuesByID[$0.id] ?? $0.wind }
            context.stroke(smoothPath(values, xs: xs, y: y), with: .color(comparisonColor(for: seriesIndex)), lineWidth: 1.5)
        }
        context.stroke(smoothPath(samples.map(\.wind), xs: xs, y: y), with: .color(.primary), lineWidth: 2)

        var labels = context
        labels.addFilter(.shadow(color: colorScheme == .dark ? .black.opacity(0.9) : .white.opacity(0.95), radius: 1.5))
        for index in labelIndices() {
            let sample = samples[index]
            let gustPoint = CGPoint(x: xs[index], y: y(sample.gust))
            let windPoint = CGPoint(x: xs[index], y: y(sample.wind))
            if windPoint.y - gustPoint.y >= 14 {
                context.draw(
                    Text(sample.gust, format: .number.precision(.fractionLength(0)))
                        .font(.caption2.monospacedDigit())
                        .foregroundStyle(.secondary),
                    at: CGPoint(x: gustPoint.x, y: gustPoint.y - 8)
                )
            }
            labels.draw(
                Text(sample.wind, format: .number.precision(.fractionLength(0)))
                    .font(.caption2.monospacedDigit().weight(.semibold)),
                at: CGPoint(x: windPoint.x, y: windPoint.y - 9)
            )
            if let direction = sample.direction {
                var arrow = labels
                arrow.translateBy(x: windPoint.x, y: min(windPoint.y + 14, rect.maxY + 14))
                arrow.rotate(by: .degrees(direction))
                arrow.draw(Text(Image(systemName: "arrow.down")).font(.caption2.weight(.bold)), at: .zero)
            }
        }

        context.draw(
            Text(windUnitLabel).font(.caption2).foregroundStyle(.secondary),
            at: CGPoint(x: Self.horizontalInset, y: plotTop - 6),
            anchor: .leading
        )
    }

    private func drawWeatherPanel(in context: inout GraphicsContext, layout: Layout) {
        let rect = layout.weather
        let xs = samples.map { x(for: $0.date) }
        drawClouds(in: &context, rect: rect, xs: xs)

        for (index, sample) in samples.enumerated() where sample.precipitation > 0.05 {
            let barHeight = min(CGFloat(sample.precipitation) * 14, rect.height * 0.4)
            let barWidth = max(Self.hourWidth * CGFloat(typicalStep) - 3, 3)
            context.fill(
                Path(roundedRect: CGRect(x: xs[index] - barWidth / 2, y: rect.maxY - barHeight, width: barWidth, height: barHeight), cornerRadius: 1),
                with: .color(.blue.opacity(0.55))
            )
            if sample.precipitation >= 1, labelIndices().contains(index) {
                context.draw(
                    Text(sample.precipitation, format: .number.precision(.fractionLength(0...1)))
                        .font(.caption2.monospacedDigit())
                        .foregroundStyle(.blue),
                    at: CGPoint(x: xs[index], y: rect.maxY - barHeight - 7)
                )
            }
        }

        let inner = rect.insetBy(dx: 0, dy: 14)
        let humidityY: (Double) -> CGFloat = { inner.maxY - CGFloat(min(max($0, 0), 100) / 100) * inner.height }
        context.stroke(smoothPath(samples.map(\.humidity), xs: xs, y: humidityY), with: .color(.green), lineWidth: 1.5)
        for index in labelIndices(every: 2) {
            context.draw(
                Text(samples[index].humidity, format: .number.precision(.fractionLength(0)))
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(.green),
                at: CGPoint(x: xs[index], y: humidityY(samples[index].humidity) + 9)
            )
        }

        let pressures = samples.map(\.pressure).filter { $0 > 0 }
        if let low = pressures.min(), let high = pressures.max() {
            let center = (low + high) / 2
            let halfSpan = max((high - low) / 2 + 2, 6)
            let pressureY: (Double) -> CGFloat = { value in
                let normalized = (value - (center - halfSpan)) / (halfSpan * 2)
                return inner.maxY - CGFloat(normalized) * inner.height
            }
            let values = samples.map { $0.pressure > 0 ? $0.pressure : center }
            context.stroke(smoothPath(values, xs: xs, y: pressureY), with: .color(.blue), lineWidth: 1.5)
            for index in labelIndices(offset: 1, every: 2) where samples[index].pressure > 0 {
                context.draw(
                    Text(samples[index].pressure, format: .number.precision(.fractionLength(0)).grouping(.never))
                        .font(.caption2.monospacedDigit())
                        .foregroundStyle(.blue),
                    at: CGPoint(x: xs[index], y: pressureY(samples[index].pressure) - 8)
                )
            }
        }

        let temperatures = samples.map(\.temperature)
        if let low = temperatures.min(), let high = temperatures.max() {
            let center = (low + high) / 2
            let halfSpan = max((high - low) / 2 + 1.5, 4)
            let band = inner.insetBy(dx: 0, dy: 10)
            let temperatureY: (Double) -> CGFloat = { value in
                let normalized = (value - (center - halfSpan)) / (halfSpan * 2)
                return band.maxY - CGFloat(normalized) * band.height
            }
            context.stroke(smoothPath(temperatures, xs: xs, y: temperatureY), with: .color(.primary.opacity(0.7)), lineWidth: 1)
            for index in labelIndices() {
                let value = samples[index].temperature
                let center = CGPoint(x: xs[index], y: temperatureY(value))
                let circle = Path(ellipseIn: CGRect(x: center.x - 10, y: center.y - 10, width: 20, height: 20))
                context.fill(circle, with: .color(ForecastGraphScale.color(for: temperatureToCelsius(value), in: temperatureColorStops)))
                context.stroke(circle, with: .color(.black.opacity(0.55)), lineWidth: 0.75)
                context.draw(
                    Text(value, format: .number.precision(.fractionLength(0)))
                        .font(.caption2.weight(.bold).monospacedDigit())
                        .foregroundStyle(.black),
                    at: center
                )
            }
        }
    }

    private func drawClouds(in context: inout GraphicsContext, rect: CGRect, xs: [CGFloat]) {
        let hasLayers = samples.contains { $0.cloudCoverLow != nil || $0.cloudCoverMid != nil || $0.cloudCoverHigh != nil }
        let layerHeight = rect.height * 0.32
        func fraction(_ value: Double?) -> CGFloat { CGFloat(min(max(value ?? 0, 0), 100) / 100) }

        if hasLayers {
            let high = samples.map { Double(fraction($0.cloudCoverHigh)) }
            var highArea = Path()
            highArea.move(to: CGPoint(x: xs[0], y: rect.minY))
            appendCurve(to: &highArea, values: high, xs: xs, y: { rect.minY + CGFloat($0) * layerHeight })
            highArea.addLine(to: CGPoint(x: xs[xs.count - 1], y: rect.minY))
            highArea.closeSubpath()
            context.fill(highArea, with: .color(.gray.opacity(0.22)))

            let mid = samples.map { Double(fraction($0.cloudCoverMid)) }
            var midArea = Path()
            appendCurve(to: &midArea, values: mid, xs: xs, y: { rect.midY - CGFloat($0) * layerHeight / 2 })
            appendCurve(to: &midArea, values: mid.reversed(), xs: xs.reversed(), y: { rect.midY + CGFloat($0) * layerHeight / 2 })
            midArea.closeSubpath()
            context.fill(midArea, with: .color(.gray.opacity(0.32)))

            let low = samples.map { Double(fraction($0.cloudCoverLow)) }
            var lowArea = Path()
            lowArea.move(to: CGPoint(x: xs[0], y: rect.maxY))
            appendCurve(to: &lowArea, values: low, xs: xs, y: { rect.maxY - CGFloat($0) * layerHeight })
            lowArea.addLine(to: CGPoint(x: xs[xs.count - 1], y: rect.maxY))
            lowArea.closeSubpath()
            context.fill(lowArea, with: .color(.gray.opacity(0.45)))
        } else {
            let total = samples.map { Double(fraction($0.cloudCover)) }
            var area = Path()
            area.move(to: CGPoint(x: xs[0], y: rect.minY))
            appendCurve(to: &area, values: total, xs: xs, y: { rect.minY + CGFloat($0) * rect.height * 0.5 })
            area.addLine(to: CGPoint(x: xs[xs.count - 1], y: rect.minY))
            area.closeSubpath()
            context.fill(area, with: .color(.gray.opacity(0.35)))
        }
    }

    private func drawWavePanel(in context: inout GraphicsContext, rect: CGRect) {
        let xs = samples.map { x(for: $0.date) }
        let maxWave = max((samples.compactMap(\.wave) + comparisonSeries.flatMap { $0.points.compactMap(\.wave) }).max() ?? 1, 1)
        let waveY: (Double) -> CGFloat = { rect.maxY - CGFloat($0 / maxWave) * (rect.height - 14) }
        let waveValues = samples.map { $0.wave ?? 0 }
        var waveArea = smoothPath(waveValues, xs: xs, y: waveY)
        waveArea.addLine(to: CGPoint(x: xs[xs.count - 1], y: rect.maxY))
        waveArea.addLine(to: CGPoint(x: xs[0], y: rect.maxY))
        waveArea.closeSubpath()
        context.fill(waveArea, with: .color(.indigo.opacity(0.25)))
        context.stroke(smoothPath(waveValues, xs: xs, y: waveY), with: .color(.indigo), lineWidth: 1.5)
        for index in labelIndices() where samples[index].wave != nil {
            let point = CGPoint(x: xs[index], y: waveY(samples[index].wave ?? 0))
            context.draw(
                Text(samples[index].wave ?? 0, format: .number.precision(.fractionLength(1))).font(.caption2.monospacedDigit()),
                at: CGPoint(x: point.x, y: point.y - 9)
            )
        }
    }

    private func smoothPath(_ values: [Double], xs: [CGFloat], y: (Double) -> CGFloat) -> Path {
        var path = Path()
        appendCurve(to: &path, values: values, xs: xs, y: y)
        return path
    }

    private func appendCurve(to path: inout Path, values: [Double], xs: [CGFloat], y: (Double) -> CGFloat) {
        guard !values.isEmpty, values.count == xs.count else { return }
        func point(_ index: Int) -> CGPoint { CGPoint(x: xs[index], y: y(values[index])) }
        if path.isEmpty {
            path.move(to: point(0))
        } else {
            path.addLine(to: point(0))
        }
        guard values.count > 1 else { return }
        for index in 0..<(values.count - 1) {
            let previous = point(max(index - 1, 0))
            let start = point(index)
            let end = point(index + 1)
            let next = point(min(index + 2, values.count - 1))
            let control1 = CGPoint(x: start.x + (end.x - previous.x) / 6, y: start.y + (end.y - previous.y) / 6)
            let control2 = CGPoint(x: end.x - (next.x - start.x) / 6, y: end.y - (next.y - start.y) / 6)
            path.addCurve(to: end, control1: control1, control2: control2)
        }
    }

    private func dayLabel(for date: Date) -> String {
        date.formatted(.dateTime.weekday(.abbreviated).day().month(.defaultDigits))
    }

    private func hourLabel(for date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = .autoupdatingCurrent
        formatter.setLocalizedDateFormatFromTemplate("j")
        let text = formatter.string(from: date)
        return formatter.dateFormat.contains("a") ? text : "\(text)h"
    }

    private func comparisonColor(for index: Int) -> Color {
        [.purple, .orange, .pink, .teal, .indigo][index % 5]
    }

    private func astronomySymbolName(for id: String) -> String? {
        guard id.hasPrefix("sun:") || id.hasPrefix("moon:") else { return nil }
        let parts = id.split(separator: ":", omittingEmptySubsequences: false).map(String.init)
        return parts.count >= 3 ? parts[1] : nil
    }
}
