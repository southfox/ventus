import SwiftUI

struct VentusGuideIllustrationView: View {
    let illustration: VentusGuideIllustration
    @Environment(\.ventusTheme) private var theme

    private var accent: Color { theme.accentColor }

    var body: some View {
        Group {
            switch illustration {
            case .welcome: welcome
            case .header: header
            case .dashboard: dashboard
            case .grid: grid
            case .graph: graph
            case .models: models
            case .overview: overview
            case .rain: rain
            case .settings: settings
            case .widget: widgets
            case .mac: mac
            case .sources: sources
            }
        }
        .frame(maxWidth: 360)
    }

    private var welcome: some View {
        HStack(spacing: 10) {
            Image(systemName: "wind")
                .font(.system(size: 34, weight: .semibold))
                .foregroundStyle(.tint)
            VStack(alignment: .leading, spacing: 5) {
                ForEach(0..<3, id: \.self) { row in
                    Capsule()
                        .fill(accent.opacity(0.25 + Double(row) * 0.2))
                        .frame(width: CGFloat(70 - row * 14), height: 6)
                }
            }
        }
    }

    private var locationBar: some View {
        HStack(spacing: 4) {
            Image(systemName: "mappin.circle.fill")
            Text(verbatim: "Bariloche").font(.caption.bold())
            Image(systemName: "chevron.down").font(.system(size: 8, weight: .bold))
            Spacer(minLength: 4)
            Image(systemName: "map")
        }
        .foregroundStyle(.tint)
        .padding(.horizontal, 8)
        .padding(.vertical, 5)
        .background(Color.secondary.opacity(0.12), in: RoundedRectangle(cornerRadius: 7))
    }

    private var header: some View {
        VStack(spacing: 8) {
            locationBar
            HStack(spacing: 4) {
                ForEach(["All", "Favorites", "Discover"], id: \.self) { filter in
                    Text(filter.localized)
                        .font(.caption2)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 3)
                        .background(filter == "All" ? accent.opacity(0.3) : Color.secondary.opacity(0.12), in: Capsule())
                }
                Spacer(minLength: 0)
            }
            ForEach(0..<3, id: \.self) { row in
                HStack(spacing: 6) {
                    Image(systemName: row == 0 ? "checkmark.circle.fill" : "mappin")
                        .foregroundStyle(row == 0 ? accent : .secondary)
                    Capsule().fill(Color.secondary.opacity(0.25)).frame(width: 90, height: 6)
                    Spacer(minLength: 0)
                    if row < 2 { Image(systemName: "star.fill").foregroundStyle(.yellow).font(.caption) }
                }
            }
        }
    }

    private var dashboard: some View {
        VStack(spacing: 8) {
            locationBar
            HStack(alignment: .center, spacing: 12) {
                Image(systemName: "cloud.sun.fill")
                    .symbolRenderingMode(.multicolor)
                    .font(.system(size: 30))
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: "14°").font(.title2.bold())
                    Text(verbatim: "12 kn ↗").font(.caption).foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
            }
            HStack(spacing: 4) {
                ForEach(0..<6, id: \.self) { hour in
                    RoundedRectangle(cornerRadius: 4)
                        .fill(hour == 2 ? accent.opacity(0.6) : Color.secondary.opacity(0.15))
                        .frame(height: 18)
                }
            }
        }
    }

    private var grid: some View {
        VStack(spacing: 3) {
            ForEach(0..<5, id: \.self) { row in
                HStack(spacing: 3) {
                    Capsule().fill(accent.opacity(0.55)).frame(width: 40, height: 6)
                    ForEach(0..<6, id: \.self) { column in
                        RoundedRectangle(cornerRadius: 2)
                            .fill(cellColor(row: row, column: column))
                            .frame(height: 14)
                            .overlay {
                                if column == 2 {
                                    RoundedRectangle(cornerRadius: 2).stroke(accent, lineWidth: 1.5)
                                }
                            }
                    }
                }
                .padding(.leading, row >= 3 ? 10 : 0)
            }
        }
    }

    private func cellColor(row: Int, column: Int) -> Color {
        let strength = Double((row * 2 + column * 3) % 7) / 7
        return row == 0 ? accent.opacity(0.15 + strength * 0.6) : Color.secondary.opacity(0.1 + strength * 0.2)
    }

    private var graph: some View {
        VStack(spacing: 6) {
            ZStack(alignment: .topLeading) {
                GeometryReader { proxy in
                    let size = proxy.size
                    Path { path in
                        let values: [CGFloat] = [0.6, 0.45, 0.5, 0.3, 0.2, 0.35, 0.5, 0.4]
                        for (index, value) in values.enumerated() {
                            let point = CGPoint(x: size.width * CGFloat(index) / CGFloat(values.count - 1), y: size.height * value)
                            index == 0 ? path.move(to: point) : path.addLine(to: point)
                        }
                    }
                    .stroke(accent, style: StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round))
                    Path { path in
                        let values: [CGFloat] = [0.8, 0.75, 0.7, 0.72, 0.65, 0.6, 0.66, 0.7]
                        for (index, value) in values.enumerated() {
                            let point = CGPoint(x: size.width * CGFloat(index) / CGFloat(values.count - 1), y: size.height * value)
                            index == 0 ? path.move(to: point) : path.addLine(to: point)
                        }
                    }
                    .stroke(Color.orange, style: StrokeStyle(lineWidth: 2, dash: [4, 3]))
                    Rectangle()
                        .fill(Color.secondary.opacity(0.5))
                        .frame(width: 1, height: size.height)
                        .offset(x: size.width * 0.57)
                    Text(verbatim: "15 kn · 12°")
                        .font(.caption2.bold())
                        .padding(4)
                        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 5))
                        .offset(x: size.width * 0.6, y: 2)
                }
            }
            .frame(height: 90)
            HStack(spacing: 8) {
                legend("Wind", color: accent, isOn: true)
                legend("Temperature", color: .orange, isOn: true)
                legend("Rain", color: .blue, isOn: false)
            }
        }
    }

    private func legend(_ title: String, color: Color, isOn: Bool) -> some View {
        HStack(spacing: 3) {
            Circle().fill(isOn ? color : Color.secondary.opacity(0.3)).frame(width: 7, height: 7)
            Text(title.localized).font(.caption2).foregroundStyle(isOn ? .primary : .secondary)
                .strikethrough(!isOn)
        }
    }

    private var models: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Atmospheric models".localized).font(.caption2.bold()).foregroundStyle(.secondary)
            HStack(spacing: 5) {
                ForEach(["GFS", "ICON", "ECMWF"], id: \.self) { model in
                    tile(model, isOn: model != "GFS")
                }
            }
            Text("Marine models".localized).font(.caption2.bold()).foregroundStyle(.secondary)
            HStack(spacing: 5) {
                tile("GFS Wave", isOn: true)
                Spacer(minLength: 0)
            }
        }
    }

    private func tile(_ title: String, isOn: Bool) -> some View {
        HStack(spacing: 3) {
            Image(systemName: isOn ? "checkmark.circle.fill" : "circle")
            Text(verbatim: title).font(.caption2.bold())
        }
        .foregroundStyle(isOn ? accent : .secondary)
        .padding(.horizontal, 7)
        .padding(.vertical, 6)
        .background(isOn ? accent.opacity(0.15) : Color.secondary.opacity(0.08), in: RoundedRectangle(cornerRadius: 7))
    }

    private var overview: some View {
        VStack(spacing: 6) {
            HStack(spacing: 6) {
                ForEach(0..<4, id: \.self) { day in
                    VStack(spacing: 3) {
                        Image(systemName: ["sun.max.fill", "cloud.sun.fill", "cloud.rain.fill", "wind"][day])
                            .symbolRenderingMode(.multicolor)
                        Capsule().fill(accent.opacity(0.4)).frame(width: 24, height: 5)
                        Capsule().fill(Color.secondary.opacity(0.25)).frame(width: 18, height: 5)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            VStack(alignment: .leading, spacing: 4) {
                ForEach(0..<3, id: \.self) { line in
                    Capsule().fill(Color.secondary.opacity(0.22)).frame(width: CGFloat(200 - line * 40), height: 5)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var rain: some View {
        HStack(alignment: .bottom, spacing: 6) {
            rainCell(text: "1.2", height: 40, color: .blue)
            rainCell(text: "0.4", height: 20, color: .blue)
            rainCell(text: "<0.1", height: 6, color: .blue)
            rainCell(text: "≤0.3", height: 14, color: .gray)
            rainCell(text: "", height: 0, color: .clear)
        }
    }

    private func rainCell(text: String, height: CGFloat, color: Color) -> some View {
        VStack(spacing: 4) {
            RoundedRectangle(cornerRadius: 3)
                .fill(color.opacity(0.6))
                .frame(width: 26, height: max(height, 1))
            Text(verbatim: text)
                .font(.caption2.monospacedDigit())
                .foregroundStyle(color == .gray ? .secondary : .primary)
                .frame(height: 14)
        }
        .frame(height: 64, alignment: .bottom)
    }

    private var settings: some View {
        VStack(spacing: 7) {
            settingsRow("thermometer.medium", value: "°C")
            settingsRow("wind", value: "kn")
            settingsRow("circle.righthalf.filled", value: "System".localized)
            settingsRow("globe", value: "System".localized)
        }
    }

    private func settingsRow(_ symbol: String, value: String) -> some View {
        HStack(spacing: 8) {
            Image(systemName: symbol).foregroundStyle(.tint).frame(width: 18)
            Capsule().fill(Color.secondary.opacity(0.22)).frame(width: 80, height: 6)
            Spacer(minLength: 0)
            Text(verbatim: value).font(.caption2.bold()).foregroundStyle(.tint)
        }
    }

    private var widgets: some View {
        HStack(alignment: .center, spacing: 14) {
            VStack(alignment: .leading, spacing: 4) {
                Text(verbatim: "Bariloche").font(.caption2.bold())
                Image(systemName: "cloud.sun.fill").symbolRenderingMode(.multicolor).font(.title3)
                Text(verbatim: "14°").font(.headline)
                Text(verbatim: "12 kn").font(.caption2).foregroundStyle(.secondary)
            }
            .padding(10)
            .frame(width: 108, height: 112, alignment: .topLeading)
            .background(accent.opacity(0.15), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            ZStack {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .fill(Color.black.opacity(0.85))
                    .frame(width: 70, height: 84)
                VStack(spacing: 2) {
                    Image(systemName: "wind").foregroundStyle(accent)
                    Text(verbatim: "12 kn").font(.caption2.bold()).foregroundStyle(.white)
                }
            }
        }
    }

    private var mac: some View {
        VStack(spacing: 0) {
            HStack(spacing: 4) {
                Circle().fill(.red).frame(width: 7, height: 7)
                Circle().fill(.yellow).frame(width: 7, height: 7)
                Circle().fill(.green).frame(width: 7, height: 7)
                Spacer()
            }
            .padding(6)
            .background(Color.secondary.opacity(0.15))
            HStack(spacing: 6) {
                RoundedRectangle(cornerRadius: 4).fill(accent.opacity(0.2)).frame(width: 60)
                grid
            }
            .padding(6)
        }
        .background(Color.secondary.opacity(0.06), in: RoundedRectangle(cornerRadius: 8))
        .overlay(alignment: .bottomTrailing) {
            Image(systemName: "cursorarrow").font(.title3).offset(x: -40, y: -12)
        }
    }

    private var sources: some View {
        HStack(spacing: 12) {
            Image(systemName: "globe.americas.fill").font(.system(size: 30)).foregroundStyle(.tint)
            Image(systemName: "arrow.right").foregroundStyle(.secondary)
            Image(systemName: "wind").font(.system(size: 26)).foregroundStyle(.tint)
            Image(systemName: "arrow.right").foregroundStyle(.secondary)
            Image(systemName: "iphone").font(.system(size: 30)).foregroundStyle(.tint)
        }
    }
}
