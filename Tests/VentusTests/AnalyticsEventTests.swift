import XCTest
@testable import Ventus

final class AnalyticsEventTests: XCTestCase {
    func testCoordinatesNeverReachAnalytics() {
        let point = "-41.1335, -71.3103"
        let events: [AnalyticsEvent] = [
            .spotSelected(id: point),
            .forecastLoadSucceeded(spotID: point, modelCount: 4),
            .forecastLoadFailed(spotID: point, reason: "timeout"),
            .favoriteAdded(spotID: point),
            .favoriteRemoved(spotID: point),
        ]
        for event in events {
            XCTAssertEqual(event.parameters?["spot_id"] as? String, "coordinate")
        }
    }

    func testCityAndSavedIDsAreKept() {
        XCTAssertEqual(AnalyticsEvent.spotSelected(id: "bariloche").parameters?["spot_id"] as? String, "bariloche")
        XCTAssertEqual(AnalyticsEvent.loggedSpotID("bariloche-dina-huapi"), "bariloche-dina-huapi")
    }
}
