#if !os(watchOS)
import Combine
import CoreLocation
import Foundation

@MainActor
public final class ForecastDashboardViewModel: ObservableObject {
    @Published public private(set) var userProfile: User?
    @Published var forecast: SpotForecast?
    @Published var coordinateLocationName: String?
    @Published var lastUpdatedAt: Date?
    @Published var errorMessage: String?
    @Published var isLoading = false
    @Published var selectedHour: String?
    @Published var selectedModelIDs = [String]()
    @Published var usableModelIDs = [String]()
    @Published var displayedForecastSpotID: String?
    @Published var modelIDsBySpot = [String: [String]]()
    @Published var selectedModelIDsBySpot = [String: [String]]()
    @Published var modelNamesByID = [String: String]()
    @Published var displayedModelForecasts = [SpotForecast]()
    @Published var severeWeatherAlert: ForecastSevereWeatherAlert?
    @Published var savedMapLocations: [SavedMapLocation]
    @Published var temperatureUnit: TemperatureUnit {
        didSet {
            persistWidgetUnits()
            if oldValue != temperatureUnit { analytics.log(.unitChanged(kind: "temperature", value: temperatureUnit.rawValue)) }
        }
    }
    @Published var windSpeedUnit: WindSpeedUnit {
        didSet {
            persistWidgetUnits()
            if oldValue != windSpeedUnit { analytics.log(.unitChanged(kind: "wind_speed", value: windSpeedUnit.rawValue)) }
        }
    }
    @Published var waveHeightUnit: WaveHeightUnit {
        didSet {
            persistWidgetUnits()
            if oldValue != waveHeightUnit { analytics.log(.unitChanged(kind: "wave_height", value: waveHeightUnit.rawValue)) }
        }
    }
    @Published var pressureUnit: PressureUnit {
        didSet {
            persistWidgetUnits()
            if oldValue != pressureUnit { analytics.log(.unitChanged(kind: "pressure", value: pressureUnit.rawValue)) }
        }
    }
    @Published var precipitationUnit: PrecipitationUnit {
        didSet {
            persistWidgetUnits()
            if oldValue != precipitationUnit { analytics.log(.unitChanged(kind: "precipitation", value: precipitationUnit.rawValue)) }
        }
    }
    @Published var freezingLevelUnit: FreezingLevelUnit {
        didSet {
            persistWidgetUnits()
            if oldValue != freezingLevelUnit { analytics.log(.unitChanged(kind: "freezing_level", value: freezingLevelUnit.rawValue)) }
        }
    }

    private let analytics: AnalyticsLogging
    private let savedMapLocationStore: SavedMapLocationStoring
    private let ventusForecastUnitStore: VentusForecastUnitStoring
    private let sharedForecastSnapshotStore: SharedForecastSnapshotStoring
    private let forecastCacheStore: ForecastCacheStoring
    private var recentForecasts = RecentForecastCache<RecentForecast>()
    private var loadGeneration = 0

    struct RecentForecast {
        let forecast: SpotForecast
        let modelForecasts: [SpotForecast]
        let availableModelIDs: [String]
        let selectedModelIDs: [String]
        let coordinateLocationName: String?
    }
    private let gridHourStepStore: GridHourStepStoring
    private let severeWeatherNotifier: ForecastSevereWeatherNotifier
    private let profileLoader: @MainActor (String, String) async throws -> User?
    private let preferencesProvider: any ForecastPreferencesProviding
    private let forecastLoader: @MainActor (String, String?) async throws -> SpotForecast?
    private let proSpotForecastLoader: @MainActor (String, String?, String, String) async throws -> SpotForecast?
    private let coordinateForecastLoader: @MainActor (Double, Double, String?, String, String) async throws -> WSpotForecast?
    private let spotInfoLoader: @MainActor (String) async throws -> SpotInfo?
    private let coordinateModelLoader: @MainActor (Double, Double) async throws -> [String]
    private let modelInfoLoader: @MainActor () async throws -> Models?
    private let forecastProvider: any ForecastProviding

    public var deviceUnitPreferences: ForecastUnitPreferences {
        preferencesProvider.forecastUnitPreferences
    }

    public init(
        forecastService: ForecastWindguruProtocol = ForecastWindguruService(),
        forecastProvider: any ForecastProviding = OpenMeteoForecastService(),
        preferencesProvider: any ForecastPreferencesProviding = DeviceForecastPreferenceProvider(),
        environment: AppEnvironment
    ) {
        self.forecastProvider = forecastProvider
        self.analytics = environment.analytics
        self.savedMapLocationStore = environment.savedMapLocationStore
        self.ventusForecastUnitStore = environment.ventusForecastUnitStore
        self.sharedForecastSnapshotStore = environment.sharedForecastSnapshotStore
        self.forecastCacheStore = environment.forecastCacheStore
        self.gridHourStepStore = environment.gridHourStepStore
        self.severeWeatherNotifier = environment.severeWeatherNotifier
        self.preferencesProvider = preferencesProvider
        SpotCoordinateMigration.run(
            locations: environment.savedMapLocationStore,
            cache: environment.forecastCacheStore,
            snapshots: environment.sharedForecastSnapshotStore
        )
        savedMapLocations = environment.savedMapLocationStore.load()
        let unitPreferences = environment.ventusForecastUnitStore.load(fallback: preferencesProvider.forecastUnitPreferences)
        temperatureUnit = unitPreferences.temperatureUnit
        windSpeedUnit = unitPreferences.windSpeedUnit
        waveHeightUnit = unitPreferences.waveHeightUnit
        pressureUnit = unitPreferences.pressureUnit
        precipitationUnit = unitPreferences.precipitationUnit
        freezingLevelUnit = unitPreferences.freezingLevelUnit
        profileLoader = { try await forecastService.login(withUsername: $0, password: $1) }
        forecastLoader = { try await forecastService.bestForecast(bySpotId: $0, model: $1) }
        proSpotForecastLoader = { spotID, modelID, username, password in
            guard let forecast = try await forecastService.wforecast(
                bySpotId: spotID,
                model: modelID,
                username: username,
                password: password
            ) else { return nil }
            return try SpotForecast.from(coordinateForecast: forecast)
        }
        coordinateForecastLoader = {
            try await forecastService.wforecast(byLatitude: $0, longitude: $1, model: $2, username: $3, password: $4)
        }
        spotInfoLoader = { try await forecastService.spotInfo(bySpotId: $0) }
        coordinateModelLoader = { latitude, longitude in
            let response = try await forecastService.models(bylat: String(latitude), lon: String(longitude))
            guard let response,
                  let data = response.data(using: .utf8),
                  let identifiers = try? JSONSerialization.jsonObject(with: data) as? [Int] else {
                return []
            }
            return identifiers.map(String.init)
        }
        modelInfoLoader = { try await forecastService.modelInfo(onlyModelId: nil) }
        precipitationPreferenceObserver = NotificationCenter.default
            .publisher(for: ForecastPrecipitationPreferences.didChange)
            .receive(on: RunLoop.main)
            .sink { [weak self] _ in self?.reblendDisplayedForecast() }
    }

    private var precipitationPreferenceObserver: AnyCancellable?

    static func restoredForecast(
        _ forecast: SpotForecast,
        modelForecasts: [SpotForecast],
        precipitationMode: PrecipitationMixMode = ForecastPrecipitationPreferences.mixMode
    ) -> SpotForecast {
        guard modelForecasts.count > 1,
              let blended = try? SpotForecast.blended(modelForecasts, precipitationMode: precipitationMode) else {
            return forecast
        }
        return blended
    }

    func reblendDisplayedForecast() {
        guard displayedModelForecasts.count > 1,
              let blended = try? SpotForecast.blended(displayedModelForecasts) else { return }
        forecast = blended
        persistWidgetSnapshot()
    }

    public func loadUserProfile(username: String, password: String) async -> User? {
        guard !username.isEmpty else { return nil }
        analytics.log(.loginAttempted)
        do {
            let profile = try await profileLoader(username, password)
            if profile != nil {
                analytics.log(.loginSucceeded)
            } else {
                analytics.log(.loginFailed(reason: "empty response"))
            }
            return profile
        } catch {
            analytics.log(.loginFailed(reason: "\(error)"))
            analytics.recordError(error)
            return nil
        }
    }

    public func applyUserProfile(_ profile: User) {
        userProfile = profile
        // A Windguru profile is useful as a first-run default, but it must not
        // replace a unit choice the user has already made in Ventus.
        guard !ventusForecastUnitStore.hasStoredPreferences() else { return }
        if let unit = WindSpeedUnit(windguruPreference: profile.windUnits) {
            windSpeedUnit = unit
        }
        if let unit = TemperatureUnit(windguruPreference: profile.temperatureUnits) {
            temperatureUnit = unit
        }
        if let unit = WaveHeightUnit(windguruPreference: profile.waveUnits) {
            waveHeightUnit = unit
        }
    }

    public func applyDeviceUnitPreferences() {
        let preferences = preferencesProvider.forecastUnitPreferences
        temperatureUnit = preferences.temperatureUnit
        windSpeedUnit = preferences.windSpeedUnit
        waveHeightUnit = preferences.waveHeightUnit
        pressureUnit = preferences.pressureUnit
        precipitationUnit = preferences.precipitationUnit
        freezingLevelUnit = preferences.freezingLevelUnit
    }

    public func applyPersistedUnitPreferences() {
        let preferences = ventusForecastUnitStore.load(fallback: preferencesProvider.forecastUnitPreferences)
        temperatureUnit = preferences.temperatureUnit
        windSpeedUnit = preferences.windSpeedUnit
        waveHeightUnit = preferences.waveHeightUnit
        pressureUnit = preferences.pressureUnit
        precipitationUnit = preferences.precipitationUnit
        freezingLevelUnit = preferences.freezingLevelUnit
    }

    private func persistWidgetUnits() {
        ventusForecastUnitStore.save(
            ForecastUnitPreferences(
                temperatureUnit: temperatureUnit,
                windSpeedUnit: windSpeedUnit,
                waveHeightUnit: waveHeightUnit,
                pressureUnit: pressureUnit,
                precipitationUnit: precipitationUnit,
                freezingLevelUnit: freezingLevelUnit
            )
        )
        persistWidgetSnapshot()
    }

    private func persistWidgetSnapshot(savingForecastCache: Bool = false) {
        guard let forecast else { return }
        if savingForecastCache {
            forecastCacheStore.save(forecast, coordinateLocationName: coordinateLocationName)
            lastUpdatedAt = .now
        }
        let preferences = ForecastUnitPreferences(
            temperatureUnit: temperatureUnit,
            windSpeedUnit: windSpeedUnit,
            waveHeightUnit: waveHeightUnit,
            pressureUnit: pressureUnit,
            precipitationUnit: precipitationUnit,
            freezingLevelUnit: freezingLevelUnit
        )
        sharedForecastSnapshotStore.save(.make(from: forecast, units: preferences, gridHourStepStore: gridHourStepStore, coordinateLocationName: coordinateLocationName))
    }

    /// Restores the complete, last-successful forecast before networking starts.
    /// The caller immediately renders its selected layout using this data.
    @discardableResult
    func restoreCachedForecast() -> Bool {
        guard forecast == nil,
              let cached = forecastCacheStore.load(),
              Calendar.autoupdatingCurrent.isDateInToday(cached.savedAt) else {
            return false
        }
        let key: String? = if let spotID = cached.forecast.identifier {
            RecentForecastCache<RecentForecast>.spotKey(spotID)
        } else if let coordinate = cached.forecast.location?.coordinate {
            RecentForecastCache<RecentForecast>.coordinateKey(latitude: coordinate.latitude, longitude: coordinate.longitude)
        } else {
            nil
        }
        let stored = key.flatMap { forecastCacheStore.loadRecent(for: $0) }
        let modelIDs = stored?.availableModelIDs.filter { $0 != SpotForecast.blendedModelID }
            ?? cached.forecast.forecasts.compactMap(\.model).filter { $0 != SpotForecast.blendedModelID }
        let selectedIDs = stored?.selectedModelIDs.filter { modelIDs.contains($0) } ?? modelIDs
        let recent = RecentForecast(
            forecast: cached.forecast,
            modelForecasts: stored?.modelForecasts.isEmpty == false ? stored!.modelForecasts : [cached.forecast],
            availableModelIDs: modelIDs,
            selectedModelIDs: selectedIDs,
            coordinateLocationName: cached.coordinateLocationName
        )
        applyRecentForecast(.init(value: recent, fetchedAt: cached.savedAt), spotID: cached.forecast.identifier)
        if let key {
            recentForecasts.store(recent, for: key, fetchedAt: cached.savedAt)
        }
        return true
    }

    public func clearUserProfile() {
        userProfile = nil
    }

    public func beginForecastLoad() {
        isLoading = true
        errorMessage = nil
    }

    /// The surrounding view owns the task, while the view model owns the
    /// visible loading state. Cancelling makes the cached forecast interactive
    /// again immediately; URLSession observes the task cancellation too.
    public func cancelForecastLoad() {
        isLoading = false
        errorMessage = nil
    }

    public func finishForecastLoad() {
        isLoading = false
    }

    public func showNoInternetConnection() {
        isLoading = false
        errorMessage = "No internet connection.".localized
    }

    func resetSessionForecastState() {
        selectedModelIDs = []
        usableModelIDs = []
        displayedForecastSpotID = nil
        modelIDsBySpot = [:]
        selectedModelIDsBySpot = [:]
        modelNamesByID = [:]
        displayedModelForecasts = []
        userProfile = nil
        selectedHour = nil
        forecast = nil
        coordinateLocationName = nil
        errorMessage = nil
        severeWeatherAlert = nil
        recentForecasts.removeAll()
        forecastCacheStore.clearRecent()
    }

    private enum RecentLookup {
        case fresh
        case stale
        case missing
    }

    private func showRecentForecast(for key: String, spotID: String?, now: Date = .now) -> RecentLookup {
        if let entry = recentForecasts.fresh(for: key, now: now) {
            applyRecentForecast(entry, spotID: spotID)
            return .fresh
        }
        guard let stored = forecastCacheStore.loadRecent(for: key) else { return .missing }
        let age = now.timeIntervalSince(stored.fetchedAt)
        guard age >= 0, age < ForecastFreshness.storedMaxAge else { return .missing }
        let recent = RecentForecast(
            forecast: stored.forecast,
            modelForecasts: stored.modelForecasts,
            availableModelIDs: stored.availableModelIDs,
            selectedModelIDs: stored.selectedModelIDs,
            coordinateLocationName: stored.coordinateLocationName
        )
        applyRecentForecast(.init(value: recent, fetchedAt: stored.fetchedAt), spotID: spotID)
        guard age < ForecastFreshness.maxAge else { return .stale }
        recentForecasts.store(recent, for: key, fetchedAt: stored.fetchedAt)
        return .fresh
    }

    private func rememberRecentForecast(_ recent: RecentForecast, for key: String, fetchedAt: Date = .now) {
        recentForecasts.store(recent, for: key, fetchedAt: fetchedAt)
        forecastCacheStore.saveRecent(StoredRecentForecast(
            forecast: recent.forecast,
            modelForecasts: recent.modelForecasts,
            availableModelIDs: recent.availableModelIDs,
            selectedModelIDs: recent.selectedModelIDs,
            coordinateLocationName: recent.coordinateLocationName,
            fetchedAt: fetchedAt
        ), for: key)
        forecastCacheStore.pruneRecent(
            keeping: ForecastFreshness.storedLimit,
            maxAge: ForecastFreshness.storedMaxAge,
            now: fetchedAt
        )
        if key.hasPrefix("spot:"), WatchForecastSettings.remember(recent.selectedModelIDs, forSpot: String(key.dropFirst(5))) {
#if os(iOS) && canImport(WatchConnectivity)
            WatchAccountSync.shared.sendAccount()
#endif
        }
    }

    private func applyRecentForecast(_ entry: RecentForecastCache<RecentForecast>.Entry, spotID: String?) {
        let recent = entry.value
        let restored = Self.restoredForecast(recent.forecast, modelForecasts: recent.modelForecasts)
        forecast = restored
        displayedModelForecasts = recent.modelForecasts
        coordinateLocationName = recent.coordinateLocationName
        displayedForecastSpotID = spotID
        if let spotID {
            modelIDsBySpot[spotID] = recent.availableModelIDs
            selectedModelIDsBySpot[spotID] = recent.selectedModelIDs
        }
        usableModelIDs = recent.availableModelIDs
        selectedModelIDs = recent.selectedModelIDs
        selectedHour = closestHour(to: Date(), in: restored)
        severeWeatherAlert = severeWeatherNotifier.evaluate(restored)
        errorMessage = nil
        lastUpdatedAt = entry.fetchedAt
        persistWidgetSnapshot()
    }

    func clearPersistedSessionData() {
        savedMapLocations = savedMapLocationStore.clearSessionData()
    }

    func usePreviewForecast(_ forecast: SpotForecast, spotID: String, modelForecasts: [SpotForecast] = []) {
        let sources = modelForecasts.isEmpty ? [forecast] : modelForecasts
        self.forecast = (try? SpotForecast.blended(sources)) ?? forecast
        coordinateLocationName = nil
        errorMessage = nil
        isLoading = false
        displayedForecastSpotID = spotID

        let modelIDs = sources.compactMap(\.model)
        displayedModelForecasts = sources
        usableModelIDs = modelIDs
        selectedModelIDs = modelIDs
        modelIDsBySpot[spotID] = modelIDs
        selectedModelIDsBySpot[spotID] = modelIDs
        selectedHour = closestHour(to: Date(), in: forecast)
    }

    func loadModelNames(for modelIDs: [String]) async {
        for modelID in modelIDs where modelNamesByID[modelID] == nil {
            if let model = OpenMeteoModel.model(id: modelID) {
                modelNamesByID[modelID] = model.name
            }
        }
        let missingModelIDs = modelIDs.filter { modelNamesByID[$0] == nil }
        guard !missingModelIDs.isEmpty,
              let models = try? await modelInfoLoader() else { return }

        let names = models.sorted.reduce(into: [String: String]()) { names, model in
            let identifier = String(model.identifier)
            guard modelIDs.contains(identifier) else { return }
            names[identifier] = model.oficinalName ?? model.shortName ?? "Model \(identifier)"
        }
        modelNamesByID.merge(names) { _, newValue in newValue }
    }

    @discardableResult
    func loadForecast(
        spotID: String,
        modelIDs: [String]? = nil,
        isChangingSpot: Bool,
        persistSelection: Bool,
        forceRefresh: Bool = false,
        account: WindguruAccount
    ) async -> Bool {
        let recentKey = RecentForecastCache<RecentForecast>.spotKey(spotID)
        if !forceRefresh, persistSelection, modelIDs?.isEmpty != false,
           showRecentForecast(for: recentKey, spotID: spotID) == .fresh {
            return true
        }
        coordinateLocationName = savedMapLocations.first(where: { $0.spotID == spotID })?.name
        loadGeneration += 1
        let generation = loadGeneration
        isLoading = true
        errorMessage = nil
        defer {
            if generation == loadGeneration {
                isLoading = false
            }
        }

        do {
            if isChangingSpot, persistSelection {
                selectedModelIDs = []
                usableModelIDs = []
            }
            let configuredModelIDs = modelIDs ?? (isChangingSpot ? [] : selectedModelIDs)
            let isDiscoveringSpotModels = configuredModelIDs.isEmpty
            let requestedModelIDs: [String]
            var validForecasts = [SpotForecast]()
            let openMeteoLocation = OpenMeteoSpotLoader.location(forSpotID: spotID, savedLocations: savedMapLocations)
            if let openMeteoLocation {
                let knownModelIDs = configuredModelIDs.filter { OpenMeteoModel.model(id: $0) != nil }
                requestedModelIDs = knownModelIDs.isEmpty ? OpenMeteoModel.defaultModels : knownModelIDs
                validForecasts = try await forecastProvider.modelForecasts(at: openMeteoLocation, modelIDs: requestedModelIDs)
                    .filter { !$0.availableForecastHours.isEmpty }
                try Task.checkCancellation()
                guard let first = validForecasts.first else { throw CustomError.notMappeable }
                forecast = validForecasts.count == 1 ? first : try SpotForecast.blended(validForecasts)
            } else {
                if configuredModelIDs.isEmpty {
                    let spotInfo = try await spotInfoLoader(spotID)
                    let spotModelIDs = spotInfo?.currentModels.map(String.init) ?? []
                    if account.isProUser,
                       account.isAuthenticated,
                       let coordinate = spotInfo?.location?.coordinate {
                        let coordinateModelIDs = (try? await loadModelIDs(
                            latitude: coordinate.latitude,
                            longitude: coordinate.longitude
                        )) ?? []
                        requestedModelIDs = orderedUnique(coordinateModelIDs + spotModelIDs)
                    } else {
                        requestedModelIDs = spotModelIDs
                    }
                } else {
                    requestedModelIDs = configuredModelIDs
                }

                let selectedForecastLoader: @MainActor (String?) async throws -> SpotForecast?
                if account.isProUser,
                   account.isAuthenticated,
                   let password = account.password,
                   !account.username.isEmpty {
                    selectedForecastLoader = { modelID in
                        // A stored PRO flag can temporarily be stale (for example,
                        // after reconnecting before the profile has been refreshed).
                        // A permission response from wforecast must not block the
                        // normal spot forecast that is still available publicly.
                        do {
                            if let proForecast = try await self.proSpotForecastLoader(
                                spotID,
                                modelID,
                                account.username,
                                password
                            ) {
                                return proForecast
                            }
                        } catch {
                            return try await self.forecastLoader(spotID, modelID)
                        }
                        return try await self.forecastLoader(spotID, modelID)
                    }
                } else {
                    selectedForecastLoader = { modelID in
                        try await self.forecastLoader(spotID, modelID)
                    }
                }

                var lastModelError: Error?
                for modelID in requestedModelIDs {
                    do {
                        if let loadedForecast = try await selectedForecastLoader(modelID),
                           !loadedForecast.availableForecastHours.isEmpty {
                            validForecasts.append(loadedForecast)
                        }
                    } catch {
                        lastModelError = error
                    }
                }

                try Task.checkCancellation()

                if validForecasts.isEmpty, configuredModelIDs.isEmpty,
                   let loadedForecast = try await selectedForecastLoader(nil),
                   !loadedForecast.availableForecastHours.isEmpty {
                    forecast = loadedForecast
                } else if validForecasts.count == 1 {
                    forecast = validForecasts[0]
                } else if validForecasts.count > 1 {
                    forecast = try SpotForecast.blended(validForecasts)
                } else if configuredModelIDs.isEmpty {
                    guard let loadedForecast = try await selectedForecastLoader(nil),
                          !loadedForecast.availableForecastHours.isEmpty else {
                        throw lastModelError ?? CustomError.unexpected(
                            code: nil,
                            message: "Windguru returned no usable forecast hours."
                        )
                    }
                    forecast = loadedForecast
                } else {
                    throw lastModelError ?? CustomError.notMappeable
                }
            }

            guard let forecast else { return false }
            displayedModelForecasts = validForecasts.isEmpty ? [forecast] : validForecasts
            let loadedModelIDs = validForecasts.compactMap(\.model)
            let currentSpotModelIDs = loadedModelIDs.isEmpty
                ? [forecast.model ?? Model.defaultModel]
                : loadedModelIDs
            displayedForecastSpotID = spotID
            // Available models and selected models are deliberately separate.
            // A refresh for a smaller selected set must not make deselected
            // models disappear from the grid selector.
            let availableSpotModelIDs = openMeteoLocation != nil
                ? orderedUnique(currentSpotModelIDs + OpenMeteoModel.catalog.map(\.id))
                : isDiscoveringSpotModels
                    ? orderedUnique(requestedModelIDs + currentSpotModelIDs)
                    : orderedUnique((modelIDsBySpot[spotID] ?? []) + requestedModelIDs)
            modelIDsBySpot[spotID] = availableSpotModelIDs
            selectedModelIDsBySpot[spotID] = currentSpotModelIDs
            if persistSelection {
                usableModelIDs = availableSpotModelIDs
                selectedModelIDs = currentSpotModelIDs
            }
            selectedHour = closestHour(to: Date(), in: forecast)
            severeWeatherAlert = severeWeatherNotifier.evaluate(forecast)
            severeWeatherNotifier.evaluateCustomAlerts(forecast)
            persistWidgetSnapshot(savingForecastCache: true)
            if persistSelection {
                rememberRecentForecast(RecentForecast(
                    forecast: forecast,
                    modelForecasts: displayedModelForecasts,
                    availableModelIDs: availableSpotModelIDs,
                    selectedModelIDs: currentSpotModelIDs,
                    coordinateLocationName: coordinateLocationName
                ), for: recentKey)
            }
            analytics.log(.forecastLoadSucceeded(spotID: spotID, modelCount: displayedModelForecasts.count))
            return true
        } catch {
            guard !Task.isCancelled, !(error is CancellationError) else { return false }
            errorMessage = forecastErrorMessage(for: error)
            analytics.log(.forecastLoadFailed(spotID: spotID, reason: "\(error)"))
            analytics.recordError(error)
            return false
        }
    }

    func loadCoordinateForecast(
        coordinate: CLLocationCoordinate2D,
        locationName: String? = nil,
        modelIDs: [String]? = nil,
        forceRefresh: Bool = false,
        account: WindguruAccount
    ) async {
        let recentKey = RecentForecastCache<RecentForecast>.coordinateKey(latitude: coordinate.latitude, longitude: coordinate.longitude)
        if !forceRefresh, modelIDs?.isEmpty != false,
           showRecentForecast(for: recentKey, spotID: nil) == .fresh {
            return
        }
        loadGeneration += 1
        let generation = loadGeneration
        isLoading = true
        errorMessage = nil
        coordinateLocationName = locationName
        displayedForecastSpotID = nil
        defer {
            if generation == loadGeneration {
                isLoading = false
            }
        }

        do {
            let requestedModelIDs = modelIDs?.isEmpty == false ? modelIDs ?? [] : OpenMeteoModel.defaultModels
            let availableCoordinateModelIDs = orderedUnique(requestedModelIDs + OpenMeteoModel.catalog.map(\.id))
            let location = ForecastLocation(
                latitude: coordinate.latitude,
                longitude: coordinate.longitude,
                name: locationName ?? ""
            )
            let coordinateForecasts = try await forecastProvider.modelForecasts(at: location, modelIDs: requestedModelIDs)
                .filter { !$0.availableForecastHours.isEmpty }
            try Task.checkCancellation()
            guard !coordinateForecasts.isEmpty else { throw CustomError.notMappeable }
            forecast = coordinateForecasts.count == 1
                ? coordinateForecasts[0]
                : try SpotForecast.blended(coordinateForecasts)
            displayedModelForecasts = coordinateForecasts
            selectedModelIDs = coordinateForecasts.compactMap(\.model)
            // Keep all models reported for this coordinate available in the
            // picker; only selectedModelIDs controls which boxes are on.
            usableModelIDs = availableCoordinateModelIDs
            if let forecast {
                rememberRecentForecast(RecentForecast(
                    forecast: forecast,
                    modelForecasts: coordinateForecasts,
                    availableModelIDs: availableCoordinateModelIDs,
                    selectedModelIDs: selectedModelIDs,
                    coordinateLocationName: locationName
                ), for: recentKey)
            }
            selectedHour = forecast.flatMap { closestHour(to: Date(), in: $0) }
            severeWeatherAlert = forecast.flatMap(severeWeatherNotifier.evaluate)
            if let forecast {
                severeWeatherNotifier.evaluateCustomAlerts(forecast)
            }
            persistWidgetSnapshot(savingForecastCache: true)
            analytics.log(.coordinateLocationSelected)
        } catch {
            guard !Task.isCancelled, !(error is CancellationError) else { return }
            errorMessage = forecastErrorMessage(for: error)
            analytics.log(.forecastLoadFailed(spotID: "coordinate", reason: "\(error)"))
            analytics.recordError(error)
        }
    }

    func forecastErrorMessage(for error: Error) -> String {
#if DEBUG
        let nsError = error as NSError
        var details = [
            String(reflecting: error),
            "Domain: \(nsError.domain)",
            "Code: \(nsError.code)"
        ]
        if !error.localizedDescription.isEmpty { details.append("Description: \(error.localizedDescription)") }
        if !nsError.userInfo.isEmpty { details.append("Details: \(nsError.userInfo)") }
        return details.joined(separator: "\n")
#else
        return ""
#endif
    }

    private func loadModelIDs(latitude: Double, longitude: Double) async throws -> [String] {
        try await coordinateModelLoader(latitude, longitude)
    }

    private func closestHour(to date: Date, in forecast: SpotForecast) -> String? {
        forecast.availableForecastHours.last(where: {
            (forecast.forecastDate(hour: $0) ?? .distantFuture) <= date
        }) ?? forecast.availableForecastHours.first
    }

    private func orderedUnique(_ modelIDs: [String]) -> [String] {
        var seen = Set<String>()
        return modelIDs.filter { seen.insert($0).inserted }
    }
}
#endif
