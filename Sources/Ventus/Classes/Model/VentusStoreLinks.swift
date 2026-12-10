import Foundation

public enum VentusStoreLinks {
    public static let appStore = URL(string: "https://apps.apple.com/app/id6799129931")!
    public static let defaultWebsite = URL(string: "https://ventus.ar")!
    static let websiteKey = "ventusWebsiteURL"

    public static var website: URL {
        store.string(forKey: websiteKey).flatMap(validWebsite) ?? defaultWebsite
    }

    public static func applyRemoteLinks(_ data: Data?) {
        guard let data,
              let links = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }
        if let url = (links["website"] as? String).flatMap(validWebsite) {
            store.set(url.absoluteString, forKey: websiteKey)
        } else {
            store.removeObject(forKey: websiteKey)
        }
    }

    static func validWebsite(_ string: String) -> URL? {
        guard let components = URLComponents(string: string),
              components.scheme == "https",
              let host = components.host, !host.isEmpty,
              components.user == nil, components.password == nil,
              let url = components.url else { return nil }
        return url
    }

    nonisolated(unsafe) static var store: UserDefaults = UserDefaults(suiteName: "group.org.forescoop.shared") ?? .standard
}
