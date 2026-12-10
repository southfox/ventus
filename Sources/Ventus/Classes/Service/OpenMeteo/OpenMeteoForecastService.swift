import Foundation

public enum OpenMeteoError: Error, Equatable {
    case invalidRequest
    case http(Int)
    case api(String)
    case invalidResponse
}

public struct OpenMeteoForecastService: ForecastProviding {
    public typealias DataLoader = @Sendable (URL) async throws -> Data

    private let load: DataLoader
    private let languageCode: String

    public init(languageCode: String = Locale.current.language.languageCode?.identifier ?? "en", load: @escaping DataLoader = OpenMeteoForecastService.urlSessionLoader) {
        self.languageCode = languageCode
        self.load = load
    }

    public static let urlSessionLoader: DataLoader = { url in
        var request = URLRequest(url: url)
        request.timeoutInterval = 20
        let (data, response) = try await URLSession.shared.data(for: request)
        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) {
            throw OpenMeteoError.http(http.statusCode)
        }
        return data
    }

    public var availableModels: [OpenMeteoModel] { OpenMeteoModel.catalog }

    public func forecast(at location: ForecastLocation, modelIDs: [String]) async throws -> SpotForecast? {
        guard let map = try await forecastMap(at: location, modelIDs: modelIDs) else { return nil }
        return try SpotForecast(map: map)
    }

    public func modelForecasts(at location: ForecastLocation, modelIDs: [String]) async throws -> [SpotForecast] {
        guard let map = try await forecastMap(at: location, modelIDs: modelIDs),
              let models = map["forecast"] as? [String: Any] else { return [] }
        let order = OpenMeteoForecastTranslator.identifiers(for: modelIDs).compactMap { OpenMeteoModel.model(identifier: $0)?.id }
        return try order.compactMap { id in
            guard let info = models[id] else { return nil }
            var single = map
            single["forecast"] = [id: info]
            single["models"] = [Int(id)].compactMap { $0 }
            return try SpotForecast(map: single)
        }
    }

    private func forecastMap(at location: ForecastLocation, modelIDs: [String]) async throws -> [String: Any]? {
        guard let forecastURL = OpenMeteoForecastTranslator.forecastURL(latitude: location.latitude, longitude: location.longitude, modelIDs: modelIDs),
              let marineURL = OpenMeteoForecastTranslator.marineURL(latitude: location.latitude, longitude: location.longitude) else {
            throw OpenMeteoError.invalidRequest
        }
        async let marineData = try? load(marineURL)
        let forecast = try Self.object(from: try await load(forecastURL))
        let marine = await marineData.flatMap { try? Self.object(from: $0) }
        return OpenMeteoForecastTranslator.spotForecastMap(
            forecast: forecast,
            marine: marine,
            modelIDs: modelIDs,
            spotID: location.spotID ?? "0",
            name: location.name,
            country: location.country,
            coordinate: (location.latitude, location.longitude)
        )
    }

    public func searchPlaces(_ query: String) async throws -> [ForecastLocation] {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 2, let url = Self.searchURL(query: trimmed, languageCode: languageCode) else { return [] }
        let object = try Self.object(from: try await load(url))
        return (object["results"] as? [[String: Any]] ?? []).compactMap(Self.location)
    }

    static func searchURL(query: String, languageCode: String) -> URL? {
        var components = URLComponents(string: "https://geocoding-api.open-meteo.com/v1/search")
        components?.queryItems = [
            URLQueryItem(name: "name", value: query),
            URLQueryItem(name: "count", value: "10"),
            URLQueryItem(name: "language", value: languageCode),
            URLQueryItem(name: "format", value: "json"),
        ]
        return components?.url
    }

    static func location(_ result: [String: Any]) -> ForecastLocation? {
        guard let name = result["name"] as? String,
              let latitude = OpenMeteoForecastTranslator.number(result["latitude"] as Any),
              let longitude = OpenMeteoForecastTranslator.number(result["longitude"] as Any) else { return nil }
        return ForecastLocation(
            latitude: latitude,
            longitude: longitude,
            name: name,
            region: result["admin1"] as? String,
            country: result["country"] as? String,
            timeZone: result["timezone"] as? String
        )
    }

    static func object(from data: Data) throws -> [String: Any] {
        guard let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw OpenMeteoError.invalidResponse
        }
        if object["error"] as? Bool == true {
            throw OpenMeteoError.api(object["reason"] as? String ?? "")
        }
        return object
    }
}
