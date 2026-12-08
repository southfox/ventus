import CoreLocation
import XCTest
@testable import Ventus

final class OpenMeteoSpotLoaderTests: XCTestCase {
    func testResolvesSavedLocationsTheDefaultSpotAndCoordinates() throws {
        let saved = SavedMapLocation(name: "Dina Huapi", coordinate: CLLocationCoordinate2D(latitude: -41.07, longitude: -71.16), spotID: "777", placeDescription: "Río Negro")
        let fromSaved = try XCTUnwrap(OpenMeteoSpotLoader.location(forSpotID: "777", savedLocations: [saved]))
        XCTAssertEqual(fromSaved.name, "Dina Huapi")
        XCTAssertEqual(fromSaved.region, "Río Negro")
        XCTAssertEqual(fromSaved.latitude, -41.07)
        XCTAssertEqual(fromSaved.spotID, "777")

        let primary = try XCTUnwrap(OpenMeteoSpotLoader.location(forSpotID: SavedMapLocationStore.primarySpotID))
        XCTAssertEqual(primary.name, "Bariloche")
        XCTAssertEqual(primary.longitude, -71.3480)

        let coordinate = try XCTUnwrap(OpenMeteoSpotLoader.location(forSpotID: "-38.0055, -57.5426"))
        XCTAssertEqual(coordinate.id, "-38.0055,-57.5426")
        XCTAssertNil(coordinate.spotID)

        let tokyo = try XCTUnwrap(OpenMeteoSpotLoader.location(forSpotID: "298527"))
        XCTAssertEqual(tokyo.name, "Tokyo")
        XCTAssertEqual(tokyo.spotID, "298527")
        XCTAssertEqual(tokyo.latitude, 35.6895)
        XCTAssertNil(OpenMeteoSpotLoader.location(forSpotID: "12345"))
        XCTAssertNil(OpenMeteoSpotLoader.location(forSpotID: "0"))
        XCTAssertNil(OpenMeteoSpotLoader.location(forSpotID: "95,10"))
        XCTAssertNil(OpenMeteoSpotLoader.location(forSpotID: "a,b"))

        let selected = OpenMeteoSpotLoader.location(for: SelectedForecastCoordinate(latitude: 1, longitude: 2, locationName: "Pin"))
        XCTAssertEqual(selected.name, "Pin")
        XCTAssertEqual(OpenMeteoSpotLoader.location(for: SelectedForecastCoordinate(latitude: 1, longitude: 2)).name, "")
    }

    func testForecastBlendsModelsAndHandlesFailures() async {
        let place = ForecastLocation(latitude: 1, longitude: 2, name: "X")
        let two = #"{"latitude":1,"longitude":2,"utc_offset_seconds":0,"hourly":{"time":[1765180800,1765184400],"wind_speed_10m_gfs_seamless":[4,6],"wind_speed_10m_icon_seamless":[8,10]}}"#
        let blended = await OpenMeteoSpotLoader.forecast(at: place, modelIDs: ["9001", "9004"], provider: service(two))
        XCTAssertEqual(blended?.forecast?.windSpeed(hh: "1"), 8)

        let one = #"{"latitude":1,"longitude":2,"utc_offset_seconds":0,"hourly":{"time":[1765180800],"wind_speed_10m":[5]}}"#
        let single = await OpenMeteoSpotLoader.forecast(at: place, modelIDs: ["9004"], provider: service(one))
        XCTAssertEqual(single?.model, "9004")

        let failed = await OpenMeteoSpotLoader.forecast(at: place, modelIDs: ["9001"], provider: service(nil))
        XCTAssertNil(failed)
    }

    func testCityTableMatchesTheWebsite() throws {
        let script = try String(contentsOf: URL(fileURLWithPath: #filePath).deletingLastPathComponent().appendingPathComponent("../../Website/public/cities.js"), encoding: .utf8)
        let websiteIDs = script.matches(of: /id: (\d+)/).map { String($0.1) }
        XCTAssertEqual(websiteIDs, VentusCities.all.map(\.spotID))
        for city in VentusCities.all {
            XCTAssertTrue(script.contains("id: \(city.spotID), name: \"\(city.name)\""), city.name)
            XCTAssertTrue((-90...90).contains(city.latitude) && (-180...180).contains(city.longitude), city.name)
        }
    }

    func testModelNames() {
        XCTAssertEqual(OpenMeteoSpotLoader.modelNames(for: ["9002", "999"]).map(\.name), ["ECMWF IFS"])
        XCTAssertEqual(OpenMeteoSpotLoader.modelNames(for: []).map(\.id), OpenMeteoModel.defaultModels)
    }

    private func service(_ body: String?) -> OpenMeteoForecastService {
        OpenMeteoForecastService { url in
            guard let body, url.host == "api.open-meteo.com" else { throw OpenMeteoError.http(500) }
            return Data(body.utf8)
        }
    }
}
