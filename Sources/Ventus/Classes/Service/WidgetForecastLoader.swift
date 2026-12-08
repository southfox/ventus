import Foundation

public enum WidgetForecastLoader {
    public static func forecast(
        modelIDs: [String],
        precipitationMode: PrecipitationMixMode = ForecastPrecipitationPreferences.mixMode,
        load: @escaping @Sendable (String?) async -> SpotForecast?
    ) async -> SpotForecast? {
        var unique = [String]()
        for id in modelIDs where !unique.contains(id) { unique.append(id) }
        guard unique.count > 1 else {
            if let forecast = usable(await load(unique.first)) { return forecast }
            return unique.isEmpty ? nil : usable(await load(nil))
        }
        let loaded = await withTaskGroup(of: (Int, SpotForecast?).self) { group in
            for (index, id) in unique.enumerated() {
                group.addTask { (index, await load(id)) }
            }
            var results = [(Int, SpotForecast)]()
            for await (index, forecast) in group {
                if let forecast = usable(forecast) { results.append((index, forecast)) }
            }
            return results.sorted { $0.0 < $1.0 }.map(\.1)
        }
        switch loaded.count {
        case 0: return usable(await load(nil))
        case 1: return loaded[0]
        default: return (try? SpotForecast.blended(loaded, precipitationMode: precipitationMode)) ?? loaded[0]
        }
    }

    private static func usable(_ forecast: SpotForecast?) -> SpotForecast? {
        guard let forecast, !forecast.availableForecastHours.isEmpty else { return nil }
        return forecast
    }
}

public extension AppEnvironment {
    func selectedModelIDs(forSpot spotID: String) -> [String] {
#if os(watchOS)
        let synced = WatchForecastSettings.selectedModelIDs(forSpot: spotID)
        if !synced.isEmpty { return synced }
#endif
        return forecastCacheStore.loadRecent(for: RecentForecastCache<Int>.spotKey(spotID))?.selectedModelIDs ?? []
    }

    func selectedModelIDs(forSpot spotID: String, coordinate: SelectedForecastCoordinate?) -> [String] {
        guard let coordinate else { return selectedModelIDs(forSpot: spotID) }
        let key = RecentForecastCache<Int>.coordinateKey(latitude: coordinate.latitude, longitude: coordinate.longitude)
        return forecastCacheStore.loadRecent(for: key)?.selectedModelIDs ?? []
    }
}
