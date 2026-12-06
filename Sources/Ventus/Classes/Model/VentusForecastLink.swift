import Foundation

public struct VentusForecastLink: Equatable, Sendable {
    public static let hosts: Set<String> = ["ventus.ar", "www.ventus.ar", "ventus-52c5b.web.app", "ventus-52c5b.firebaseapp.com"]
    public static let defaultSpotId = "64141"
    static let legacySlugs = ["bariloche-dina-huapi": "64141"]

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
        guard parts.count >= 2 else {
            self.spotId = Self.defaultSpotId
            return
        }
        let segment = parts[1].lowercased()
        if let legacy = Self.legacySlugs[segment] {
            self.spotId = legacy
            return
        }
        let digits = segment.prefix { $0.isNumber }
        guard !digits.isEmpty, digits.count <= 9,
              digits.count == segment.count || segment.dropFirst(digits.count).first == "-" else { return nil }
        self.spotId = String(digits)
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
        URL(string: "https://\(host)/forecast/\(spotId)")!
    }
}
