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
        VentusCity(spotID: "64141", name: "Bariloche", region: "Argentina", latitude: -41.1281, longitude: -71.3480),
        VentusCity(spotID: "261", name: "Buenos Aires", region: "Argentina", latitude: -34.6132, longitude: -58.3772),
        VentusCity(spotID: "98698", name: "New York (Gilgo Beach)", region: "United States", latitude: 40.6184, longitude: -73.3976),
        VentusCity(spotID: "75401", name: "San Francisco", region: "United States", latitude: 37.7749, longitude: -122.4194),
        VentusCity(spotID: "229", name: "Miami Beach", region: "United States", latitude: 25.7907, longitude: -80.1301),
        VentusCity(spotID: "130534", name: "Berlin", region: "Germany", latitude: 52.5244, longitude: 13.4105),
        VentusCity(spotID: "171348", name: "Hamburg", region: "Germany", latitude: 53.5507, longitude: 9.9930),
        VentusCity(spotID: "3619", name: "Madrid (Valmayor)", region: "Spain", latitude: 40.5450, longitude: -4.0350),
        VentusCity(spotID: "48887", name: "Barcelona", region: "Spain", latitude: 41.3888, longitude: 2.1590),
        VentusCity(spotID: "43", name: "Tarifa", region: "Spain", latitude: 36.0139, longitude: -5.6070),
        VentusCity(spotID: "263", name: "Rio de Janeiro", region: "Brazil", latitude: -22.9064, longitude: -43.1822),
        VentusCity(spotID: "434", name: "São Paulo (Guarapiranga)", region: "Brazil", latitude: -23.7300, longitude: -46.7300),
        VentusCity(spotID: "519", name: "Paris (Île-de-France)", region: "France", latitude: 48.8534, longitude: 2.3488),
        VentusCity(spotID: "9355", name: "Marseille", region: "France", latitude: 43.2970, longitude: 5.3811),
        VentusCity(spotID: "181561", name: "Lisbon (Belém)", region: "Portugal", latitude: 38.6988, longitude: -9.1929),
        VentusCity(spotID: "4167", name: "Porto (Matosinhos)", region: "Portugal", latitude: 41.1821, longitude: -8.6891),
        VentusCity(spotID: "298527", name: "Tokyo", region: "Asia", latitude: 35.6895, longitude: 139.6917),
        VentusCity(spotID: "4900", name: "Hong Kong", region: "Asia", latitude: 22.2783, longitude: 114.1747),
        VentusCity(spotID: "312", name: "Singapore", region: "Asia", latitude: 1.2897, longitude: 103.8501),
        VentusCity(spotID: "91", name: "Cape Town", region: "Africa", latitude: -33.9258, longitude: 18.4232),
        VentusCity(spotID: "13", name: "Hurghada", region: "Africa", latitude: 27.2574, longitude: 33.8129),
        VentusCity(spotID: "221", name: "Sydney", region: "Oceania", latitude: -33.8679, longitude: 151.2073),
        VentusCity(spotID: "25747", name: "Auckland", region: "Oceania", latitude: -36.8485, longitude: 174.7635),
    ]

    public static func city(spotID: String) -> VentusCity? {
        all.first { $0.spotID == spotID }
    }
}
