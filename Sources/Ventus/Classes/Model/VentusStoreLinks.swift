import Foundation

public enum VentusStoreLinks {
    public static let appStore = URL(string: "https://apps.apple.com/app/id6799129931")!
    static let googlePlayKey = "ventusGooglePlayURL"

    public static var googlePlay: URL? {
        store.string(forKey: googlePlayKey).flatMap(validGooglePlay)
    }

    @discardableResult
    public static func applyRemoteLinks(_ data: Data?) -> URL? {
        guard let data,
              let links = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return googlePlay }
        if let url = (links["playStore"] as? String).flatMap(validGooglePlay) {
            store.set(url.absoluteString, forKey: googlePlayKey)
            return url
        }
        store.removeObject(forKey: googlePlayKey)
        return nil
    }

    static func validGooglePlay(_ string: String) -> URL? {
        guard let components = URLComponents(string: string),
              components.scheme == "https",
              components.host == "play.google.com",
              components.path.hasPrefix("/store/apps/"),
              let url = components.url else { return nil }
        return url
    }

    private static var store: UserDefaults {
        UserDefaults(suiteName: "group.org.forescoop.shared") ?? .standard
    }
}
