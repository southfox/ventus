import XCTest
@testable import Ventus

final class ResponseModelTests: XCTestCase {
    func testErrorMapsWindguruErrorResponses() throws {
        let map: [String: Any] = ["return": "error", "error_id": 2, "error_message": "Wrong password"]
        XCTAssertTrue(WGError.isMappable(map: map))
        XCTAssertFalse(WGError.isMappable(map: ["return": "error"]))
        let error = try XCTUnwrap(WGError(map: map))
        XCTAssertEqual(error.code, 2)
        XCTAssertEqual(error.message, "Wrong password")
        XCTAssertEqual(error.localizedDescription, "Wrong password")
        XCTAssertEqual(error.description, "WGError, error, 2, Wrong password")
    }

    func testErrorFallsBackWhenFieldsAreMissing() throws {
        let error = try XCTUnwrap(WGError(map: nil))
        XCTAssertEqual(error.code, -1)
        XCTAssertEqual(error.message, "Unknown error")
        XCTAssertEqual(error.localizedDescription, "Unknown error")
        XCTAssertEqual(error.description, "WGError")
    }

    func testCustomErrorDescriptions() {
        XCTAssertEqual(CustomError.cannotFindSpotId.description, "The spot id is not right.")
        XCTAssertEqual(CustomError.invalidParsing.description, "The pasing is not valid.")
        XCTAssertEqual(CustomError.cannotInit.description, "Cannot init")
        XCTAssertEqual(CustomError.notMappeable.description, "Cannot map")
        XCTAssertEqual(CustomError.unexpected(code: 7, message: "Boom").description, "7: Boom.")
        XCTAssertEqual(CustomError.unexpected(code: nil, message: "Boom").description, "An unexpected error occurred")
        XCTAssertEqual(CustomError.cannotInit.errorDescription, "Cannot init")
    }

    func testSuccessMapsReturnAndMessage() throws {
        let success = try XCTUnwrap(WGSuccess(map: ["return": "OK", "message": "Favourite spot added"]))
        XCTAssertEqual(success.returnString, "OK")
        XCTAssertEqual(success.message, "Favourite spot added")
        XCTAssertEqual(success.description, "WGSuccess, OK, Favourite spot added")
    }

    func testSetResultMapsEverySet() throws {
        let result = try XCTUnwrap(SetResult(map: ["count": 1, "sets": ["229823": "My forecast"]]))
        XCTAssertEqual(result.count, 1)
        XCTAssertEqual(result.sets?.first?.id, "229823")
        XCTAssertEqual(result.sets?.first?.name, "My forecast")
        XCTAssertEqual(result.sets?.first?.description, "SetInfo, 229823, My forecast")
        XCTAssertEqual(result.description, "SetResult \nSetInfo, 229823, My forecast")
    }

    func testSetResultWithoutSets() throws {
        let result = try XCTUnwrap(SetResult(map: [:]))
        XCTAssertEqual(result.count, 0)
        XCTAssertNil(result.sets)
        XCTAssertEqual(result.description, "SetResult ")
    }
}
