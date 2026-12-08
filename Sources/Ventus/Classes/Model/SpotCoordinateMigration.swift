import CoreLocation
import Foundation

enum SpotCoordinateMigration {
    static let doneKey = "ventus.openMeteoSpotMigration.v1"

    static func locationsToAdd(from forecasts: [SpotForecast], existing: [SavedMapLocation]) -> [SavedMapLocation] {
        var known = Set(existing.compactMap(\.spotID))
        var added = [SavedMapLocation]()
        for forecast in forecasts {
            guard let spotID = forecast.identifier, !spotID.isEmpty, spotID != "0",
                  !known.contains(spotID),
                  (-90...90).contains(forecast.latitude), (-180...180).contains(forecast.longitude),
                  forecast.latitude != 0 || forecast.longitude != 0 else { continue }
            known.insert(spotID)
            let name = forecast.spotname?.trimmingCharacters(in: .whitespacesAndNewlines)
            added.append(SavedMapLocation(
                name: name?.isEmpty == false ? name! : "Spot \(spotID)",
                coordinate: CLLocationCoordinate2D(latitude: forecast.latitude, longitude: forecast.longitude),
                spotID: spotID,
                placeDescription: forecast.country?.isEmpty == false ? forecast.country : nil
            ))
        }
        return added
    }

    @discardableResult
    static func run(locations: SavedMapLocationStoring, cache: ForecastCacheStoring, defaults: UserDefaults = .standard) -> [SavedMapLocation] {
        guard !defaults.bool(forKey: doneKey) else { return [] }
        let forecasts = [cache.load()?.forecast].compactMap { $0 } + cache.recentForecasts()
        let existing = locations.load()
        let added = locationsToAdd(from: forecasts, existing: existing)
        if !added.isEmpty {
            locations.save(existing + added)
        }
        defaults.set(true, forKey: doneKey)
        return added
    }
}
