import XCTest
@testable import Ventus

final class PreferredForecastTests: XCTestCase {
    func testKeepsHourlyPublicForecastOverSparseAccountForecastWithoutRealTemperature() throws {
        let plain = try forecast(hours: Array(0...12), realTemperature: false)
        let account = try forecast(hours: [0, 6, 12], realTemperature: false)
        XCTAssertTrue(SpotForecast.preferredForecast(plain: plain, account: account) === plain)
    }

    func testUsesAccountForecastWhenItAddsRealTemperature() throws {
        let plain = try forecast(hours: Array(0...12), realTemperature: false)
        let account = try forecast(hours: [0, 3, 6, 9, 12], realTemperature: true)
        XCTAssertTrue(SpotForecast.preferredForecast(plain: plain, account: account) === account)
    }

    func testUsesAccountForecastWhenItIsAsDetailed() throws {
        let plain = try forecast(hours: [0, 3, 6], realTemperature: false)
        let account = try forecast(hours: Array(0...6), realTemperature: false)
        XCTAssertTrue(SpotForecast.preferredForecast(plain: plain, account: account) === account)
    }

    func testFallsBackToWhicheverForecastHasHours() throws {
        let plain = try forecast(hours: [0, 1, 2], realTemperature: false)
        let empty = try forecast(hours: [], realTemperature: false)
        XCTAssertTrue(SpotForecast.preferredForecast(plain: plain, account: nil) === plain)
        XCTAssertTrue(SpotForecast.preferredForecast(plain: empty, account: plain) === plain)
        XCTAssertNil(SpotForecast.preferredForecast(plain: empty, account: nil))
    }

    private func forecast(hours: [Int], realTemperature: Bool) throws -> SpotForecast {
        let values = Dictionary(uniqueKeysWithValues: hours.map { (String($0), 10.0) })
        var model: [String: Any] = [
            "initstamp": 1_796_623_200,
            "model_name": "Test model",
            "WINDSPD": values,
            "TMP": values
        ]
        if realTemperature { model["TMPE"] = values }
        return try XCTUnwrap(SpotForecast(map: [
            "id_spot": "bariloche",
            "spotname": "Bariloche",
            "country": "Argentina",
            "models": ["117"],
            "forecast": ["117": model]
        ]))
    }
}
