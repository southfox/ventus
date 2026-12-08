import XCTest
@testable import Ventus

final class ListModelsTests: XCTestCase {
    func testObjectRejectsMissingMaps() {
        XCTAssertThrowsError(try Object().mapping(map: nil)) { error in
            XCTAssertEqual((error as? CustomError)?.description, "Cannot map")
        }
    }

    func testObjectTurnsWindguruErrorsIntoCustomErrors() {
        let map: [String: Any] = ["return": "error", "error_id": 3, "error_message": "No access"]
        XCTAssertThrowsError(try Countries(map: map)) { error in
            XCTAssertEqual((error as? CustomError)?.description, "3: No access.")
        }
    }

    func testArrayDescriptionListsItems() {
        XCTAssertEqual([1, 2].description, "Array<Int> 1, 2")
    }

    func testCountriesSortByName() throws {
        let countries = try Countries(map: ["858": "Uruguay", "32": "Argentina", "152": "Chile"])
        XCTAssertEqual(countries.sorted.map(\.name), ["Argentina", "Chile", "Uruguay"])
        XCTAssertEqual(countries.sorted.first?.description, "Country, 32, Argentina")
        XCTAssertEqual(try Countries(map: ["32": "Argentina"]).description, "Countries\nCountry, 32, Argentina")
    }

    func testRegionsSortByName() throws {
        let regions = try XCTUnwrap(Regions(map: ["2": "Patagonia", "1": "Andes"]))
        XCTAssertEqual(regions.sorted?.map(\.name), ["Andes", "Patagonia"])
        XCTAssertEqual(try XCTUnwrap(Regions(map: ["1": "Andes"])).description, "Regions\n\n\nRegion, 1, Andes")
    }

    func testGeoRegionsSortByName() throws {
        let regions = try XCTUnwrap(GeoRegions(map: ["5": "South America", "1": "Africa"]))
        XCTAssertEqual(regions.sorted.map(\.name), ["Africa", "South America"])
        XCTAssertEqual(try XCTUnwrap(GeoRegions(map: ["1": "Africa"])).description, "GeoRegions\n\n\nGeoRegion, 1, Africa")
    }

    func testModelsSortByOfficialName() throws {
        let models = try XCTUnwrap(Models(map: [
            "3": ["id_model": 3, "model_name": "GFS 13 km", "model": "gfs"],
            "43": ["id_model": 43, "model_name": "ECMWF 9 km", "model": "ecmwf"],
        ]))
        XCTAssertEqual(models.sorted.map(\.oficinalName), ["ECMWF 9 km", "GFS 13 km"])
        XCTAssertTrue(models.description.hasPrefix("Models\n"))
    }

    func testEmptyListsSortToEmpty() throws {
        XCTAssertEqual(Countries().sorted.count, 0)
        XCTAssertNil(Regions().sorted)
        XCTAssertEqual(try XCTUnwrap(GeoRegions(map: [:])).sorted.count, 0)
        XCTAssertEqual(Models().sorted.count, 0)
    }
}
