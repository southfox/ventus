import Foundation

public enum VentusStoreLinks {
    public static let appStore = URL(string: "https://apps.apple.com/app/id6799129931")!
    public static let defaultWebsite = URL(string: "https://ventus-52c5b.web.app")!
    static let googlePlayKey = "ventusGooglePlayURL"
    static let websiteKey = "ventusWebsiteURL"

    public static var website: URL {
        store.string(forKey: websiteKey).flatMap(validWebsite) ?? defaultWebsite
    }

    public static var googlePlay: URL? {
        store.string(forKey: googlePlayKey).flatMap(validGooglePlay)
    }

    @discardableResult
    public static func applyRemoteLinks(_ data: Data?) -> URL? {
        guard let data,
              let links = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return googlePlay }
        if let url = (links["website"] as? String).flatMap(validWebsite) {
            store.set(url.absoluteString, forKey: websiteKey)
        } else {
            store.removeObject(forKey: websiteKey)
        }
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

    static func validWebsite(_ string: String) -> URL? {
        guard let components = URLComponents(string: string),
              components.scheme == "https",
              let host = components.host, !host.isEmpty,
              components.user == nil, components.password == nil,
              let url = components.url else { return nil }
        return url
    }

    private static var store: UserDefaults {
        UserDefaults(suiteName: "group.org.forescoop.shared") ?? .standard
    }
}
