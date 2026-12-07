import XCTest
@testable import Ventus

final class WatchForecastSettingsTests: XCTestCase {
    private var defaults: UserDefaults!
    private var previous: UserDefaults!

    override func setUp() {
        defaults = UserDefaults(suiteName: "WatchForecastSettingsTests")
        defaults.removePersistentDomain(forName: "WatchForecastSettingsTests")
        previous = WatchForecastSettings.store
        WatchForecastSettings.store = defaults
    }

    override func tearDown() {
        WatchForecastSettings.store = previous
        defaults.removePersistentDomain(forName: "WatchForecastSettingsTests")
    }

    func testRemembersTheLatestSelectionPerSpot() {
        XCTAssertTrue(WatchForecastSettings.remember(["3", "45"], forSpot: "64141"))
        XCTAssertFalse(WatchForecastSettings.remember(["3", "45"], forSpot: "64141"))
        XCTAssertTrue(WatchForecastSettings.remember(["3"], forSpot: "64141"))
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "64141"), ["3"])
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
        WatchForecastSettings.remember(["3", "45"], forSpot: "64141")
        let context = WatchForecastSettings.contextValue()
        defaults.removePersistentDomain(forName: "WatchForecastSettingsTests")
        WatchForecastSettings.apply(contextValue: context)
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "64141"), ["3", "45"])
        WatchForecastSettings.apply(contextValue: "invalid")
        XCTAssertEqual(WatchForecastSettings.selectedModelIDs(forSpot: "64141"), ["3", "45"])
    }
}
