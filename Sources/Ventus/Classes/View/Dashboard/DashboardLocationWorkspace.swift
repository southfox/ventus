#if !os(watchOS)
@preconcurrency import MapKit
import SwiftUI

@MainActor
struct DashboardLocationWorkspace: View {
    let savedLocations: [SavedMapLocation]
    let favoriteLocations: [SavedMapLocation]
    @Binding var mapPosition: MapCameraPosition
    @Binding var selectedLocationID: SavedMapLocation.ID?
    let selectedHour: String?
    let forecast: SpotForecast?
    var temperatureUnit: TemperatureUnit = DeviceForecastPreferences.temperatureUnit
    var loadingLocationID: SavedMapLocation.ID?
    let onManageLocations: () -> Void
    let onSelectLocation: (SavedMapLocation) -> Void
    @State private var visibleSpan: MKCoordinateSpan?

    private var locations: [SavedMapLocation] {
        LocationList<EmptyView>.merged(
            savedLocations: savedLocations,
            favoriteLocations: favoriteLocations
        )
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack {
                Label("Choose location", systemImage: "mappin.and.ellipse")
                    .font(.title2.bold())
                Spacer()
                Button("Manage locations", systemImage: "slider.horizontal.3", action: onManageLocations)
            }

            Map(position: $mapPosition, selection: $selectedLocationID) {
                ForecastLocationAnnotations(
                    savedLocations: savedLocations,
                    favoriteLocations: favoriteLocations,
                    forecast: forecast,
                    selectedHour: selectedHour,
                    temperatureUnit: temperatureUnit,
                    highlightedLocationID: selectedLocationID,
                    loadingLocationID: loadingLocationID,
                    showsAllLabels: (visibleSpan?.latitudeDelta ?? 0) <= Self.allLabelsSpan
                )
            }
            .frame(height: 280)
            .clipShape(.rect(cornerRadius: 16))
            .onMapCameraChange(frequency: .onEnd) { context in
                visibleSpan = context.region.span
            }
            .onAppear {
                guard !mapPosition.positionedByUser else { return }
                centerOnCurrentSpot()
            }
            .onChange(of: forecast?.identifier) {
                guard selectedLocationID == nil else { return }
                centerOnCurrentSpot()
            }
            .onChange(of: locations.map(\.id)) {
                guard forecast == nil, selectedLocationID == nil, !mapPosition.positionedByUser else { return }
                centerOnCurrentSpot()
            }
            .onChange(of: selectedLocationID) { _, locationID in
                guard let locationID, let location = locations.first(where: { $0.id == locationID }) else { return }
                select(location)
            }

            if locations.isEmpty {
                ContentUnavailableView("No saved locations", systemImage: "mappin.slash", description: Text("Use Manage locations to search, pick, and save a location."))
                    .frame(maxWidth: .infinity)
            } else {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 220), spacing: 12)], spacing: 12) {
                    LocationList(
                        savedLocations: savedLocations,
                        favoriteLocations: favoriteLocations
                    ) { location, isFavorite in
                        SavedLocationRow(
                            location: location,
                            isFavorite: isFavorite,
                            onSelect: { select(location) }
                        )
                        .overlay(alignment: .trailing) {
                            if location.id == loadingLocationID {
                                ProgressView()
                                    .controlSize(.small)
                                    .accessibilityLabel(Text("Loading forecast…"))
                            }
                        }
                        .padding(12)
                        .background(.thinMaterial, in: .rect(cornerRadius: 12))
                    }
                }
            }
        }
        .padding(.top, 8)
    }

    private func select(_ location: SavedMapLocation) {
        mapPosition = .region(MKCoordinateRegion(
            center: location.coordinate,
            span: visibleSpan ?? MKCoordinateSpan(latitudeDelta: Self.minimumSpan, longitudeDelta: Self.minimumSpan)
        ))
        onSelectLocation(location)
    }

    private var currentSpotCoordinate: CLLocationCoordinate2D? {
        forecast?.location?.coordinate ?? locations.first?.coordinate
    }

    private func centerOnCurrentSpot() {
        guard let coordinate = currentSpotCoordinate else { return }
        mapPosition = .region(MKCoordinateRegion(
            center: coordinate,
            span: visibleSpan ?? MKCoordinateSpan(latitudeDelta: Self.startSpan, longitudeDelta: Self.startSpan)
        ))
    }

    static let startSpan: CLLocationDegrees = 0.5
    static let minimumSpan: CLLocationDegrees = 0.05
    static let allLabelsSpan: CLLocationDegrees = 3

    static func region(fitting coordinates: [CLLocationCoordinate2D]) -> MKCoordinateRegion? {
        let latitudes = coordinates.map(\.latitude)
        let longitudes = coordinates.map(\.longitude)
        guard let minLatitude = latitudes.min(), let maxLatitude = latitudes.max(),
              let minLongitude = longitudes.min(), let maxLongitude = longitudes.max() else { return nil }
        let (south, north) = padded(minLatitude, maxLatitude, limit: maximumLatitude)
        let (west, east) = padded(minLongitude, maxLongitude, limit: 180)
        return MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: (south + north) / 2, longitude: (west + east) / 2),
            span: MKCoordinateSpan(latitudeDelta: north - south, longitudeDelta: east - west)
        )
    }

    static let maximumLatitude: CLLocationDegrees = 85

    private static func padded(_ low: Double, _ high: Double, limit: Double) -> (Double, Double) {
        let padding = max(minimumSpan, (high - low) * 1.4) / 2
        let center = (low + high) / 2
        var lower = center - padding
        var upper = center + padding
        if lower < -limit {
            upper = min(limit, upper + (-limit - lower))
            lower = -limit
        }
        if upper > limit {
            lower = max(-limit, lower - (upper - limit))
            upper = limit
        }
        return (lower, upper)
    }
}

#if DEBUG
#Preview("Dashboard location workspace") {
    DashboardLocationWorkspace(
        savedLocations: [
            SavedMapLocation(
                name: "Bariloche",
                coordinate: CLLocationCoordinate2D(latitude: -41.1281, longitude: -71.3480),
                spotID: SavedMapLocationStore.primarySpotID,
                placeDescription: "Argentina"
            )
        ],
        favoriteLocations: [
            SavedMapLocation(
                name: "Puerto Montt",
                coordinate: CLLocationCoordinate2D(latitude: -41.4693, longitude: -72.9424),
                spotID: "175",
                placeDescription: "Chile"
            )
        ],
        mapPosition: .constant(.region(MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: -41.3, longitude: -72.1),
            span: MKCoordinateSpan(latitudeDelta: 3, longitudeDelta: 3)
        ))),
        selectedLocationID: .constant(nil),
        selectedHour: nil,
        forecast: nil,
        onManageLocations: {},
        onSelectLocation: { _ in }
    )
    .padding()
}
#endif
#endif
