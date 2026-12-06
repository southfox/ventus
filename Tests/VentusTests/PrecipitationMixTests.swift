import XCTest
@testable import Ventus

final class PrecipitationMixTests: XCTestCase {
    private let initStamp = 1_796_018_400
    private let equalWeights = WindguruFineTune(version: 1, ageScaleHours: 12, cutoffHours: 30, models: [])

    func testMedianHidesASingleWetModelButKeepsItsCeiling() throws {
        let mix = try XCTUnwrap(SpotForecast.blended(models([0.4, 0, 0, 0, 0]), fineTune: equalWeights, precipitationMode: .median)?.forecast)
        XCTAssertEqual(try XCTUnwrap(mix.precipitationPerHour(hh: "0")), 0, accuracy: 0.0001)
        XCTAssertEqual(try XCTUnwrap(mix.precipitationCeilingPerHour(hh: "0")), 0.4, accuracy: 0.0001)
        let display = ForecastPrecipitationDisplay.make(
            millimetersPerHour: mix.precipitationPerHour(hh: "0"),
            ceilingMillimetersPerHour: mix.precipitationCeilingPerHour(hh: "0"),
            unit: .millimeters
        )
        XCTAssertEqual(display.kind, .otherModels)
        XCTAssertEqual(display.text, "≤0.4")
    }

    func testFineTuneAveragesEveryModel() throws {
        let mix = try XCTUnwrap(SpotForecast.blended(models([0.4, 0, 0, 0, 0]), fineTune: equalWeights, precipitationMode: .fineTune)?.forecast)
        XCTAssertEqual(try XCTUnwrap(mix.precipitationPerHour(hh: "0")), 0.08, accuracy: 0.0001)
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: 0.08, unit: .millimeters).text, "0.1")
    }

    func testMissingModelsAreLeftOutOfTheMix() throws {
        let mix = try XCTUnwrap(SpotForecast.blended(models([0.6, nil, nil]), fineTune: equalWeights, precipitationMode: .median)?.forecast)
        XCTAssertEqual(try XCTUnwrap(mix.precipitationPerHour(hh: "0")), 0.6, accuracy: 0.0001)
        XCTAssertNil(mix.precipitationPerHour(hh: "3"))
    }

    func testThreeHourAmountsArePerHour() throws {
        let mix = try XCTUnwrap(SpotForecast.blended(
            [model("3", ["APCP": ["0": 1.2]]), model("45", ["APCP": ["0": 0.0]]), model("59", ["APCP": ["0": 0.0]])],
            fineTune: equalWeights, precipitationMode: .median
        )?.forecast)
        XCTAssertEqual(try XCTUnwrap(mix.precipitationPerHour(hh: "0")), 0, accuracy: 0.0001)
        XCTAssertEqual(try XCTUnwrap(mix.precipitationCeilingPerHour(hh: "0")), 0.4, accuracy: 0.0001)
    }

    @MainActor
    func testRestoredForecastUsesTheCurrentRainMix() throws {
        let sources = models([0.4, 0, 0, 0, 0])
        let cachedMedian = try XCTUnwrap(SpotForecast.blended(sources, precipitationMode: .median))
        let restored = ForecastDashboardViewModel.restoredForecast(cachedMedian, modelForecasts: sources, precipitationMode: .fineTune)
        let expected = try XCTUnwrap(SpotForecast.blended(sources, precipitationMode: .fineTune))
        XCTAssertEqual(try XCTUnwrap(restored.forecast?.precipitationPerHour(hh: "0")), try XCTUnwrap(expected.forecast?.precipitationPerHour(hh: "0")), accuracy: 0.0001)
        XCTAssertGreaterThan(try XCTUnwrap(restored.forecast?.precipitationPerHour(hh: "0")), 0)

        let single = sources[0]
        XCTAssertTrue(ForecastDashboardViewModel.restoredForecast(single, modelForecasts: [single], precipitationMode: .fineTune) === single)
    }

    func testDisplayStates() {
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: nil, unit: .millimeters).kind, .unavailable)
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: nil, unit: .millimeters).text, "—")
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: 0, unit: .millimeters).kind, .none)
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: 0, ceilingMillimetersPerHour: 0.05, unit: .millimeters).kind, .none)
        let trace = ForecastPrecipitationDisplay.make(millimetersPerHour: 0.03, unit: .millimeters)
        XCTAssertEqual(trace.kind, .trace)
        XCTAssertEqual(trace.text, "<0.1")
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: 0.4, unit: .millimeters).text, "0.4")
    }

    func testInchesUseTheirOwnPrecision() {
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: 2.54, unit: .inches).text, "0.10")
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: 0.1, unit: .inches).text, "<0.01")
        XCTAssertEqual(ForecastPrecipitationDisplay.make(millimetersPerHour: 0, ceilingMillimetersPerHour: 0.4, unit: .inches).text, "≤0.02")
    }

    func testAgreementCountsOnlyModelsWithData() {
        let agreement = models([0.4, 0, 0, 0, 0, nil]).precipitationAgreement(hour: "0")
        XCTAssertEqual(agreement?.rainyModelCount, 1)
        XCTAssertEqual(agreement?.modelCount, 5)
        XCTAssertEqual(agreement?.percentage, 20)
    }

    func testPreferencesDefaultToHiddenAgreementAndMedian() {
        let store = ForecastPrecipitationPreferences.store
        let savedAgreement = store.object(forKey: ForecastPrecipitationPreferences.agreementKey)
        let savedMode = store.object(forKey: ForecastPrecipitationPreferences.mixModeKey)
        defer {
            store.set(savedAgreement, forKey: ForecastPrecipitationPreferences.agreementKey)
            store.set(savedMode, forKey: ForecastPrecipitationPreferences.mixModeKey)
        }
        store.removeObject(forKey: ForecastPrecipitationPreferences.agreementKey)
        store.removeObject(forKey: ForecastPrecipitationPreferences.mixModeKey)
        XCTAssertFalse(ForecastPrecipitationPreferences.showsRainAgreement)
        XCTAssertEqual(ForecastPrecipitationPreferences.mixMode, .median)
        ForecastPrecipitationPreferences.mixMode = .fineTune
        XCTAssertEqual(ForecastPrecipitationPreferences.mixMode, .fineTune)
    }

    private func models(_ amounts: [Double?]) -> [SpotForecast] {
        let ids = ["3", "45", "59", "64", "21", "36"]
        return amounts.enumerated().map { index, amount in
            var hourly = [String: Double]()
            if let amount { hourly["0"] = amount }
            return model(ids[index], hourly.isEmpty ? [:] : ["APCP1": hourly])
        }
    }

    private func model(_ id: String, _ weathers: [String: [String: Double]]) -> SpotForecast {
        var forecast: [String: Any] = [
            "initstamp": initStamp,
            "model_name": "Model \(id)",
            "WINDSPD": ["0": 5.0, "3": 5.0]
        ]
        for (key, values) in weathers { forecast[key] = values }
        return try! XCTUnwrap(SpotForecast(map: [
            "id_spot": "test-spot",
            "spotname": "Test spot",
            "country": "Testland",
            "models": [id],
            "forecast": [id: forecast]
        ]))
    }
}
