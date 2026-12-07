#if canImport(WatchConnectivity) && (os(iOS) || os(watchOS))
import Foundation
import WatchConnectivity
#if canImport(WidgetKit)
import WidgetKit
#endif

public final class WatchAccountSync: NSObject, WCSessionDelegate, @unchecked Sendable {
    public static let shared = WatchAccountSync()
    public static let didChangeNotification = Notification.Name("WatchAccountSyncDidChange")

    private let lock = NSLock()
    private var store: WindguruCredentialStoring?

    private var credentialStore: WindguruCredentialStoring? {
        lock.lock(); defer { lock.unlock() }
        return store
    }

    public func activate(credentialStore: WindguruCredentialStoring) {
        lock.lock()
        store = credentialStore
        lock.unlock()
        guard WCSession.isSupported() else { return }
        WCSession.default.delegate = self
        WCSession.default.activate()
    }

    public func session(_ session: WCSession, activationDidCompleteWith activationState: WCSessionActivationState, error: Error?) {
        guard activationState == .activated else { return }
#if os(iOS)
        sendAccount()
#else
        apply(session.receivedApplicationContext)
#endif
    }

#if os(iOS)
    public func sendAccount() {
        guard WCSession.isSupported(), let credentialStore else { return }
        let session = WCSession.default
        guard session.activationState == .activated, session.isPaired, session.isWatchAppInstalled else { return }
        try? session.updateApplicationContext(Self.context(from: credentialStore))
    }

    static func context(from credentialStore: WindguruCredentialStoring) -> [String: Any] {
        var context: [String: Any] = [
            "precipitationMixMode": ForecastPrecipitationPreferences.mixMode.rawValue,
            "selectedModels": WatchForecastSettings.contextValue()
        ]
        guard let username = credentialStore.activeUsername(), !username.isEmpty,
              let password = credentialStore.password(for: username), !password.isEmpty else {
            context["signedIn"] = false
            return context
        }
        context["signedIn"] = true
        context["username"] = username
        context["password"] = password
        context["isPro"] = credentialStore.activeProUser()
        return context
    }

    public func sessionDidBecomeInactive(_ session: WCSession) {}

    public func sessionDidDeactivate(_ session: WCSession) {
        session.activate()
    }

    public func sessionWatchStateDidChange(_ session: WCSession) {
        sendAccount()
    }
#endif

#if os(watchOS)
    public func session(_ session: WCSession, didReceiveApplicationContext applicationContext: [String: Any]) {
        apply(applicationContext)
    }

    func apply(_ context: [String: Any]) {
        Self.applySettings(context)
        guard let credentialStore, let signedIn = context["signedIn"] as? Bool else { return }
        let previousUsername = credentialStore.activeUsername()
        if signedIn,
           let username = context["username"] as? String, !username.isEmpty,
           let password = context["password"] as? String, !password.isEmpty {
            if let previousUsername, previousUsername != username {
                credentialStore.removePassword(for: previousUsername)
            }
            try? credentialStore.save(password: password, for: username)
            try? credentialStore.saveActiveUsername(username)
            try? credentialStore.saveActiveProUser(context["isPro"] as? Bool ?? false)
        } else {
            if let previousUsername {
                credentialStore.removePassword(for: previousUsername)
            }
            credentialStore.removeActiveUsername()
            credentialStore.removeActiveProUser()
        }
#if canImport(WidgetKit)
        WidgetCenter.shared.reloadAllTimelines()
#endif
        DispatchQueue.main.async {
            NotificationCenter.default.post(name: Self.didChangeNotification, object: nil)
        }
    }
#endif

    static func applySettings(_ context: [String: Any]) {
        if let raw = context["precipitationMixMode"] as? String, PrecipitationMixMode(rawValue: raw) != nil {
            ForecastPrecipitationPreferences.store.set(raw, forKey: ForecastPrecipitationPreferences.mixModeKey)
        }
        WatchForecastSettings.apply(contextValue: context["selectedModels"])
    }
}
#endif
