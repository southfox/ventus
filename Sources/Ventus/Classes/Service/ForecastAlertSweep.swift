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

        let username = environment.windguruCredentialStore.activeUsername()
        let isProUser = environment.windguruCredentialStore.activeProUser()
        let password = username.flatMap(environment.windguruCredentialStore.password(for:))
        let service = ForecastWindguruService()

        let savedLocations = environment.savedMapLocationStore.load()
        let alertsBySpot = Dictionary(grouping: alerts, by: \.spotID)
        for (spotID, spotAlerts) in alertsBySpot {
            let modelIDs = Set(spotAlerts.flatMap(\.modelIDs))
            if let location = OpenMeteoSpotLoader.location(forSpotID: spotID, savedLocations: savedLocations) {
                let requested = modelIDs.isEmpty ? [] : modelIDs.sorted()
                if let forecast = await OpenMeteoSpotLoader.forecast(at: location, modelIDs: requested) {
                    environment.severeWeatherNotifier.evaluateCustomAlerts(forecast)
                }
                continue
            }
            let requestedModelIDs: [String?] = modelIDs.isEmpty ? [nil] : modelIDs.map { $0 }
            for modelID in requestedModelIDs {
                guard let forecast = await fetchForecast(
                    service: service,
                    spotID: spotID,
                    modelID: modelID,
                    isProUser: isProUser,
                    username: username,
                    password: password
                ) else { continue }
                environment.severeWeatherNotifier.evaluateCustomAlerts(forecast)
            }
        }
    }

    @MainActor
    private static func fetchForecast(
        service: ForecastWindguruProtocol,
        spotID: String,
        modelID: String?,
        isProUser: Bool,
        username: String?,
        password: String?
    ) async -> SpotForecast? {
        do {
            return try await service.bestForecast(
                bySpotId: spotID,
                model: modelID,
                username: isProUser ? username : nil,
                password: isProUser ? password : nil
            )
        } catch {
            return nil
        }
    }
}
