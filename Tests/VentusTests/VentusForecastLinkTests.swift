import Foundation
import XCTest
@testable import Ventus

final class VentusForecastLinkTests: XCTestCase {
    private func spot(_ string: String) -> String? {
        VentusForecastLink(url: URL(string: string))?.spotId
    }

    func testCityLinks() {
        XCTAssertEqual(spot("https://ventus.ar/forecast/tarifa"), "tarifa")
        XCTAssertEqual(spot("https://www.ventus.ar/forecast/Tarifa/"), "tarifa")
        XCTAssertEqual(spot("https://ventus-52c5b.web.app/forecast/sao-paulo/?ref=share"), "sao-paulo")
        XCTAssertEqual(spot("https://ventus.ar/forecast/?city=paris"), "paris")
    }

    func testCoordinateLinksAndDefault() {
        XCTAssertEqual(spot("https://ventus.ar/forecast/?lat=-38.00551&lon=-57.54259"), "-38.0055, -57.5426")
        XCTAssertEqual(spot("https://ventus.ar/forecast"), "bariloche")
        XCTAssertEqual(spot("https://ventus.ar/forecast/"), "bariloche")
    }

    func testRejectsOtherLinks() {
        XCTAssertNil(spot("https://example.com/forecast/tarifa"))
        XCTAssertNil(spot("http://ventus.ar/forecast/tarifa"))
        XCTAssertNil(spot("https://ventus.ar/account/login/"))
        XCTAssertNil(spot("https://ventus.ar/forecast/64141"))
        XCTAssertNil(spot("https://ventus.ar/forecast/bariloche-dina-huapi"))
        XCTAssertNil(spot("https://ventus.ar/forecast/?lat=95&lon=10"))
        XCTAssertNil(VentusForecastLink(url: nil))
    }

    func testHandoffIsTakenOnce() {
        let defaults = UserDefaults(suiteName: "VentusForecastLinkTests")!
        defaults.removePersistentDomain(forName: "VentusForecastLinkTests")
        XCTAssertNil(VentusForecastLink.takeFromAppClip(in: defaults))
        VentusForecastLink(spotId: "tarifa").saveForFullApp(in: defaults)
        XCTAssertEqual(VentusForecastLink.takeFromAppClip(in: defaults)?.spotId, "tarifa")
        XCTAssertNil(VentusForecastLink.takeFromAppClip(in: defaults))
    }

    func testBuildsShareLink() {
        XCTAssertEqual(VentusForecastLink(spotId: "tarifa").url().absoluteString, "https://ventus.ar/forecast/tarifa/")
        XCTAssertEqual(VentusForecastLink(spotId: "-38.0055, -57.5426").url().absoluteString, "https://ventus.ar/forecast/?lat=-38.0055&lon=-57.5426")
    }
}
