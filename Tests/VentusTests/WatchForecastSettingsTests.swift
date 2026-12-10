import XCTest
@testable import Ventus

final class WatchForecastSettingsTests: XCTestCase {
    private var defaults: UserDefaults!
    private var previous: UserDefaults!
    private var suiteName = ""

    override func setUp() {
        suiteName = "WatchForecastSettingsTests.\(UUID().uuidString)"
        defaults = UserDefaults(suiteName: suiteName)
        previous = WatchForecastSettings.store
        WatchForecastSettings.store = defaults
    }

    override func tearDown() {
        WatchForecastSettings.store = previous
        defaults.removePersistentDomain(forName: suiteName)
    }

    func testRemembersTheLatestSelectionPerSpot() {
        XCTAssertTrue(WatchForecastSettings.remember(["3", "45"], forSpot: "bariloche"))
        XCTAssertFalse(WatchForecastSettings.remember(["3", "45"], forSpot: "bariloche"))
        XCTAssertTrue(WatchForecastSettings.remember(["3"], forSpot: "bariloche"))
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "bariloche"), ["3"])
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "43"), [])
    }

    func testKeepsOnlyTheMostRecentSpots() {
        for spot in 0..<(WatchForecastSettings.selectionLimit + 5) {
            WatchForecastSettings.remember(["3", "45"], forSpot: String(spot))
        }
        XCTAssertEqual(WatchForecastSettings.contextValue().count, WatchForecastSettings.selectionLimit)
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "0"), [])
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "34"), ["3", "45"])
    }

    func testAppliesTheContextSentByThePhone() {
        WatchForecastSettings.remember(["3", "45"], forSpot: "bariloche")
        let context = WatchForecastSettings.contextValue()
        defaults.removePersistentDomain(forName: suiteName)
        WatchForecastSettings.apply(contextValue: context)
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "bariloche"), ["3", "45"])
        WatchForecastSettings.apply(contextValue: "invalid")
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "bariloche"), ["3", "45"])
    }
}
