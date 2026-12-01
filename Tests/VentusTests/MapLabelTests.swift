import CoreLocation
import XCTest
@testable import Ventus

final class MapLabelTests: XCTestCase {
    private func location(_ name: String, spotID: String? = nil) -> SavedMapLocation {
        SavedMapLocation(name: name, coordinate: CLLocationCoordinate2D(latitude: -41.13, longitude: -71.35), spotID: spotID)
    }

    func testSpotUsesItsID() {
        let spot = location("Estación Costera Municipal Villa Gesell, Buenos Aires, MeteoStar", spotID: "533502")
        XCTAssertEqual(spot.mapLabel, "#533502")
        XCTAssertEqual(spot.displayName, "Estación Costera Municipal Villa Gesell, Buenos Aires, MeteoStar #533502")
    }

    func testAddressUsesTextBeforeFirstCommaTruncated() {
        let address = location("Arturo Jauretche 5698, R8402 San Carlos de Bariloche, Río Negro, Argentina")
        XCTAssertEqual(address.mapLabel, "Arturo Jauretche…")
        XCTAssertLessThanOrEqual(address.mapLabel.count, 18)
    }

    func testShortNamesAreKept() {
        XCTAssertEqual(location("Bariloche").mapLabel, "Bariloche")
        XCTAssertEqual(location("Bariloche", spotID: "0").mapLabel, "Bariloche")
    }

    func testTemperatureConversion() {
        XCTAssertEqual(TemperatureUnit.celsius.value(fromCelsius: 22), 22, accuracy: 0.001)
        XCTAssertEqual(TemperatureUnit.fahrenheit.value(fromCelsius: 22), 71.6, accuracy: 0.001)
        XCTAssertEqual(TemperatureUnit.fahrenheit.value(fromCelsius: -40), -40, accuracy: 0.001)
    }
}
