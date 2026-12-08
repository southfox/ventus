import CoreLocation
import XCTest
@testable import Ventus

final class DashboardOpenMeteoTests: XCTestCase {
    @MainActor
    func testMapCoordinateLoadsWithoutSigningIn() async throws {
        let provider = FakeForecastProvider()
        let viewModel = ForecastDashboardViewModel(
            forecastService: ForecastWindguruMockup(),
            forecastProvider: provider,
            environment: .preview
        )
        await viewModel.loadCoordinateForecast(
            coordinate: CLLocationCoordinate2D(latitude: -41.1335, longitude: -71.3103),
            locationName: "Bariloche",
            forceRefresh: true,
            account: WindguruAccount(credentialStore: SignedOutCredentials())
        )

        XCTAssertNil(viewModel.errorMessage)
        let request = await provider.lastRequest
        XCTAssertEqual(request?.location.id, "-41.1335,-71.3103")
        XCTAssertEqual(request?.location.name, "Bariloche")
        XCTAssertEqual(request?.modelIDs, OpenMeteoModel.defaultModels)
        XCTAssertEqual(viewModel.displayedModelForecasts.compactMap(\.model), ["9001", "9002"])
        XCTAssertEqual(viewModel.selectedModelIDs, ["9001", "9002"])
        XCTAssertEqual(Set(viewModel.usableModelIDs), Set(OpenMeteoModel.catalog.map(\.id)))
        XCTAssertNotNil(viewModel.forecast)
        XCTAssertEqual(viewModel.coordinateLocationName, "Bariloche")

        await viewModel.loadModelNames(for: ["9001", "9002"])
        XCTAssertEqual(viewModel.modelNamesByID["9002"], "ECMWF IFS")
    }

    @MainActor
    func testChosenModelsAreRequestedAndFailuresShowAnError() async {
        let provider = FakeForecastProvider()
        let viewModel = ForecastDashboardViewModel(forecastService: ForecastWindguruMockup(), forecastProvider: provider, environment: .preview)
        let account = WindguruAccount(credentialStore: SignedOutCredentials())
        let coordinate = CLLocationCoordinate2D(latitude: 10, longitude: 20)

        await viewModel.loadCoordinateForecast(coordinate: coordinate, modelIDs: ["9004"], forceRefresh: true, account: account)
        let request = await provider.lastRequest
        XCTAssertEqual(request?.modelIDs, ["9004"])

        await provider.fail()
        await viewModel.loadCoordinateForecast(coordinate: coordinate, modelIDs: ["9001"], forceRefresh: true, account: account)
        XCTAssertNotNil(viewModel.errorMessage)
    }

    @MainActor
    func testSavedSpotsLoadFromOpenMeteoUnderTheirSpotNumber() async throws {
        let provider = FakeForecastProvider()
        let viewModel = ForecastDashboardViewModel(forecastService: ForecastWindguruMockup(), forecastProvider: provider, environment: .preview)
        let account = WindguruAccount(credentialStore: SignedOutCredentials())

        let loaded = await viewModel.loadForecast(spotID: SavedMapLocationStore.primarySpotID, isChangingSpot: true, persistSelection: true, forceRefresh: true, account: account)
        XCTAssertTrue(loaded)
        let request = await provider.lastRequest
        XCTAssertEqual(request?.location.name, "Bariloche")
        XCTAssertEqual(request?.location.spotID, SavedMapLocationStore.primarySpotID)
        XCTAssertEqual(request?.modelIDs, OpenMeteoModel.defaultModels)
        XCTAssertEqual(viewModel.forecast?.identifier, SavedMapLocationStore.primarySpotID)
        XCTAssertEqual(viewModel.displayedForecastSpotID, SavedMapLocationStore.primarySpotID)
        XCTAssertEqual(viewModel.selectedModelIDs, ["9001", "9002"])
        XCTAssertEqual(Set(viewModel.usableModelIDs), Set(OpenMeteoModel.catalog.map(\.id)))

        await viewModel.loadForecast(spotID: SavedMapLocationStore.primarySpotID, modelIDs: ["9004", "45"], isChangingSpot: false, persistSelection: true, forceRefresh: true, account: account)
        let narrowed = await provider.lastRequest
        XCTAssertEqual(narrowed?.modelIDs, ["9004"])

        await viewModel.loadForecast(spotID: SavedMapLocationStore.primarySpotID, modelIDs: ["3", "45"], isChangingSpot: false, persistSelection: true, forceRefresh: true, account: account)
        let legacy = await provider.lastRequest
        XCTAssertEqual(legacy?.modelIDs, OpenMeteoModel.defaultModels)
    }

    @MainActor
    func testSpotsWithoutCoordinatesKeepTheOldPath() async {
        let provider = FakeForecastProvider()
        let viewModel = ForecastDashboardViewModel(forecastService: ForecastWindguruMockup(), forecastProvider: provider, environment: .preview)
        await viewModel.loadForecast(spotID: "12345", isChangingSpot: true, persistSelection: false, forceRefresh: true, account: WindguruAccount(credentialStore: SignedOutCredentials()))
        let request = await provider.lastRequest
        XCTAssertNil(request)
    }

    func testModelForecastsAreSplitPerModel() async throws {
        let body = #"{"latitude":1,"longitude":2,"utc_offset_seconds":0,"hourly":{"time":[1765180800,1765184400],"wind_speed_10m_gfs_seamless":[5,6],"wind_speed_10m_icon_seamless":[7,8]}}"#
        let service = OpenMeteoForecastService { url in
            guard url.host == "api.open-meteo.com" else { throw OpenMeteoError.http(404) }
            return Data(body.utf8)
        }
        let forecasts = try await service.modelForecasts(at: ForecastLocation(latitude: 1, longitude: 2, name: "X"), modelIDs: ["9004", "9001"])
        XCTAssertEqual(forecasts.compactMap(\.model), ["9004", "9001"])
        XCTAssertEqual(forecasts.map(\.forecasts.count), [1, 1])
        XCTAssertEqual(forecasts.first?.forecast?.windSpeed(hh: "1"), 8)
        XCTAssertEqual(forecasts.last?.currentModels, [9001])
    }
}

private actor FakeForecastProvider: ForecastProviding {
    struct Request { let location: ForecastLocation; let modelIDs: [String] }
    private(set) var lastRequest: Request?
    private var failing = false

    func fail() { failing = true }

    nonisolated var availableModels: [OpenMeteoModel] { OpenMeteoModel.catalog }

    func forecast(at location: ForecastLocation, modelIDs: [String]) async throws -> SpotForecast? {
        try await modelForecasts(at: location, modelIDs: modelIDs).first
    }

    func modelForecasts(at location: ForecastLocation, modelIDs: [String]) async throws -> [SpotForecast] {
        lastRequest = Request(location: location, modelIDs: modelIDs)
        if failing { throw OpenMeteoError.http(500) }
        return try ["9001", "9002"].map { id in
            let map: [String: Any] = [
                "id_spot": location.spotID ?? "0", "spotname": location.name, "country": "",
                "lat": location.latitude, "lon": location.longitude, "tz": "UTC", "models": [Int(id)!],
                "forecast": [id: ["initstamp": 1_765_180_800, "model_name": id, "WINDSPD": ["0": 5.0, "1": 6.0], "TMP": ["0": 10.0, "1": 11.0]]],
            ]
            return try XCTUnwrap(SpotForecast(map: map))
        }
    }

    func searchPlaces(_ query: String) async throws -> [ForecastLocation] { [] }
}

private final class SignedOutCredentials: WindguruCredentialStoring, @unchecked Sendable {
    func activeUsername() -> String? { nil }
    func saveActiveUsername(_ username: String) throws {}
    func removeActiveUsername() {}
    func activeProUser() -> Bool { false }
    func saveActiveProUser(_ isProUser: Bool) throws {}
    func removeActiveProUser() {}
    func password(for username: String) -> String? { nil }
    func save(password: String, for username: String) throws {}
    func removePassword(for username: String) {}
}
