import Foundation

public enum OpenMeteoSpotLoader {
    public static func location(forSpotID spotID: String, savedLocations: [SavedMapLocation] = [], name: String? = nil) -> ForecastLocation? {
        if let coordinate = coordinateLocation(from: spotID, name: name) { return coordinate }
        let saved = savedLocations.first { $0.spotID == spotID }
            ?? (spotID == SavedMapLocationStore.primarySpotID ? SavedMapLocationStore.primaryLocation : nil)
        if let saved {
            return ForecastLocation(latitude: saved.latitude, longitude: saved.longitude, name: saved.name, region: saved.placeDescription, spotID: saved.spotID)
        }
        return VentusCities.city(spotID: spotID).map {
            ForecastLocation(latitude: $0.latitude, longitude: $0.longitude, name: $0.name, region: $0.region, spotID: $0.spotID)
        }
    }

    public static func knownSpotID(_ spotID: String, savedLocations: [SavedMapLocation] = [], name: String? = nil) -> String {
        location(forSpotID: spotID, savedLocations: savedLocations, name: name) == nil ? SavedMapLocationStore.primarySpotID : spotID
    }

    public static func location(for coordinate: SelectedForecastCoordinate) -> ForecastLocation {
        ForecastLocation(latitude: coordinate.latitude, longitude: coordinate.longitude, name: coordinate.locationName ?? "")
    }

    static func coordinateLocation(from identifier: String, name: String? = nil) -> ForecastLocation? {
        let parts = identifier.split(separator: ",").map { Double($0.trimmingCharacters(in: .whitespaces)) }
        guard parts.count == 2, let latitude = parts[0], let longitude = parts[1],
              (-90...90).contains(latitude), (-180...180).contains(longitude) else { return nil }
        return ForecastLocation(latitude: latitude, longitude: longitude, name: name ?? "", spotID: identifier)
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

    public static func forecastWithModels(
        at location: ForecastLocation,
        modelIDs: [String],
        provider: any ForecastProviding = OpenMeteoForecastService()
    ) async -> SpotForecast? {
        guard let forecasts = try? await provider.modelForecasts(at: location, modelIDs: modelIDs)
            .filter({ !$0.availableForecastHours.isEmpty }),
              let first = forecasts.first else { return nil }
        guard forecasts.count > 1, let blend = try? SpotForecast.blended(forecasts) else { return first }
        blend.forecasts.append(contentsOf: forecasts.flatMap(\.forecasts))
        return blend
    }

    static func alertForecasts(
        for alerts: [ForecastAlert],
        at location: ForecastLocation,
        provider: any ForecastProviding = OpenMeteoForecastService()
    ) async -> [(alertIDs: Set<UUID>, forecast: SpotForecast)] {
        let catalogOrder = OpenMeteoModel.catalog.map(\.id)
        func wanted(_ alert: ForecastAlert) -> [String] {
            let known = Set(alert.modelIDs.filter { OpenMeteoModel.model(id: $0) != nil })
            return known.isEmpty ? OpenMeteoModel.defaultModels : catalogOrder.filter(known.contains)
        }
        let groups = Dictionary(grouping: alerts, by: wanted)
        let requested = catalogOrder.filter(Set(groups.keys.flatMap { $0 }).contains)
        guard !requested.isEmpty,
              let forecasts = try? await provider.modelForecasts(at: location, modelIDs: requested) else { return [] }
        var byModel = [String: SpotForecast]()
        for forecast in forecasts where !forecast.availableForecastHours.isEmpty {
            if let model = forecast.model { byModel[model] = forecast }
        }
        return groups.keys.sorted { $0.joined(separator: ",") < $1.joined(separator: ",") }.compactMap { models in
            let parts = models.compactMap { byModel[$0] }
            guard let first = parts.first else { return nil }
            let forecast = parts.count == 1 ? first : (try? SpotForecast.blended(parts)) ?? first
            return (Set(groups[models, default: []].map(\.id)), forecast)
        }
    }

    public static func modelNames(for modelIDs: [String]) -> [(id: String, name: String)] {
        OpenMeteoForecastTranslator.identifiers(for: modelIDs)
            .compactMap(OpenMeteoModel.model(identifier:))
            .map { ($0.id, $0.name) }
    }
}
