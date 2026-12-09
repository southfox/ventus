import Foundation

public struct VentusForecastLink: Equatable, Sendable {
    public static let hosts: Set<String> = ["ventus.ar", "www.ventus.ar", "ventus-52c5b.web.app", "ventus-52c5b.firebaseapp.com"]
    public static let defaultSpotId = SavedMapLocationStore.primarySpotID

    public let spotId: String

    public init(spotId: String) {
        self.spotId = spotId
    }

    public init?(url: URL?) {
        guard let url,
              url.scheme?.lowercased() == "https",
              let host = url.host?.lowercased(),
              Self.hosts.contains(host) else { return nil }
        let parts = url.pathComponents.filter { $0 != "/" }
        guard parts.first == "forecast" else { return nil }
        let query = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        let value = { (name: String) in query.first { $0.name == name }?.value }
        if parts.count == 1, let latitude = value("lat").flatMap(Double.init), let longitude = value("lon").flatMap(Double.init) {
            guard (-90...90).contains(latitude), (-180...180).contains(longitude) else { return nil }
            self.spotId = Self.coordinateID(latitude: latitude, longitude: longitude)
            return
        }
        let city = parts.count >= 2 ? parts[1].lowercased() : (value("city")?.lowercased() ?? Self.defaultSpotId)
        guard VentusCities.city(spotID: city) != nil else { return nil }
        self.spotId = city
    }

    static func coordinateID(latitude: Double, longitude: Double) -> String {
        String(format: "%.4f, %.4f", locale: Locale(identifier: "en_US_POSIX"), latitude, longitude)
    }

    public static var handoffStore: UserDefaults { UserDefaults(suiteName: "group.org.forescoop.shared") ?? .standard }
    static let handoffKey = "appClipHandoffSpotId"

    public func saveForFullApp(in defaults: UserDefaults = Self.handoffStore) {
        defaults.set(spotId, forKey: Self.handoffKey)
    }

    public static func takeFromAppClip(in defaults: UserDefaults = Self.handoffStore) -> VentusForecastLink? {
        guard let spotId = defaults.string(forKey: handoffKey) else { return nil }
        defaults.removeObject(forKey: handoffKey)
        return VentusForecastLink(spotId: spotId)
    }

    public func url(host: String = "ventus.ar") -> URL {
        var components = URLComponents()
        components.scheme = "https"
        components.host = host
        if let location = OpenMeteoSpotLoader.coordinateLocation(from: spotId) {
            components.path = "/forecast/"
            components.queryItems = [
                URLQueryItem(name: "lat", value: String(format: "%.4f", locale: Locale(identifier: "en_US_POSIX"), location.latitude)),
                URLQueryItem(name: "lon", value: String(format: "%.4f", locale: Locale(identifier: "en_US_POSIX"), location.longitude)),
            ]
        } else {
            components.path = "/forecast/\(spotId)/"
        }
        return components.url!
    }
}
