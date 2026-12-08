import Foundation
import SwiftData
import SwiftUI

public final class AppEnvironment: Sendable {
    public let analytics: AnalyticsLogging
    public let savedMapLocationStore: SavedMapLocationStoring
    public let selectedSpotStore: SelectedWindguruSpotStoring
    public let gridHourStepStore: GridHourStepStoring
    public let weatherBackgroundStyleStore: WeatherBackgroundStyleStoring
    public let forecastViewModeStore: ForecastViewModeStoring
    public let forecastAlertStore: ForecastAlertStoring
    public let forecastSevereWeatherNotificationsStore: ForecastSevereWeatherNotificationsStoring
    public let appLanguageStore: AppLanguageStoring
#if os(watchOS)
    let watchLocationStore: WatchLocationStoring
#endif
    public let appAppearanceModeStore: AppAppearanceModeStoring
    public let preferredReadingSizeStore: PreferredReadingSizeStoring
    public let ventusThemeStore: VentusThemeStoring
    public let ventusForecastUnitStore: VentusForecastUnitStoring
    public let sharedForecastSnapshotStore: SharedForecastSnapshotStoring
    let forecastCacheStore: ForecastCacheStoring
    public let windguruCredentialStore: WindguruCredentialStoring
    let severeWeatherNotifier: ForecastSevereWeatherNotifier
    let fineTuneStore: WindguruFineTuneStore?

    /// An inert environment for previews and tests uses in-memory SwiftData
    /// containers, an ephemeral (not `.standard`) UserDefaults suite, a
    /// no-op analytics logger, and no-op Keychain/file stores so nothing
    /// touches a real device resource just because a preview rendered.
    ///
    /// Uses a no-op analytics logger by default so package consumers and
    /// Xcode previews do not need Firebase linked merely to construct UI.
    /// The platform apps inject `VentusFirebase` at launch.
    public init(analytics: AnalyticsLogging = NoOpAnalyticsLogger()) {
        let persistence = VentusPersistenceController()
        if !persistence.recoveryErrors.isEmpty {
            analytics.configure()
        }
        for error in persistence.recoveryErrors {
            analytics.log("SwiftData store reset after open failure")
            analytics.recordError(error)
        }
        let preferenceStore = VentusPreferenceStore(container: persistence.mapLocationsContainer)
        let selectedSpotStore = SelectedWindguruSpotStore(container: persistence.mapLocationsContainer)
        let forecastAlertStore = ForecastAlertStore(container: persistence.alertsContainer)
        let forecastSevereWeatherNotificationsStore = ForecastSevereWeatherNotificationsStore(preferenceStore: preferenceStore)
        let fineTuneStore = WindguruFineTuneStore(container: persistence.mapLocationsContainer)
        fineTuneStore.activate()
        self.fineTuneStore = fineTuneStore

        self.analytics = analytics
        self.selectedSpotStore = selectedSpotStore
        self.savedMapLocationStore = SavedMapLocationStore(container: persistence.mapLocationsContainer, selectedSpotStore: selectedSpotStore)
        self.gridHourStepStore = GridHourStepStore(container: persistence.mapLocationsContainer)
        self.weatherBackgroundStyleStore = WeatherBackgroundStyleStore(container: persistence.mapLocationsContainer)
        self.forecastViewModeStore = ForecastViewModeStore(container: persistence.mapLocationsContainer)
        self.forecastAlertStore = forecastAlertStore
        self.forecastSevereWeatherNotificationsStore = forecastSevereWeatherNotificationsStore
        self.severeWeatherNotifier = ForecastSevereWeatherNotifier(
            notificationsStore: forecastSevereWeatherNotificationsStore,
            alertStore: forecastAlertStore
        )
        self.appLanguageStore = AppLanguageStore(defaults: .standard)
#if os(watchOS)
        self.watchLocationStore = WatchLocationStore(defaults: .standard)
#endif
        let groupDefaults = UserDefaults(suiteName: "group.org.forescoop.shared") ?? .standard
        self.appAppearanceModeStore = AppAppearanceModeStore(defaults: .standard)
        self.preferredReadingSizeStore = PreferredReadingSizeStore(container: persistence.mapLocationsContainer)
        self.ventusThemeStore = VentusThemeStore(defaults: groupDefaults)
        self.ventusForecastUnitStore = VentusForecastUnitStore(defaults: groupDefaults)
        self.sharedForecastSnapshotStore = SharedForecastSnapshotStore()
        self.forecastCacheStore = ForecastCacheStore(container: persistence.mapLocationsContainer)
        self.windguruCredentialStore = WindguruCredentialStore()
    }

    init(preview: Void) {
        let persistence = VentusPersistenceController(inMemory: true)
        let preferenceStore = VentusPreferenceStore(container: persistence.mapLocationsContainer)
        let selectedSpotStore = SelectedWindguruSpotStore(container: persistence.mapLocationsContainer)
        let forecastAlertStore = ForecastAlertStore(container: persistence.alertsContainer)
        let forecastSevereWeatherNotificationsStore = ForecastSevereWeatherNotificationsStore(preferenceStore: preferenceStore)
        let ephemeralDefaults = UserDefaults(suiteName: "org.forescoop.preview.\(UUID().uuidString)") ?? .standard

        self.analytics = NoOpAnalyticsLogger()
        self.selectedSpotStore = selectedSpotStore
        self.savedMapLocationStore = SavedMapLocationStore(container: persistence.mapLocationsContainer, selectedSpotStore: selectedSpotStore)
        self.gridHourStepStore = GridHourStepStore(container: persistence.mapLocationsContainer)
        self.weatherBackgroundStyleStore = WeatherBackgroundStyleStore(container: persistence.mapLocationsContainer)
        self.forecastViewModeStore = ForecastViewModeStore(container: persistence.mapLocationsContainer)
        self.forecastAlertStore = forecastAlertStore
        self.forecastSevereWeatherNotificationsStore = forecastSevereWeatherNotificationsStore
        self.severeWeatherNotifier = ForecastSevereWeatherNotifier(
            notificationsStore: forecastSevereWeatherNotificationsStore,
            alertStore: forecastAlertStore
        )
        self.appLanguageStore = AppLanguageStore(defaults: ephemeralDefaults)
#if os(watchOS)
        self.watchLocationStore = WatchLocationStore(defaults: ephemeralDefaults)
#endif
        self.appAppearanceModeStore = AppAppearanceModeStore(defaults: ephemeralDefaults)
        self.preferredReadingSizeStore = PreferredReadingSizeStore(container: persistence.mapLocationsContainer)
        self.ventusThemeStore = VentusThemeStore(defaults: ephemeralDefaults)
        self.ventusForecastUnitStore = VentusForecastUnitStore(defaults: ephemeralDefaults)
        self.sharedForecastSnapshotStore = NoOpSharedForecastSnapshotStore()
        self.forecastCacheStore = ForecastCacheStore(container: persistence.mapLocationsContainer)
        self.windguruCredentialStore = NoOpWindguruCredentialStore()
        self.fineTuneStore = nil
    }

    public func syncRemoteConfig() {
        guard let provider = analytics as? RemoteConfigProviding else { return }
        let fineTuneStore = fineTuneStore
        Task.detached(priority: .utility) {
            if let fineTuneStore {
                fineTuneStore.applyRemote(await provider.fetchValue(forKey: "windguru_fine_tune"))
            }
            VentusStoreLinks.applyRemoteLinks(await provider.fetchValue(forKey: "links"))
        }
    }

    public static var preview: AppEnvironment { AppEnvironment(preview: ()) }
}

private final class NoOpSharedForecastSnapshotStore: SharedForecastSnapshotStoring {
    func save(_ snapshot: SharedForecastSnapshot) {}
    func load() -> SharedForecastSnapshot? { nil }
    func clear() {}
}

private final class NoOpWindguruCredentialStore: WindguruCredentialStoring {
    func activeUsername() -> String? { nil }
    func saveActiveUsername(_ username: String) throws {}
    func removeActiveUsername() {}
    func activeProUser() -> Bool { false }
    func saveActiveProUser(_ isProUser: Bool) throws {}
    func removeActiveProUser() {}
    func password(for username: String) -> String? { nil }
    func save(password: String, for username: String) throws {}
    func removePassword(for username: String) {}
}

private struct AppEnvironmentKey: EnvironmentKey {
    static let defaultValue = AppEnvironment.preview
}

public extension EnvironmentValues {
    var appEnvironment: AppEnvironment {
        get { self[AppEnvironmentKey.self] }
        set { self[AppEnvironmentKey.self] = newValue }
    }
}
