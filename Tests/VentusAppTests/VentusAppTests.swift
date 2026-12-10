import XCTest
@testable import Ventus
import VentusProviders

final class VentusAppTests: XCTestCase {
    func testTheStoreAppRegistersOpenMeteoOnly() {
        VentusProviders.register()
        XCTAssertEqual(ForecastProviderRegistry.options.map(\.id), ["open-meteo"])
        XCTAssertEqual(ForecastProviderRegistry.current.providerShortName, "OM")
    }

    func testCityTableMatchesTheWebsite() throws {
        let url = URL(fileURLWithPath: #filePath).deletingLastPathComponent().appendingPathComponent("../../Website/public/cities.js")
        let script = try String(contentsOf: url, encoding: .utf8)
        let websiteIDs = script.matches(of: /id: "([a-z-]+)"/).map { String($0.1) }
        XCTAssertEqual(websiteIDs, VentusCities.all.map(\.spotID))
    }
}
