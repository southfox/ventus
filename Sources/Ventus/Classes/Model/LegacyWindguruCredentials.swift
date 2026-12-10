import Foundation
import Security

enum LegacyWindguruCredentials {
    static let doneKey = "ventus.windguruCredentialsRemoved.v1"
    static let service = "Forescoop.Windguru"
    static let debugPrefix = "Forescoop.Windguru.Debug."

    @discardableResult
    static func removeAll(defaults: UserDefaults = .standard) -> Bool {
        guard !defaults.bool(forKey: doneKey) else { return false }
        let query: [String: Any] = [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service]
        let status = SecItemDelete(query as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else { return false }
        for key in defaults.dictionaryRepresentation().keys where key.hasPrefix(debugPrefix) {
            defaults.removeObject(forKey: key)
        }
        defaults.set(true, forKey: doneKey)
        return true
    }
}
