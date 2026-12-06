import Foundation
import XCTest
@testable import Ventus

final class VentusForecastLinkTests: XCTestCase {
    private func spot(_ string: String) -> String? {
        VentusForecastLink(url: URL(string: string))?.spotId
    }

    func testSpotIdAndSlug() {
        XCTAssertEqual(spot("https://ventus.ar/forecast/208"), "208")
        XCTAssertEqual(spot("https://www.ventus.ar/forecast/208-tarifa"), "208")
        XCTAssertEqual(spot("https://ventus-52c5b.web.app/forecast/64141/"), "64141")
        XCTAssertEqual(spot("https://VENTUS.AR/forecast/208?ref=share"), "208")
    }

    func testLegacyAndDefault() {
        XCTAssertEqual(spot("https://ventus-52c5b.web.app/forecast/bariloche-dina-huapi"), "64141")
        XCTAssertEqual(spot("https://ventus.ar/forecast"), "64141")
        XCTAssertEqual(spot("https://ventus.ar/forecast/"), "64141")
    }

    func testRejectsOtherLinks() {
        XCTAssertNil(spot("https://example.com/forecast/208"))
        XCTAssertNil(spot("http://ventus.ar/forecast/208"))
        XCTAssertNil(spot("https://ventus.ar/account/login/"))
        XCTAssertNil(spot("https://ventus.ar/forecast/tarifa"))
        XCTAssertNil(spot("https://ventus.ar/forecast/208tarifa"))
        XCTAssertNil(spot("https://ventus.ar/forecast/12345678901"))
        XCTAssertNil(VentusForecastLink(url: nil))
    }

    func testHandoffIsTakenOnce() {
        let defaults = UserDefaults(suiteName: "VentusForecastLinkTests")!
        defaults.removePersistentDomain(forName: "VentusForecastLinkTests")
        XCTAssertNil(VentusForecastLink.takeFromAppClip(in: defaults))
        VentusForecastLink(spotId: "208").saveForFullApp(in: defaults)
        XCTAssertEqual(VentusForecastLink.takeFromAppClip(in: defaults)?.spotId, "208")
        XCTAssertNil(VentusForecastLink.takeFromAppClip(in: defaults))
    }

    func testBuildsShareLink() {
        XCTAssertEqual(VentusForecastLink(spotId: "208").url().absoluteString, "https://ventus.ar/forecast/208")
    }
}
