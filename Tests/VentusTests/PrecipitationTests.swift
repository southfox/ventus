import XCTest
@testable import Ventus

final class PrecipitationTests: XCTestCase {
    private let baseInitStamp = 1_796_018_400

    func testPerHourPrefersHourlyThenThreeHourlyThenSixHourly() throws {
        let forecast = try XCTUnwrap(makeForecast(
            initStamp: baseInitStamp,
            weathers: [
                "APCP1": ["0": 0.4],
                "APCP": ["0": 3.0, "3": 0.6],
                "APCP6": ["0": 6.0, "3": 6.0, "6": 1.2]
            ]
        ).forecast)

        XCTAssertEqual(try XCTUnwrap(forecast.precipitationPerHour(hh: "0")), 0.4, accuracy: 0.0001)
        XCTAssertEqual(try XCTUnwrap(forecast.precipitationPerHour(hh: "3")), 0.2, accuracy: 0.0001)
        XCTAssertEqual(try XCTUnwrap(forecast.precipitationPerHour(hh: "6")), 0.2, accuracy: 0.0001)
        XCTAssertNil(forecast.precipitationPerHour(hh: "9"))
    }

    func testNativeHourShiftsByInitializationDifference() throws {
        let base = try makeForecast(initStamp: baseInitStamp, weathers: ["APCP1": ["0": 0]])
        let earlierRun = try makeForecast(initStamp: baseInitStamp - 6 * 3_600, weathers: ["APCP1": ["0": 0]])

        XCTAssertEqual(earlierRun.nativeHour("6", relativeTo: base), "12")
        XCTAssertEqual(base.nativeHour("6", relativeTo: base), "6")
        XCTAssertEqual(earlierRun.nativeHour("6", relativeTo: nil), "6")
    }

    func testAgreementComparesModelsAtTheSameMoment() throws {
        let base = try makeForecast(
            initStamp: baseInitStamp,
            weathers: ["APCP1": ["6": 0, "12": 0]]
        )
        let earlierRun = try makeForecast(
            initStamp: baseInitStamp - 6 * 3_600,
            weathers: ["APCP1": ["12": 1.0, "18": 0]]
        )
        let models = [base, earlierRun]

        let atSix = try XCTUnwrap(models.precipitationAgreement(hour: "6", relativeTo: base))
        XCTAssertEqual(atSix.rainyModelCount, 1)
        XCTAssertEqual(atSix.percentage, 50)

        let atTwelve = try XCTUnwrap(models.precipitationAgreement(hour: "12", relativeTo: base))
        XCTAssertEqual(atTwelve.rainyModelCount, 0)
    }

    private func makeForecast(initStamp: Int, weathers: [String: [String: Double]]) throws -> SpotForecast {
        var model: [String: Any] = [
            "initstamp": initStamp,
            "model_name": "Test model",
            "WINDSPD": ["0": 5.0, "3": 5.0, "6": 5.0, "12": 5.0, "18": 5.0]
        ]
        for (key, values) in weathers {
            model[key] = values
        }
        return try XCTUnwrap(SpotForecast(map: [
            "id_spot": "test-spot",
            "spotname": "Test spot",
            "country": "Testland",
            "models": ["3"],
            "forecast": ["3": model]
        ]))
    }
}
