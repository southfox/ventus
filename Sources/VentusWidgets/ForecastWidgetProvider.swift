//
//  ForecastWidgetProvider.swift
//  Ventus package
//
//  Created by Javier Fuchs on 8/15/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if canImport(WidgetKit) && !os(tvOS)
import Ventus
import SwiftUI
import WidgetKit

public struct ForecastWidgetProvider: TimelineProvider, Sendable {
    private let environment = AppEnvironment()

    public init() {}

    public func placeholder(in context: Context) -> ForecastWidgetEntry { .placeholder }

    public func getSnapshot(in context: Context, completion: @escaping @Sendable (ForecastWidgetEntry) -> Void) {
        Task { completion(await currentEntry()) }
    }

    public func getTimeline(in context: Context, completion: @escaping @Sendable (Timeline<ForecastWidgetEntry>) -> Void) {
        Task {
            let entry = await currentEntry()
            let nextReloadDate = Self.nextHalfHourBoundary(after: .now)
            completion(Timeline(entries: [entry], policy: .after(nextReloadDate)))
        }
    }

    private static func nextHalfHourBoundary(after date: Date) -> Date {
        let calendar = Calendar.current
        let halfHour = calendar.date(bySetting: .minute, value: 30, of: date)
            .flatMap { calendar.date(bySetting: .second, value: 0, of: $0) }
            ?? date
        if halfHour > date {
            return halfHour
        }
        return calendar.date(byAdding: .hour, value: 1, to: halfHour) ?? date.addingTimeInterval(3_600)
    }

    private static let snapshotFreshnessWindow: TimeInterval = 50 * 60

    private func currentEntry() async -> ForecastWidgetEntry {
        if let snapshot = environment.sharedForecastSnapshotStore.load(),
           Date().timeIntervalSince(snapshot.date) < Self.snapshotFreshnessWindow {
            return entry(from: snapshot)
        }
        if let liveEntry = await fetchLiveEntry() {
            return liveEntry
        }
        if let snapshot = environment.sharedForecastSnapshotStore.load() {
            return entry(from: snapshot)
        }
        return .needsUpdate
    }

    private func fetchLiveEntry() async -> ForecastWidgetEntry? {
        let spotID = environment.selectedSpotStore.load()
        let username = environment.windguruCredentialStore.activeUsername()
        let isProUser = environment.windguruCredentialStore.activeProUser()
        let password = username.flatMap(environment.windguruCredentialStore.password(for:))
        let savedLocationName = environment.savedMapLocationStore.load().first(where: { $0.spotID == spotID })?.name

        let selectedCoordinate = environment.selectedSpotStore.selectedCoordinate
        let modelIDs = environment.selectedModelIDs(forSpot: spotID, coordinate: selectedCoordinate)
        if let location = selectedCoordinate.map(OpenMeteoSpotLoader.location(for:))
            ?? OpenMeteoSpotLoader.location(forSpotID: spotID, savedLocations: environment.savedMapLocationStore.load()) {
            let name = selectedCoordinate?.locationName ?? savedLocationName
            return await withTimeout(seconds: 12) {
                guard let forecast = await OpenMeteoSpotLoader.forecast(at: location, modelIDs: modelIDs) else { return nil }
                return self.entry(from: forecast, coordinateLocationName: name)
            }
        }
        let accountUsername = isProUser ? username : nil
        let accountPassword = isProUser ? password : nil

        return await withTimeout(seconds: 12) {
            let service = ForecastWindguruService()
            guard let forecast = await WidgetForecastLoader.forecast(modelIDs: modelIDs, load: { modelID in
                try? await service.bestForecast(
                    bySpotId: spotID,
                    model: modelID,
                    username: accountUsername,
                    password: accountPassword
                )
            }) else { return nil }
            return self.entry(from: forecast, coordinateLocationName: savedLocationName)
        }
    }

    private func withTimeout<T: Sendable>(seconds: TimeInterval, operation: @escaping @Sendable () async -> T?) async -> T? {
        await withTaskGroup(of: T?.self) { group in
            group.addTask { await operation() }
            group.addTask {
                try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
                return nil
            }
            let result = await group.next() ?? nil
            group.cancelAll()
            return result ?? nil
        }
    }

    private func entry(from forecast: SpotForecast, coordinateLocationName: String?) -> ForecastWidgetEntry {
        ForecastWidgetEntryBuilder.entry(from: forecast, coordinateLocationName: coordinateLocationName, environment: environment)
    }

    private func entry(from snapshot: SharedForecastSnapshot) -> ForecastWidgetEntry {
        ForecastWidgetEntryBuilder.entry(from: snapshot)
    }
}

#if DEBUG
#Preview("Provider result") {
    ForecastWidgetView(entry: .placeholder, theme: .system)
        .frame(width: 320, height: 150)
        .padding()
        .background(.blue.gradient)
}
#endif
#endif
