//
//  ForecastAlertSweep.swift
//  Ventus
//

import Foundation

public enum ForecastAlertSweep {
    @MainActor
    public static func run() async {
        guard FeatureFlags.forecastAlerts else { return }
        let environment = AppEnvironment()
        guard environment.forecastSevereWeatherNotificationsStore.load() else { return }
        let alerts = environment.forecastAlertStore.load().filter { $0.isActive && $0.pushNotificationEnabled }
        guard !alerts.isEmpty else { return }

        let savedLocations = environment.savedMapLocationStore.load()
        let alertsBySpot = Dictionary(grouping: alerts, by: \.spotID)
        for (spotID, spotAlerts) in alertsBySpot {
            guard let location = OpenMeteoSpotLoader.location(forSpotID: spotID, savedLocations: savedLocations) else { continue }
            for group in await OpenMeteoSpotLoader.alertForecasts(for: spotAlerts, at: location) {
                environment.severeWeatherNotifier.evaluateCustomAlerts(group.forecast, alertIDs: group.alertIDs)
            }
        }
    }
}
