import Foundation

public struct VentusCity: Sendable, Equatable {
    public let spotID: String
    public let name: String
    public let region: String
    public let latitude: Double
    public let longitude: Double
}

public enum VentusCities {
    public static let all: [VentusCity] = [
        VentusCity(spotID: "bariloche", name: "Bariloche", region: "Argentina", latitude: -41.1281, longitude: -71.3480),
        VentusCity(spotID: "buenos-aires", name: "Buenos Aires", region: "Argentina", latitude: -34.6132, longitude: -58.3772),
        VentusCity(spotID: "new-york", name: "New York", region: "United States", latitude: 40.7128, longitude: -74.0060),
        VentusCity(spotID: "san-francisco", name: "San Francisco", region: "United States", latitude: 37.7749, longitude: -122.4194),
        VentusCity(spotID: "miami-beach", name: "Miami Beach", region: "United States", latitude: 25.7907, longitude: -80.1301),
        VentusCity(spotID: "berlin", name: "Berlin", region: "Germany", latitude: 52.5244, longitude: 13.4105),
        VentusCity(spotID: "hamburg", name: "Hamburg", region: "Germany", latitude: 53.5507, longitude: 9.9930),
        VentusCity(spotID: "madrid", name: "Madrid", region: "Spain", latitude: 40.4168, longitude: -3.7038),
        VentusCity(spotID: "barcelona", name: "Barcelona", region: "Spain", latitude: 41.3888, longitude: 2.1590),
        VentusCity(spotID: "tarifa", name: "Tarifa", region: "Spain", latitude: 36.0139, longitude: -5.6070),
        VentusCity(spotID: "rio-de-janeiro", name: "Rio de Janeiro", region: "Brazil", latitude: -22.9064, longitude: -43.1822),
        VentusCity(spotID: "sao-paulo", name: "São Paulo", region: "Brazil", latitude: -23.5505, longitude: -46.6333),
        VentusCity(spotID: "paris", name: "Paris", region: "France", latitude: 48.8566, longitude: 2.3522),
        VentusCity(spotID: "marseille", name: "Marseille", region: "France", latitude: 43.2970, longitude: 5.3811),
        VentusCity(spotID: "lisbon", name: "Lisbon", region: "Portugal", latitude: 38.7223, longitude: -9.1393),
        VentusCity(spotID: "porto", name: "Porto", region: "Portugal", latitude: 41.1579, longitude: -8.6291),
        VentusCity(spotID: "tokyo", name: "Tokyo", region: "Asia", latitude: 35.6895, longitude: 139.6917),
        VentusCity(spotID: "hong-kong", name: "Hong Kong", region: "Asia", latitude: 22.2783, longitude: 114.1747),
        VentusCity(spotID: "singapore", name: "Singapore", region: "Asia", latitude: 1.2897, longitude: 103.8501),
        VentusCity(spotID: "cape-town", name: "Cape Town", region: "Africa", latitude: -33.9258, longitude: 18.4232),
        VentusCity(spotID: "hurghada", name: "Hurghada", region: "Africa", latitude: 27.2574, longitude: 33.8129),
        VentusCity(spotID: "sydney", name: "Sydney", region: "Oceania", latitude: -33.8679, longitude: 151.2073),
        VentusCity(spotID: "auckland", name: "Auckland", region: "Oceania", latitude: -36.8485, longitude: 174.7635),
    ]

    public static func city(spotID: String) -> VentusCity? {
        all.first { $0.spotID == spotID }
    }
}
