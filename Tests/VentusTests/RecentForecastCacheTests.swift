import XCTest
@testable import Ventus

final class RecentForecastCacheTests: XCTestCase {
    private let fetchedAt = Date(timeIntervalSince1970: 1_796_018_400)

    func testFreshWithinThirtyMinutes() throws {
        var cache = RecentForecastCache<String>()
        cache.store("Bariloche", for: "spot:bariloche", fetchedAt: fetchedAt)

        let entry = try XCTUnwrap(cache.fresh(for: "spot:bariloche", now: fetchedAt.addingTimeInterval(29 * 60)))
        XCTAssertEqual(entry.value, "Bariloche")
        XCTAssertEqual(entry.fetchedAt, fetchedAt)
    }

    func testStaleAfterThirtyMinutes() {
        var cache = RecentForecastCache<String>()
        cache.store("Bariloche", for: "spot:bariloche", fetchedAt: fetchedAt)

        XCTAssertNil(cache.fresh(for: "spot:bariloche", now: fetchedAt.addingTimeInterval(30 * 60)))
        XCTAssertNil(cache.fresh(for: "spot:bariloche", now: fetchedAt.addingTimeInterval(2 * 60 * 60)))
    }

    func testFutureFetchDateIsNotFresh() {
        var cache = RecentForecastCache<String>()
        cache.store("Bariloche", for: "spot:bariloche", fetchedAt: fetchedAt)

        XCTAssertNil(cache.fresh(for: "spot:bariloche", now: fetchedAt.addingTimeInterval(-60)))
    }

    func testKeysAreSeparatePerSpotAndCoordinate() {
        var cache = RecentForecastCache<String>()
        cache.store("Bariloche", for: RecentForecastCache<String>.spotKey("bariloche"), fetchedAt: fetchedAt)
        cache.store("Point", for: RecentForecastCache<String>.coordinateKey(latitude: -41.13191, longitude: -71.37728), fetchedAt: fetchedAt)

        let now = fetchedAt.addingTimeInterval(60)
        XCTAssertNil(cache.fresh(for: RecentForecastCache<String>.spotKey("117363"), now: now))
        XCTAssertEqual(cache.fresh(for: RecentForecastCache<String>.coordinateKey(latitude: -41.131912, longitude: -71.377284), now: now)?.value, "Point")
    }

    func testRefetchReplacesEntryAndRemoveAllClears() {
        var cache = RecentForecastCache<String>()
        cache.store("old", for: "spot:bariloche", fetchedAt: fetchedAt)
        cache.store("new", for: "spot:bariloche", fetchedAt: fetchedAt.addingTimeInterval(40 * 60))

        XCTAssertEqual(cache.fresh(for: "spot:bariloche", now: fetchedAt.addingTimeInterval(45 * 60))?.value, "new")
        cache.removeAll()
        XCTAssertNil(cache.fresh(for: "spot:bariloche", now: fetchedAt.addingTimeInterval(45 * 60)))
    }
}
