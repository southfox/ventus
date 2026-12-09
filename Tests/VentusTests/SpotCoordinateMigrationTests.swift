import CoreLocation
import XCTest
@testable import Ventus

final class SpotCoordinateMigrationTests: XCTestCase {
    private func spot(_ id: String, _ name: String?, lat: Double, lon: Double, country: String? = "Argentina") throws -> SpotForecast {
        var map: [String: Any] = ["id_spot": id, "spotname": name as Any, "country": country ?? "", "lat": lat, "lon": lon, "forecast": ["3": ["initstamp": 1_765_180_800, "WINDSPD": ["0": 5.0]]]]
        if name == nil { map["spotname"] = "" }
        return try XCTUnwrap(SpotForecast(map: map))
    }

    func testAddsCachedWindguruSpotsOnce() throws {
        let existing = [SavedMapLocation(name: "Bariloche", coordinate: CLLocationCoordinate2D(latitude: -41.1, longitude: -71.3), spotID: "bariloche", placeDescription: "Argentina")]
        let forecasts = [
            try spot("bariloche", "Bariloche", lat: -41.1, lon: -71.3),
            try spot("208", "Dina Huapi", lat: -41.07, lon: -71.16),
            try spot("208", "Dina Huapi again", lat: -41.07, lon: -71.16),
            try spot("0", "Map point", lat: 1, lon: 2),
            try spot("99", "No coordinates", lat: 0, lon: 0),
            try spot("98", nil, lat: 10, lon: 20, country: nil),
        ]
        let added = SpotCoordinateMigration.locationsToAdd(from: forecasts, existing: existing)
        XCTAssertEqual(added.map(\.spotID), ["208", "98"])
        XCTAssertEqual(added.first?.name, "Dina Huapi")
        XCTAssertEqual(added.first?.placeDescription, "Argentina")
        XCTAssertEqual(added.first?.latitude, -41.07)
        XCTAssertEqual(added.last?.name, "Spot 98")
        XCTAssertNil(added.last?.placeDescription)
        XCTAssertNotNil(OpenMeteoSpotLoader.location(forSpotID: "208", savedLocations: existing + added))
    }

    func testRunSavesAndOnlyRunsOnce() throws {
        let suite = "SpotCoordinateMigrationTests.\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let store = MemoryLocations()
        let cache = MemoryCache(last: try spot("1", "Last", lat: 5, lon: 6), recent: [try spot("2", "Recent", lat: 7, lon: 8)])

        let added = SpotCoordinateMigration.run(locations: store, cache: cache, defaults: defaults)
        XCTAssertEqual(added.map(\.spotID), ["1", "2"])
        XCTAssertEqual(store.load().map(\.spotID), ["1", "2"])

        store.save([])
        XCTAssertEqual(SpotCoordinateMigration.run(locations: store, cache: cache, defaults: defaults).count, 0)
        XCTAssertEqual(store.load().count, 0)
        XCTAssertEqual(cache.clearedCurrent, 1)
        XCTAssertEqual(cache.clearedRecent, 1)
    }

    func testLegacyCachesAreClearedOnceEvenWithoutMigration() throws {
        let suite = "SpotCoordinateMigrationTests.\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let cache = MemoryCache(last: nil, recent: [])
        let snapshots = MemorySnapshots()
        SpotCoordinateMigration.resetLegacyCaches(cache: cache, snapshots: snapshots, defaults: defaults)
        SpotCoordinateMigration.resetLegacyCaches(cache: cache, snapshots: snapshots, defaults: defaults)
        XCTAssertEqual(cache.clearedCurrent, 1)
        XCTAssertEqual(cache.clearedRecent, 1)
        XCTAssertEqual(snapshots.cleared, 1)
    }

    @MainActor
    func testCacheStoreReturnsRecentForecastsNewestFirst() throws {
        let cache = AppEnvironment.preview.forecastCacheStore
        let older = try spot("10", "Older", lat: 1, lon: 1)
        let newer = try spot("11", "Newer", lat: 2, lon: 2)
        for (forecast, age) in [(older, 600.0), (newer, 0.0)] {
            cache.saveRecent(StoredRecentForecast(forecast: forecast, modelForecasts: [forecast], availableModelIDs: [], selectedModelIDs: [], coordinateLocationName: nil, fetchedAt: Date().addingTimeInterval(-age)), for: "spot:\(forecast.identifier ?? "")")
        }
        XCTAssertEqual(cache.recentForecasts().compactMap(\.identifier), ["11", "10"])
    }
}

private final class MemoryLocations: SavedMapLocationStoring, @unchecked Sendable {
    private var locations = [SavedMapLocation]()
    func load() -> [SavedMapLocation] { locations }
    func save(_ locations: [SavedMapLocation]) { self.locations = locations }
    func removeAll() { locations = [] }
    func clearSessionData() -> [SavedMapLocation] { locations }
}

private final class MemoryCache: ForecastCacheStoring, @unchecked Sendable {
    let last: SpotForecast?
    let recent: [SpotForecast]
    init(last: SpotForecast?, recent: [SpotForecast]) { self.last = last; self.recent = recent }
    func save(_ forecast: SpotForecast, coordinateLocationName: String?) {}
    func load() -> CachedForecast? { last.map { CachedForecast(forecast: $0, coordinateLocationName: nil, savedAt: .now) } }
    func saveRecent(_ recent: StoredRecentForecast, for key: String) {}
    func loadRecent(for key: String) -> StoredRecentForecast? { nil }
    func pruneRecent(keeping limit: Int, maxAge: TimeInterval, now: Date) {}
    private(set) var clearedRecent = 0
    private(set) var clearedCurrent = 0
    func clearRecent() { clearedRecent += 1 }
    func clearCurrent() { clearedCurrent += 1 }
    func recentForecasts() -> [SpotForecast] { recent }
}

private final class MemorySnapshots: SharedForecastSnapshotStoring, @unchecked Sendable {
    private(set) var cleared = 0
    func save(_ snapshot: SharedForecastSnapshot) {}
    func load() -> SharedForecastSnapshot? { nil }
    func clear() { cleared += 1 }
}
