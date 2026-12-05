import SwiftData
import XCTest
@testable import Ventus

final class WindguruFineTuneTests: XCTestCase {
    private let fineTune = WindguruFineTune.bundled

    func testBundledFineTuneLoads() {
        XCTAssertGreaterThan(fineTune.version, 0)
        XCTAssertGreaterThan(fineTune.models.count, 50)
        XCTAssertEqual(fineTune.model(id: "3", name: "GFS 13 km")?.resolutionKm, 13)
        XCTAssertEqual(fineTune.model(id: "3", name: "GFS 13 km")?.preference, 1)
    }

    func testMatchesWindguruDefaultMixForBariloche() {
        let models: [(id: String, name: String, age: Double, expected: Double)] = [
            ("117", "IFS-HRES 9 km", 0, 0.299),
            ("29", "WRF 12 km", 0, 0.224),
            ("3", "GFS 13 km", 0, 0.207),
            ("45", "ICON 13 km", 0, 0.186),
            ("59", "GDPS 15 km", 6, 0.084),
            ("69", "Zephr-HD 3.3 km", 30, 0)
        ]
        let weights = models.map { fineTune.weight(id: $0.id, name: $0.name, ageHours: $0.age) }
        let total = weights.reduce(0, +)
        for (model, weight) in zip(models, weights) {
            XCTAssertEqual(weight / total, model.expected, accuracy: 0.01, model.name)
        }
    }

    func testAgeFactor() {
        XCTAssertEqual(fineTune.ageFactor(hours: 0), 1)
        XCTAssertEqual(fineTune.ageFactor(hours: fineTune.ageScaleHours), 0.5, accuracy: 0.0001)
        XCTAssertEqual(fineTune.ageFactor(hours: fineTune.cutoffHours), 0)
        XCTAssertGreaterThan(fineTune.ageFactor(hours: 6), fineTune.ageFactor(hours: 12))
    }

    func testUnknownModelUsesResolutionFromName() {
        XCTAssertEqual(WindguruFineTune.resolution(fromName: "Zephr-HD 3.3 km"), 3.3)
        XCTAssertEqual(WindguruFineTune.resolution(fromName: "AROME 1,3 km"), 1.3)
        XCTAssertNil(WindguruFineTune.resolution(fromName: "WG"))
        let unknown = fineTune.weight(id: nil, name: "Local 2 km", ageHours: 0)
        XCTAssertEqual(unknown, 0.5, accuracy: 0.0001)
    }

    func testIdentifierWithDifferentModelNameFallsBackToName() {
        XCTAssertNil(fineTune.model(id: "3", name: "Something else"))
        XCTAssertEqual(fineTune.model(id: nil, name: "IFS-HRES 9 km")?.model, "ifs")
    }

    func testBlendWeightsFollowResolutionAndAge() throws {
        let gfs = try forecast(model: 3, name: "GFS 13 km", initStamp: 1_700_000_000, wind: 10)
        let ifs = try forecast(model: 117, name: "IFS-HRES 9 km", initStamp: 1_700_000_000, wind: 20)
        let weights = fineTuneWeights(for: [gfs, ifs], fineTune: fineTune)
        XCTAssertEqual(weights[1] / weights[0], 13.0 / 9.0, accuracy: 0.001)

        let blended = try SpotForecast.blended([gfs, ifs], fineTune: fineTune)
        let expected = (10 / 13.0 + 20 / 9.0) / (1 / 13.0 + 1 / 9.0)
        XCTAssertEqual(blended?.forecast?.windSpeed(hh: "0") ?? 0, expected, accuracy: 0.01)

        let old = try forecast(model: 117, name: "IFS-HRES 9 km", initStamp: 1_700_000_000 - 40 * 3_600, wind: 20, hour: "40")
        let oldBlend = try SpotForecast.blended([gfs, old], fineTune: fineTune)
        XCTAssertEqual(oldBlend?.forecast?.windSpeed(hh: "0") ?? 0, 10, accuracy: 0.01)
    }

    func testStoreSeedsAndUpgradesVersion() throws {
        let container = try ModelContainer(
            for: WindguruFineTuneRecord.self, WindguruModelRecord.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
        let store = WindguruFineTuneStore(container: container)
        XCTAssertNil(store.load())

        let first = WindguruFineTune(version: 1, ageScaleHours: 12, cutoffHours: 30, models: [
            .init(id: 3, model: "gfs", name: "GFS 13 km", resolutionKm: 13, periodHours: 6, preference: 1)
        ])
        store.seed(with: first)
        XCTAssertEqual(store.load(), first)

        let older = WindguruFineTune(version: 0, ageScaleHours: 6, cutoffHours: 36, models: [])
        store.seed(with: older)
        XCTAssertEqual(store.load(), first)

        let newer = WindguruFineTune(version: 2, ageScaleHours: 10, cutoffHours: 24, models: [
            .init(id: 45, model: "icon", name: "ICON 13 km", resolutionKm: 13, periodHours: 6, preference: 0.9)
        ])
        store.seed(with: newer)
        XCTAssertEqual(store.load(), newer)
    }

    func testActivateReadsBundledJSONOnlyWhenTheBuildChanges() throws {
        let container = try ModelContainer(
            for: WindguruFineTuneRecord.self, WindguruModelRecord.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
        let store = WindguruFineTuneStore(container: container)
        let shipped = WindguruFineTune(version: 1, ageScaleHours: 12, cutoffHours: 30, models: [
            .init(id: 3, model: "gfs", name: "GFS 13 km", resolutionKm: 13, periodHours: 6, preference: 1)
        ])
        var reads = 0
        let source: () -> WindguruFineTune = { reads += 1; return shipped }

        XCTAssertEqual(store.activate(build: "100", bundled: source), shipped)
        XCTAssertEqual(reads, 1)
        XCTAssertEqual(store.activate(build: "100", bundled: source), shipped)
        XCTAssertEqual(reads, 1)
        XCTAssertEqual(store.activate(build: "101", bundled: source), shipped)
        XCTAssertEqual(reads, 2)
        XCTAssertEqual(store.seededBuild(), "101")
        WindguruFineTune.current = .bundled
    }

    func testRemoteNewerVersionReplacesAndOlderOrInvalidIsIgnored() throws {
        let container = try ModelContainer(
            for: WindguruFineTuneRecord.self, WindguruModelRecord.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
        let store = WindguruFineTuneStore(container: container)
        store.seed(with: WindguruFineTune(version: 2, ageScaleHours: 12, cutoffHours: 30, models: [
            .init(id: 3, model: "gfs", name: "GFS 13 km", resolutionKm: 13, periodHours: 6, preference: 1)
        ]))

        XCTAssertFalse(store.applyRemote(nil))
        XCTAssertFalse(store.applyRemote(Data("not json".utf8)))
        XCTAssertFalse(store.applyRemote(Data(#"{"version":9}"#.utf8)))
        XCTAssertFalse(store.applyRemote(remote(version: 3, resolution: 0)))
        XCTAssertFalse(store.applyRemote(remote(version: 2)))
        XCTAssertFalse(store.applyRemote(remote(version: 1)))
        XCTAssertEqual(store.load()?.version, 2)

        XCTAssertTrue(store.applyRemote(remote(version: 3)))
        XCTAssertEqual(store.load()?.version, 3)
        XCTAssertEqual(store.load()?.models.first?.name, "ICON 13 km")
        XCTAssertEqual(WindguruFineTune.current.version, 3)
        WindguruFineTune.current = .bundled
    }

    private func remote(version: Int, resolution: Double = 13) -> Data {
        Data(#"{"version":\#(version),"ageScaleHours":10,"cutoffHours":24,"models":[{"id":45,"model":"icon","name":"ICON 13 km","resolutionKm":\#(resolution),"preference":0.9}]}"#.utf8)
    }

    private func forecast(model: Int, name: String, initStamp: Int, wind: Double, hour: String = "0") throws -> SpotForecast {
        let forecast = try SpotForecast(map: [
            "id_spot": "1",
            "spotname": "Test Spot",
            "country": "Testland",
            "models": [model],
            "forecast": [
                "\(model)": [
                    "initstamp": initStamp,
                    "initdate": "2023-11-14 00:00:00",
                    "model_name": name,
                    "WINDSPD": [hour: wind]
                ]
            ]
        ])
        return try XCTUnwrap(forecast)
    }
}
