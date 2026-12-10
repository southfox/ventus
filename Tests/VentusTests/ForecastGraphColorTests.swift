
import XCTest
import VentusGraph
@testable import Ventus

final class ForecastGraphColorTests: XCTestCase {
    func testProfileWindThresholdsBecomeKnotStopsInOrder() {
        let colors = [
            CustomColor(info: "37", alpha: 1, red: 255, green: 0, blue: 0),
            CustomColor(info: "0", alpha: 1, red: 0, green: 0, blue: 255),
            CustomColor(info: "bad", alpha: 1, red: 0, green: 255, blue: 0)
        ]
        let stops = ForecastGraphView.colorStops(from: colors, thresholdScale: 1 / 1.852)
        XCTAssertEqual(stops.count, 2)
        XCTAssertEqual(stops[0].value, 0)
        XCTAssertEqual(stops[0].blue, 1)
        XCTAssertEqual(stops[1].value, 37 / 1.852, accuracy: 0.001)
        XCTAssertEqual(stops[1].red, 1)
    }
}
