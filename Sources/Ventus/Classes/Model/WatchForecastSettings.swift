import Foundation

public enum WatchForecastSettings {
    static let selectionsKey = "watchSelectedModelsBySpot"
    static let selectionLimit = 30
    nonisolated(unsafe) public static var store: UserDefaults = ForecastPrecipitationPreferences.store

    public static func selectedModelIDs(forSpot spotID: String) -> [String] {
        selections().first { $0.spotID == spotID }?.modelIDs ?? []
    }

    @discardableResult
    public static func remember(_ modelIDs: [String], forSpot spotID: String) -> Bool {
        var entries = selections()
        if entries.first?.spotID == spotID, entries.first?.modelIDs == modelIDs { return false }
        entries.removeAll { $0.spotID == spotID }
        entries.insert((spotID, modelIDs), at: 0)
        save(Array(entries.prefix(selectionLimit)))
        return true
    }

    public static func clear() {
        store.removeObject(forKey: selectionsKey)
    }

    static func contextValue() -> [[String: Any]] {
        selections().map { ["spot": $0.spotID, "models": $0.modelIDs] }
    }

    static func apply(contextValue: Any?) {
        guard let raw = contextValue as? [[String: Any]] else { return }
        save(raw.compactMap { entry in
            guard let spot = entry["spot"] as? String, let models = entry["models"] as? [String] else { return nil }
            return (spot, models)
        })
    }

    private static func selections() -> [(spotID: String, modelIDs: [String])] {
        let raw = store.array(forKey: selectionsKey) as? [[String: Any]] ?? []
        return raw.compactMap { entry in
            guard let spot = entry["spot"] as? String, let models = entry["models"] as? [String] else { return nil }
            return (spot, models)
        }
    }

    private static func save(_ entries: [(spotID: String, modelIDs: [String])]) {
        store.set(entries.map { ["spot": $0.spotID, "models": $0.modelIDs] }, forKey: selectionsKey)
    }
}
