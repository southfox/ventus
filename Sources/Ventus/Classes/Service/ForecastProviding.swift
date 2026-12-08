import Foundation

public struct ForecastLocation: Sendable, Hashable, Codable {
    public let latitude: Double
    public let longitude: Double
    public let name: String
    public let region: String?
    public let country: String?
    public let timeZone: String?
    public let spotID: String?

    public init(latitude: Double, longitude: Double, name: String, region: String? = nil, country: String? = nil, timeZone: String? = nil, spotID: String? = nil) {
        self.latitude = latitude
        self.longitude = longitude
        self.name = name
        self.region = region
        self.country = country
        self.timeZone = timeZone
        self.spotID = spotID
    }

    public var id: String { Self.id(latitude: latitude, longitude: longitude) }

    public static func id(latitude: Double, longitude: Double) -> String {
        String(format: "%.4f,%.4f", latitude, longitude)
    }

    public var subtitle: String {
        [region, country].compactMap { $0?.isEmpty == false ? $0 : nil }.joined(separator: ", ")
    }
}

public protocol ForecastProviding: Sendable {
    func forecast(at location: ForecastLocation, modelIDs: [String]) async throws -> SpotForecast?
    func modelForecasts(at location: ForecastLocation, modelIDs: [String]) async throws -> [SpotForecast]
    func searchPlaces(_ query: String) async throws -> [ForecastLocation]
    var availableModels: [OpenMeteoModel] { get }
}
