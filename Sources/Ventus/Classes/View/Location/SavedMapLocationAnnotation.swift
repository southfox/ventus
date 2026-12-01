#if !os(watchOS) && !os(tvOS)
import SwiftUI

/// A compact map marker for a saved location or Windguru favorite, with current forecast data when available.
struct SavedMapLocationAnnotation: View {
    let location: SavedMapLocation
    let forecast: SpotForecast?
    let hour: String?
    var isFavorite = false
    var temperatureUnit: TemperatureUnit = .celsius
    var isHighlighted = false
    var showsLabel = true
    var isLoading = false
    @State private var isHovering = false

    private var weatherSymbol: String? {
        guard let forecast else { return nil }
        return forecast.weatherSymbolNames(hour: hour ?? forecast.currentForecastHour).first
    }

    private var temperature: Double? {
        guard let forecast else { return nil }
        let selectedHour = hour ?? forecast.currentForecastHour
        return forecast.forecast?.temperatureReal(hh: selectedHour)
            ?? forecast.forecast?.temperature(hh: selectedHour)
    }

    private var temperatureText: String? {
        temperature.map { "\(temperatureUnit.value(fromCelsius: $0).forecastFormatted(precision: 0))°" }
    }

    private var isExpanded: Bool { isHighlighted || isHovering }

    var body: some View {
        VStack(spacing: 3) {
            if showsLabel || isExpanded || isLoading {
                label
                    .padding(.horizontal, 8)
                    .padding(.vertical, 5)
                    .background(.regularMaterial, in: .rect(cornerRadius: 8))
            }

            Image(systemName: isFavorite ? "star.circle.fill" : "mappin.circle.fill")
                .font(isHighlighted ? .title2 : .title3)
                .foregroundStyle(isFavorite ? .yellow : .red)
        }
        .fixedSize()
        .onHover { isHovering = $0 }
        .help(location.displayName)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel([location.displayName, temperatureText].compactMap { $0 }.joined(separator: ", "))
    }

    @ViewBuilder private var label: some View {
        if isExpanded {
            VStack(spacing: 2) {
                Text(location.displayName)
                    .lineLimit(1)
                    .font(.caption.weight(.semibold))
                conditions
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        } else {
            HStack(spacing: 4) {
                Text(location.mapLabel)
                    .lineLimit(1)
                    .font(.caption2.weight(.semibold))
                conditions
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        }
    }

    @ViewBuilder private var conditions: some View {
        if isLoading {
            ProgressView()
                .controlSize(.mini)
        } else if weatherSymbol != nil || temperatureText != nil {
            HStack(spacing: 3) {
                if let weatherSymbol {
                    Image(systemName: weatherSymbol)
                }
                if let temperatureText {
                    Text(temperatureText)
                        .monospacedDigit()
                }
            }
        }
    }
}
#endif
