import StoreKit
import SwiftUI
import Ventus

@main
struct VentusClipApp: App {
    @State private var invocationURL: URL?

    var body: some Scene {
        WindowGroup {
            VentusClipView(link: VentusForecastLink(url: invocationURL) ?? VentusForecastLink(spotId: VentusForecastLink.defaultSpotId))
                .onContinueUserActivity(NSUserActivityTypeBrowsingWeb) { activity in
                    invocationURL = activity.webpageURL
                }
        }
    }
}

private struct VentusClipView: View {
    let link: VentusForecastLink
    @StateObject private var viewModel = VentusClipForecastViewModel()
    @State private var showsAppStore = false

    var body: some View {
        NavigationStack {
            Group {
                switch viewModel.state {
                case .loading:
                    ProgressView("Loading forecast…".localized)
                case let .loaded(forecast):
                    VentusClipForecastView(forecast: forecast, units: DeviceForecastPreferenceProvider().forecastUnitPreferences) {
                        showsAppStore = true
                    }
                case .failed:
                    ContentUnavailableView {
                        Label("Forecast unavailable".localized, systemImage: "icloud.slash")
                    } description: {
                        Text("Check your connection and try again.".localized)
                    } actions: {
                        Button("Try again".localized) {
                            Task { await viewModel.load(spotId: link.spotId) }
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .navigationTitle(viewModel.title ?? "Ventus")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await viewModel.load(spotId: link.spotId) }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                    .accessibilityLabel("Refresh forecast".localized)
                }
            }
        }
        .appStoreOverlay(isPresented: $showsAppStore) {
            SKOverlay.AppClipConfiguration(position: .bottom)
        }
        .task(id: link.spotId) {
            link.saveForFullApp()
            await viewModel.load(spotId: link.spotId)
        }
    }
}

private struct VentusClipForecastView: View {
    let forecast: SpotForecast
    let units: ForecastUnitPreferences
    let onGetApp: () -> Void

    private var hour: String? { forecast.currentForecastHour }
    private var data: Forecast? { forecast.forecast }

    private var nextHours: [String] {
        let hours = forecast.availableForecastHours
        guard let hour, let index = hours.firstIndex(of: hour) else { return Array(hours.prefix(6)) }
        return Array(hours.dropFirst(index + 1).prefix(6))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                HStack(alignment: .center, spacing: 18) {
                    Image(systemName: forecast.weatherSymbolName(hour: hour))
                        .symbolRenderingMode(.multicolor)
                        .font(.system(size: 56))
                        .frame(width: 72)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(temperature(hour))
                            .font(.system(size: 54, weight: .bold, design: .rounded))
                        Text(forecast.locationDisplayName())
                            .foregroundStyle(.secondary)
                    }
                }

                VStack(spacing: 0) {
                    metricRow(title: "Wind".localized, value: wind(data?.windSpeed(hh: hour)), icon: "wind")
                    Divider()
                    metricRow(title: "Gusts".localized, value: wind(data?.windGustsKnots(hh: hour)), icon: "wind")
                    Divider()
                    metricRow(title: "Rain".localized, value: rain(hour), icon: "cloud.rain")
                }
                .padding(.horizontal)
                .background(.quaternary, in: RoundedRectangle(cornerRadius: 18, style: .continuous))

                if !nextHours.isEmpty {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Next hours".localized)
                            .font(.headline)
                        HStack(spacing: 0) {
                            ForEach(nextHours, id: \.self) { item in
                                VStack(spacing: 6) {
                                    Text(hourLabel(item))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                    Image(systemName: forecast.weatherSymbolName(hour: item))
                                        .symbolRenderingMode(.multicolor)
                                        .accessibilityHidden(true)
                                    Text(wind(data?.windSpeed(hh: item), withUnit: false))
                                        .font(.subheadline.weight(.semibold))
                                }
                                .frame(maxWidth: .infinity)
                                .accessibilityElement(children: .combine)
                            }
                        }
                        Text(units.windSpeedUnit.label)
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity, alignment: .trailing)
                    }
                }

                Button(action: onGetApp) {
                    Label("Get Ventus for the full forecast".localized, systemImage: "arrow.down.app")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)

                VStack(alignment: .leading, spacing: 6) {
                    Text("Powered by Windguru".localized)
                        .font(.footnote.weight(.semibold))
                    Text("Ventus is an independently developed application and is not affiliated with or endorsed by Windguru or its forecast model providers.".localized)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
            .padding(24)
        }
    }

    private func metricRow(title: String, value: String, icon: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .frame(width: 24)
                .foregroundStyle(.tint)
                .accessibilityHidden(true)
            Text(title)
            Spacer()
            Text(value)
                .fontWeight(.semibold)
        }
        .padding(.vertical, 16)
        .accessibilityElement(children: .combine)
    }

    private func temperature(_ hour: String?) -> String {
        guard let celsius = data?.temperatureReal(hh: hour) ?? data?.temperature(hh: hour) else { return "—" }
        let value = units.temperatureUnit.value(fromCelsius: celsius)
        return "\(value.formatted(.number.precision(.fractionLength(0))))\(units.temperatureUnit.label)"
    }

    private func wind(_ knots: Double?, withUnit: Bool = true) -> String {
        guard let knots, let value = Knots(knots).value(in: units.windSpeedUnit) else { return "—" }
        let text = value.formatted(.number.precision(.fractionLength(0)))
        return withUnit ? "\(text) \(units.windSpeedUnit.label)" : text
    }

    private func rain(_ hour: String?) -> String {
        guard let millimeters = data?.precipitation1(hh: hour) ?? data?.precipitation(hh: hour) else { return "—" }
        let value = Precipitation(millimeters: millimeters).value(in: units.precipitationUnit)
        let digits = units.precipitationUnit == .millimeters ? 1 : 2
        return "\(value.formatted(.number.precision(.fractionLength(digits)))) \(units.precipitationUnit.label)"
    }

    private func hourLabel(_ hour: String) -> String {
        forecast.forecastDate(hour: hour)?.formatted(.dateTime.hour()) ?? hour
    }
}

@MainActor
private final class VentusClipForecastViewModel: ObservableObject {
    enum State {
        case loading
        case loaded(SpotForecast)
        case failed
    }

    @Published private(set) var state: State = .loading
    @Published private(set) var title: String?
    private let forecastService = ForecastWindguruService()
    private var generation = 0

    func load(spotId: String) async {
        generation += 1
        let request = generation
        state = .loading
        let forecast: SpotForecast?
        if let location = OpenMeteoSpotLoader.location(forSpotID: spotId) {
            forecast = await OpenMeteoSpotLoader.forecast(at: location, modelIDs: [])
        } else {
            forecast = try? await forecastService.bestForecast(bySpotId: spotId)
        }
        guard request == generation else { return }
        guard let forecast, !forecast.availableForecastHours.isEmpty else {
            state = .failed
            return
        }
        title = forecast.locationDisplayName()
        state = .loaded(forecast)
    }
}
