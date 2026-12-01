#if !os(watchOS)
import CoreLocation
@preconcurrency import MapKit
import SwiftUI

@MainActor
struct ForecastLocationAnnotations: MapContent {
    let savedLocations: [SavedMapLocation]
    let favoriteLocations: [SavedMapLocation]
    let forecast: SpotForecast?
    let selectedHour: String?
    var temperatureUnit: TemperatureUnit = DeviceForecastPreferences.temperatureUnit
    var highlightedLocationID: SavedMapLocation.ID?
    var loadingLocationID: SavedMapLocation.ID?
    var showsAllLabels = true

    @MapContentBuilder
    var body: some MapContent {
        annotations(for: savedLocations, isFavorite: false)
        annotations(for: favoriteLocations, isFavorite: true)
    }

    @MapContentBuilder
    private func annotations(
        for locations: [SavedMapLocation],
        isFavorite: Bool
    ) -> some MapContent {
        ForEach(locations) { location in
#if !os(tvOS)
            let matching = matchingForecast(for: location)
            Annotation(location.displayName, coordinate: location.coordinate, anchor: .bottom) {
                SavedMapLocationAnnotation(
                    location: location,
                    forecast: matching,
                    hour: selectedHour,
                    isFavorite: isFavorite,
                    temperatureUnit: temperatureUnit,
                    isHighlighted: location.id == highlightedLocationID || (highlightedLocationID == nil && matching != nil),
                    showsLabel: showsAllLabels,
                    isLoading: location.id == loadingLocationID
                )
            }
            .annotationTitles(.hidden)
            .tag(location.id)
#else
            Marker(location.name, coordinate: location.coordinate)
                .tag(location.id)
#endif
        }
    }

    private func matchingForecast(for location: SavedMapLocation) -> SpotForecast? {
        guard let forecast else { return nil }
        if let spotID = location.spotID,
           spotID != "0",
           spotID == forecast.identifier {
            return forecast
        }
        guard let forecastCoordinate = forecast.location?.coordinate else { return nil }
        let latitudeMatches = abs(location.coordinate.latitude - forecastCoordinate.latitude) < 0.0001
        let longitudeMatches = abs(location.coordinate.longitude - forecastCoordinate.longitude) < 0.0001
        return latitudeMatches && longitudeMatches ? forecast : nil
    }
}

#if DEBUG
#Preview("Forecast location annotations") {
    Map {
        ForecastLocationAnnotations(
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
            forecast: nil,
            selectedHour: nil
        )
    }
}
#endif
#endif
