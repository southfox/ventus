#if canImport(WatchConnectivity) && (os(iOS) || os(watchOS))
import Foundation
import WatchConnectivity
#if canImport(WidgetKit)
import WidgetKit
#endif

public final class WatchAccountSync: NSObject, WCSessionDelegate, @unchecked Sendable {
    public static let shared = WatchAccountSync()
    public static let didChangeNotification = Notification.Name("WatchAccountSyncDidChange")

    public func activate() {
        guard WCSession.isSupported() else { return }
        WCSession.default.delegate = self
        WCSession.default.activate()
    }

    public func session(_ session: WCSession, activationDidCompleteWith activationState: WCSessionActivationState, error: Error?) {
        guard activationState == .activated else { return }
#if os(iOS)
        sendSettings()
#else
        apply(session.receivedApplicationContext)
#endif
    }

#if os(iOS)
    public func sendSettings() {
        guard WCSession.isSupported() else { return }
        let session = WCSession.default
        guard session.activationState == .activated, session.isPaired, session.isWatchAppInstalled else { return }
        try? session.updateApplicationContext(Self.context())
    }

    static func context() -> [String: Any] {
        [
            "precipitationMixMode": ForecastPrecipitationPreferences.mixMode.rawValue,
            "selectedModels": WatchForecastSettings.contextValue()
        ]
    }

    public func sessionDidBecomeInactive(_ session: WCSession) {}

    public func sessionDidDeactivate(_ session: WCSession) {
        session.activate()
    }

    public func sessionWatchStateDidChange(_ session: WCSession) {
        sendSettings()
    }
#endif

#if os(watchOS)
    public func session(_ session: WCSession, didReceiveApplicationContext applicationContext: [String: Any]) {
        apply(applicationContext)
    }

    func apply(_ context: [String: Any]) {
        Self.applySettings(context)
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
