import Foundation

public enum OpenMeteoSpotLoader {
    public static func location(forSpotID spotID: String, savedLocations: [SavedMapLocation] = []) -> ForecastLocation? {
        if let coordinate = coordinateLocation(from: spotID) { return coordinate }
        let saved = savedLocations.first { $0.spotID == spotID }
            ?? (spotID == SavedMapLocationStore.primarySpotID ? SavedMapLocationStore.primaryLocation : nil)
        if let saved {
            return ForecastLocation(latitude: saved.latitude, longitude: saved.longitude, name: saved.name, region: saved.placeDescription, spotID: saved.spotID)
        }
        return VentusCities.city(spotID: spotID).map {
            ForecastLocation(latitude: $0.latitude, longitude: $0.longitude, name: $0.name, region: $0.region, spotID: $0.spotID)
        }
    }

    public static func location(for coordinate: SelectedForecastCoordinate) -> ForecastLocation {
        ForecastLocation(latitude: coordinate.latitude, longitude: coordinate.longitude, name: coordinate.locationName ?? "")
    }

    static func coordinateLocation(from identifier: String) -> ForecastLocation? {
        let parts = identifier.split(separator: ",").map { Double($0.trimmingCharacters(in: .whitespaces)) }
        guard parts.count == 2, let latitude = parts[0], let longitude = parts[1],
              (-90...90).contains(latitude), (-180...180).contains(longitude) else { return nil }
        return ForecastLocation(latitude: latitude, longitude: longitude, name: "")
    }

    public static func forecast(
        at location: ForecastLocation,
        modelIDs: [String],
        provider: any ForecastProviding = OpenMeteoForecastService()
    ) async -> SpotForecast? {
        guard let forecasts = try? await provider.modelForecasts(at: location, modelIDs: modelIDs)
            .filter({ !$0.availableForecastHours.isEmpty }),
              let first = forecasts.first else { return nil }
        guard forecasts.count > 1 else { return first }
        return (try? SpotForecast.blended(forecasts)) ?? first
    }

    public static func modelNames(for modelIDs: [String]) -> [(id: String, name: String)] {
        OpenMeteoForecastTranslator.identifiers(for: modelIDs)
            .compactMap(OpenMeteoModel.model(identifier:))
            .map { ($0.id, $0.name) }
    }
}
