import SwiftData
import XCTest
@testable import Ventus

final class StoredRecentForecastTests: XCTestCase {
    private let fetchedAt = Date(timeIntervalSince1970: 1_796_018_400)

    private func makeStore() throws -> ForecastCacheStore {
        let container = try ModelContainer(
            for: ForecastCacheRecord.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
        return ForecastCacheStore(container: container)
    }

    private func makeRecent(fetchedAt: Date, name: String? = "Bariloche") throws -> StoredRecentForecast {
        let forecast = try XCTUnwrap(ForecastWindguruMockup().dashboardPreviewForecast)
        let models = ForecastWindguruMockup().dashboardPreviewForecasts
        return StoredRecentForecast(
            forecast: forecast,
            modelForecasts: models,
            availableModelIDs: ["3", "5", "15"],
            selectedModelIDs: ["3", "5"],
            coordinateLocationName: name,
            fetchedAt: fetchedAt
        )
    }

    func testSaveAndLoadByKey() throws {
        let store = try makeStore()
        let recent = try makeRecent(fetchedAt: fetchedAt)
        store.saveRecent(recent, for: "spot:64141")

        let loaded = try XCTUnwrap(store.loadRecent(for: "spot:64141"))
        XCTAssertEqual(loaded.fetchedAt, fetchedAt)
        XCTAssertEqual(loaded.coordinateLocationName, "Bariloche")
        XCTAssertEqual(loaded.availableModelIDs, ["3", "5", "15"])
        XCTAssertEqual(loaded.selectedModelIDs, ["3", "5"])
        XCTAssertEqual(loaded.forecast.identifier, recent.forecast.identifier)
        XCTAssertEqual(loaded.modelForecasts.count, recent.modelForecasts.count)
        XCTAssertNil(store.loadRecent(for: "spot:117363"))
    }

    func testSavingAgainReplacesTheEntry() throws {
        let store = try makeStore()
        store.saveRecent(try makeRecent(fetchedAt: fetchedAt, name: "old"), for: "spot:64141")
        store.saveRecent(try makeRecent(fetchedAt: fetchedAt.addingTimeInterval(600), name: "new"), for: "spot:64141")

        let loaded = try XCTUnwrap(store.loadRecent(for: "spot:64141"))
        XCTAssertEqual(loaded.coordinateLocationName, "new")
        XCTAssertEqual(loaded.fetchedAt, fetchedAt.addingTimeInterval(600))
    }

    func testPruneKeepsNewestWithinLimitAndAge() throws {
        let store = try makeStore()
        for index in 0..<5 {
            store.saveRecent(try makeRecent(fetchedAt: fetchedAt.addingTimeInterval(Double(index) * 60)), for: "spot:\(index)")
        }
        store.saveRecent(try makeRecent(fetchedAt: fetchedAt.addingTimeInterval(-25 * 60 * 60)), for: "spot:old")

        store.pruneRecent(keeping: 3, maxAge: ForecastFreshness.storedMaxAge, now: fetchedAt.addingTimeInterval(10 * 60))

        XCTAssertNotNil(store.loadRecent(for: "spot:4"))
        XCTAssertNotNil(store.loadRecent(for: "spot:3"))
        XCTAssertNotNil(store.loadRecent(for: "spot:2"))
        XCTAssertNil(store.loadRecent(for: "spot:1"))
        XCTAssertNil(store.loadRecent(for: "spot:0"))
        XCTAssertNil(store.loadRecent(for: "spot:old"))
    }

    func testClearRecentKeepsTheLaunchForecast() throws {
        let store = try makeStore()
        let recent = try makeRecent(fetchedAt: fetchedAt)
        store.save(recent.forecast, coordinateLocationName: "Bariloche")
        store.saveRecent(recent, for: "spot:64141")

        store.clearRecent()

        XCTAssertNil(store.loadRecent(for: "spot:64141"))
        XCTAssertNotNil(store.load())
    }
}
