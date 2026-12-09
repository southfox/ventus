import XCTest
@testable import Ventus

final class OpenMeteoForecastServiceTests: XCTestCase {
    private let bariloche = ForecastLocation(latitude: -41.1335, longitude: -71.3103, name: "Bariloche", region: "Río Negro", country: "Argentina", timeZone: "America/Argentina/Salta")

    private let forecastJSON = #"{"latitude":-41.125,"longitude":-71.375,"utc_offset_seconds":-10800,"timezone":"America/Argentina/Salta","hourly":{"time":[1765180800,1765184400],"wind_speed_10m_gfs_seamless":[7.2,8.0],"temperature_2m_gfs_seamless":[13.4,14.0]}}"#

    private func service(_ responses: [String: String], recorder: URLRecorder? = nil) -> OpenMeteoForecastService {
        OpenMeteoForecastService(languageCode: "es") { url in
            await recorder?.append(url)
            guard let host = url.host, let body = responses[host] else { throw OpenMeteoError.http(404) }
            return Data(body.utf8)
        }
    }

    func testForecastUsesTheLocationAndKeepsWorkingWithoutWaves() async throws {
        let recorder = URLRecorder()
        let forecast = try await service(["api.open-meteo.com": forecastJSON], recorder: recorder)
            .forecast(at: bariloche, modelIDs: ["9001"])
        let spot = try XCTUnwrap(forecast)
        XCTAssertEqual(spot.identifier, "0")
        XCTAssertTrue(spot.isCoordinateLocation)
        XCTAssertEqual(spot.spotname, "Bariloche")
        XCTAssertEqual(spot.country, "Argentina")
        XCTAssertEqual(spot.forecast?.windSpeed(hh: "1"), 8.0)
        XCTAssertNil(spot.forecast?.waveHeight(hh: "0"))
        let hosts = await recorder.urls.compactMap(\.host).sorted()
        XCTAssertEqual(hosts, ["api.open-meteo.com", "marine-api.open-meteo.com"])
    }

    func testForecastAddsWavesWhenTheMarineAPIAnswers() async throws {
        let marine = #"{"hourly":{"time":[1765180800],"wave_height":[1.4]}}"#
        let spot = try await service(["api.open-meteo.com": forecastJSON, "marine-api.open-meteo.com": marine])
            .forecast(at: bariloche, modelIDs: ["9001"])
        XCTAssertEqual(spot?.forecast?.waveHeight(hh: "0"), 1.4)
    }

    func testForecastErrors() async {
        await XCTAssertThrowsAsync(try await self.service(["api.open-meteo.com": #"{"error":true,"reason":"Latitude must be in range"}"#])
            .forecast(at: self.bariloche, modelIDs: ["9001"]), OpenMeteoError.api("Latitude must be in range"))
        await XCTAssertThrowsAsync(try await self.service(["api.open-meteo.com": "not json"])
            .forecast(at: self.bariloche, modelIDs: ["9001"]), OpenMeteoError.invalidResponse)
        await XCTAssertThrowsAsync(try await self.service([:])
            .forecast(at: self.bariloche, modelIDs: ["9001"]), OpenMeteoError.http(404))
        let empty = try? await service(["api.open-meteo.com": #"{"hourly":{"time":[]}}"#]).forecast(at: bariloche, modelIDs: ["9001"])
        XCTAssertNil(empty ?? nil)
    }

    func testSearchPlaces() async throws {
        let recorder = URLRecorder()
        let body = #"{"results":[{"name":"San Carlos de Bariloche","latitude":-41.14557,"longitude":-71.30822,"admin1":"Río Negro","country":"Argentina","timezone":"America/Argentina/Salta"},{"name":"Broken"}]}"#
        let places = try await service(["geocoding-api.open-meteo.com": body], recorder: recorder).searchPlaces("  Bariloche ")
        XCTAssertEqual(places.count, 1)
        XCTAssertEqual(places.first?.name, "San Carlos de Bariloche")
        XCTAssertEqual(places.first?.subtitle, "Río Negro, Argentina")
        XCTAssertEqual(places.first?.timeZone, "America/Argentina/Salta")
        let url = await recorder.urls.first
        let items = URLComponents(url: try XCTUnwrap(url), resolvingAgainstBaseURL: false)?.queryItems ?? []
        XCTAssertEqual(items.first { $0.name == "name" }?.value, "Bariloche")
        XCTAssertEqual(items.first { $0.name == "language" }?.value, "es")
    }

    func testSearchIgnoresShortQueriesAndHandlesNoResults() async throws {
        let recorder = URLRecorder()
        let short = try await service([:], recorder: recorder).searchPlaces(" a ")
        XCTAssertEqual(short, [])
        let calls = await recorder.urls
        XCTAssertTrue(calls.isEmpty)
        let none = try await service(["geocoding-api.open-meteo.com": #"{"generationtime_ms":0.5}"#]).searchPlaces("zzzz")
        XCTAssertEqual(none, [])
    }

    func testLocationIdentifiers() {
        XCTAssertEqual(ForecastLocation.id(latitude: -41.13349, longitude: -71.3), "-41.1335,-71.3000")
        XCTAssertEqual(ForecastLocation(latitude: 0, longitude: 0, name: "X").subtitle, "")
        XCTAssertEqual(ForecastLocation(latitude: 0, longitude: 0, name: "X", region: "", country: "Chile").subtitle, "Chile")
        XCTAssertEqual(OpenMeteoForecastService(load: { _ in Data() }).availableModels, OpenMeteoModel.catalog)
    }
}

actor URLRecorder {
    private(set) var urls = [URL]()
    func append(_ url: URL) { urls.append(url) }
}

func XCTAssertThrowsAsync<E: Error & Equatable>(_ expression: @autoclosure () async throws -> some Any, _ expected: E, file: StaticString = #filePath, line: UInt = #line) async {
    do {
        _ = try await expression()
        XCTFail("Expected \(expected)", file: file, line: line)
    } catch let error as E {
        XCTAssertEqual(error, expected, file: file, line: line)
    } catch {
        XCTFail("Unexpected \(error)", file: file, line: line)
    }
}
