import XCTest
@testable import Ventus

final class RainPreferenceTests: XCTestCase {
    private let initStamp = 1_796_018_400

    func testHeaderKeepsRainSymbolsWhenAgreementIsHidden() {
        let symbols = ["cloud.rain.fill", "wind"]
        XCTAssertEqual(ForecastPrecipitationAgreement.headerSymbols(symbols, agreement: nil), symbols)
    }

    func testHeaderKeepsRainSymbolsWhenNoModelForecastsRain() {
        let symbols = ["cloud.drizzle.fill"]
        let agreement = ForecastPrecipitationAgreement(rainyModelCount: 0, modelCount: 4)
        XCTAssertEqual(ForecastPrecipitationAgreement.headerSymbols(symbols, agreement: agreement), symbols)
    }

    func testHeaderMovesRainToTheAgreementWhenItIsShown() {
        let agreement = ForecastPrecipitationAgreement(rainyModelCount: 2, modelCount: 4)
        XCTAssertEqual(
            ForecastPrecipitationAgreement.headerSymbols(["cloud.rain.fill", "cloud.snow.fill", "sun.max.fill"], agreement: agreement),
            ["sun.max.fill"]
        )
    }

    func testWidgetBlendsTheSelectedModelsWithTheRainMix() async throws {
        let sources = ["3": model("3", 0.4), "45": model("45", 0), "59": model("59", 0)]
        let median = await WidgetForecastLoader.forecast(modelIDs: ["3", "45", "59"], precipitationMode: .median) { sources[$0 ?? ""] }
        let fineTune = await WidgetForecastLoader.forecast(modelIDs: ["3", "45", "59"], precipitationMode: .fineTune) { sources[$0 ?? ""] }
        XCTAssertEqual(try XCTUnwrap(median?.forecast?.precipitationPerHour(hh: "0")), 0, accuracy: 0.0001)
        XCTAssertGreaterThan(try XCTUnwrap(fineTune?.forecast?.precipitationPerHour(hh: "0")), 0)
    }

    func testWidgetUsesTheRemainingModelWhenOthersFail() async {
        let only = model("45", 0.2)
        let forecast = await WidgetForecastLoader.forecast(modelIDs: ["3", "45"]) { $0 == "45" ? only : nil }
        XCTAssertTrue(forecast === only)
    }

    func testWidgetFallsBackToTheDefaultForecast() async {
        let fallback = model("3", 0)
        let none = await WidgetForecastLoader.forecast(modelIDs: []) { $0 == nil ? fallback : nil }
        let failed = await WidgetForecastLoader.forecast(modelIDs: ["45", "59"]) { $0 == nil ? fallback : nil }
        let single = await WidgetForecastLoader.forecast(modelIDs: ["45"]) { $0 == nil ? fallback : nil }
        XCTAssertTrue(none === fallback)
        XCTAssertTrue(failed === fallback)
        XCTAssertTrue(single === fallback)
    }

    private func model(_ id: String, _ rain: Double) -> SpotForecast {
        try! XCTUnwrap(SpotForecast(map: [
            "id_spot": "test-spot",
            "spotname": "Test spot",
            "country": "Testland",
            "models": [id],
            "forecast": [id: [
                "initstamp": initStamp,
                "model_name": "Model \(id)",
                "WINDSPD": ["0": 5.0, "3": 5.0],
                "APCP1": ["0": rain]
            ] as [String: Any]]
        ]))
    }
}
