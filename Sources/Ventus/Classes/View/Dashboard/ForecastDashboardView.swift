#if !os(watchOS)
import CoreLocation
@preconcurrency import MapKit
import SwiftUI
#if os(macOS)
import AppKit
#endif

@MainActor
public struct ForecastDashboardView: View {
    private enum DashboardSheet: String, Identifiable, Equatable {
        case spotPicker
        case modelPicker
        case login
        case favorites
        case forecastMap
        case weatherBackgroundSettings
        case tutorial
        case help
        case about

        var id: String { rawValue }
    }

    private let forecastService: ForecastWindguruProtocol
    private let environment: AppEnvironment
    private let analytics: AnalyticsLogging
    private let spotSearch: @MainActor (String) async throws -> SpotResult?
    private let favoriteSpotsLoader: @MainActor (String, String) async throws -> SpotResult?
    private let spotInfoLoader: @MainActor (String) async throws -> SpotInfo?
    private let usesPreviewForecast: Bool
#if !os(macOS)
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
#endif
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dynamicTypeSize) private var deviceDynamicTypeSize
    @State private var selectedSpotID: String
    @State private var selectedCoordinate: SelectedForecastCoordinate?
    @StateObject private var account: WindguruAccount
    @StateObject private var viewModel: ForecastDashboardViewModel
    @State private var windDirectionDisplayMode: WindDirectionDisplayMode = .arrow
    @State private var gridHourStep: Int
    @State private var activeSheet: DashboardSheet?
    @AppStorage("ventus.tutorial.automaticallyShows") private var automaticallyShowsTutorial = true
    @State private var showsInitialTutorial = false
    @State private var content: ForecastViewMode
    @State private var weatherBackgroundStyle: WeatherBackgroundStyle
    @State private var theme: VentusTheme
    @State private var appLanguage: AppLanguage
    @State private var appAppearanceMode: AppAppearanceMode
    @State private var preferredReadingSize: PreferredReadingSize
    @State private var showsDashboardModelComparison = false
    @State private var showsLocationTitle = false
    @State private var iPadMapPosition: MapCameraPosition = .automatic
    @State private var selectedMapLocationID: SavedMapLocation.ID?
    @State private var loadingMapLocationID: SavedMapLocation.ID?
    @State private var favoriteMapLocations = [SavedMapLocation]()
    @State private var cachedSnapshot: SharedForecastSnapshot?
    @State private var forecastLoadTask: Task<Void, Never>?
    @StateObject private var networkConnection: NetworkConnectionMonitor
#if os(tvOS)
    @Namespace private var tvDashboardFocus
    @State private var showsTVMenu = false
#endif

    public init(
        forecastService: ForecastWindguruProtocol = ForecastWindguruService(),
        initialViewMode: ForecastViewMode? = nil,
        initialWeatherBackgroundStyle: WeatherBackgroundStyle? = nil,
        previewForecast: SpotForecast? = nil,
        previewModelForecasts: [SpotForecast] = [],
        environment: AppEnvironment
    ) {
        self.forecastService = forecastService
        self.environment = environment
        self.analytics = environment.analytics
        usesPreviewForecast = previewForecast != nil
        let initialSpotID = previewForecast?.identifier ?? environment.selectedSpotStore.load()
        _selectedSpotID = State(initialValue: initialSpotID)
        _selectedCoordinate = State(initialValue: previewForecast == nil ? environment.selectedSpotStore.selectedCoordinate : nil)
        _weatherBackgroundStyle = State(
            initialValue: initialWeatherBackgroundStyle ?? environment.weatherBackgroundStyleStore.load()
        )
        _theme = State(initialValue: environment.ventusThemeStore.load())
        _content = State(initialValue: initialViewMode ?? environment.forecastViewModeStore.load())
        _gridHourStep = State(initialValue: environment.gridHourStepStore.load())
        _appLanguage = State(initialValue: environment.appLanguageStore.load())
        _appAppearanceMode = State(initialValue: environment.appAppearanceModeStore.load())
        _preferredReadingSize = State(initialValue: environment.preferredReadingSizeStore.load())
        let cachedSnapshot = environment.sharedForecastSnapshotStore.load()
        let viewModel = ForecastDashboardViewModel(forecastService: forecastService, environment: environment)
        let restoredCurrentForecast: Bool
        if let previewForecast {
            viewModel.usePreviewForecast(previewForecast, spotID: initialSpotID, modelForecasts: previewModelForecasts)
            restoredCurrentForecast = true
        } else {
            restoredCurrentForecast = viewModel.restoreCachedForecast()
        }
        // A previous-day forecast must never be presented as current data. A
        // same-day widget snapshot remains a lightweight fallback while its
        // complete cache is restored or the network request is in flight.
        let hasCurrentSnapshot = cachedSnapshot.map {
            Calendar.autoupdatingCurrent.isDateInToday($0.date)
        } ?? false
        _cachedSnapshot = State(initialValue: restoredCurrentForecast || hasCurrentSnapshot ? cachedSnapshot : nil)
        _viewModel = StateObject(wrappedValue: viewModel)
        _networkConnection = StateObject(wrappedValue: NetworkConnectionMonitor())
        _showsDashboardModelComparison = State(initialValue: false)
        _account = StateObject(wrappedValue: WindguruAccount(credentialStore: environment.windguruCredentialStore))
        spotSearch = { try await forecastService.searchSpots(byLocation: $0) }
        favoriteSpotsLoader = { try await forecastService.favoriteSpots(withUsername: $0, password: $1) }
        spotInfoLoader = { try await forecastService.spotInfo(bySpotId: $0) }
    }

    private var forecast: SpotForecast? { get { viewModel.forecast } nonmutating set { viewModel.forecast = newValue } }
    private var coordinateLocationName: String? { get { viewModel.coordinateLocationName } nonmutating set { viewModel.coordinateLocationName = newValue } }
    private var lastUpdatedAt: Date? { viewModel.lastUpdatedAt }
    private var errorMessage: String? { get { viewModel.errorMessage } nonmutating set { viewModel.errorMessage = newValue } }
    private var isLoading: Bool { get { viewModel.isLoading } nonmutating set { viewModel.isLoading = newValue } }
    private var selectedHour: String? { get { viewModel.selectedHour } nonmutating set { viewModel.selectedHour = newValue } }
    private var selectedModelIDs: [String] { get { viewModel.selectedModelIDs } nonmutating set { viewModel.selectedModelIDs = newValue } }
    private var usableModelIDs: [String] { get { viewModel.usableModelIDs } nonmutating set { viewModel.usableModelIDs = newValue } }
    private var displayedForecastSpotID: String? { get { viewModel.displayedForecastSpotID } nonmutating set { viewModel.displayedForecastSpotID = newValue } }
    private var modelIDsBySpot: [String: [String]] { get { viewModel.modelIDsBySpot } nonmutating set { viewModel.modelIDsBySpot = newValue } }
    private var selectedModelIDsBySpot: [String: [String]] { get { viewModel.selectedModelIDsBySpot } nonmutating set { viewModel.selectedModelIDsBySpot = newValue } }
    private var modelNamesByID: [String: String] { get { viewModel.modelNamesByID } nonmutating set { viewModel.modelNamesByID = newValue } }
    private var displayedModelForecasts: [SpotForecast] { get { viewModel.displayedModelForecasts } nonmutating set { viewModel.displayedModelForecasts = newValue } }
    private var savedMapLocations: [SavedMapLocation] { get { viewModel.savedMapLocations } nonmutating set { viewModel.savedMapLocations = newValue } }
    private var severeWeatherAlert: ForecastSevereWeatherAlert? { viewModel.severeWeatherAlert }

    private var selectedHourBinding: Binding<String?> {
        Binding(get: { viewModel.selectedHour }, set: { viewModel.selectedHour = $0 })
    }

    private var usesWideLayout: Bool {
#if os(macOS) || os(tvOS)
        true
#else
        horizontalSizeClass == .regular
#endif
    }

    private var isProUser: Bool {
        account.isProUser && account.isAuthenticated
    }

    private func sheetBinding(_ sheet: DashboardSheet) -> Binding<Bool> {
        Binding(
            get: { activeSheet == sheet },
            set: { isPresented in
                if isPresented {
                    activeSheet = sheet
                } else if activeSheet == sheet {
                    activeSheet = nil
                }
            }
        )
    }

    private var accountMenu: some View {
        DashboardAccountMenu(
            isShowingGrid: content == .grid,
            isShowingWorkspace: content == .workspace,
            isShowingGraph: content == .graph,
            isShowingOverview: content == .overview,
            showsWorkspaceOption: ForecastViewMode.workspace.isAvailable,
            showsOverviewOption: ForecastViewMode.overview.isAvailable,
            isLoggedIn: !account.username.isEmpty,
            onShowDashboard: { setContent(.dashboard) },
            onShowGrid: { setContent(.grid) },
            onShowWorkspace: { setContent(.workspace) },
            onShowGraph: { setContent(.graph) },
            onShowOverview: { setContent(.overview) },
            onShowSettings: { activeSheet = .weatherBackgroundSettings },
            onShowTutorial: { activeSheet = .tutorial },
            onShowHelp: { activeSheet = .help },
            onShowAbout: { activeSheet = .about },
            onShowAccount: { activeSheet = .login },
            onShowFavorites: { activeSheet = .favorites },
            onLogout: logout
        )
    }

#if os(tvOS)
    private var tvMenu: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    tvMenuButton("Forecast Dashboard", symbol: "rectangle.3.group") { setContent(.dashboard) }
                    tvMenuButton("Forecast Grid", symbol: "tablecells") { setContent(.grid) }
                    tvMenuButton("Grid and Dashboard", symbol: "rectangle.split.2x1") { setContent(.workspace) }
                    tvMenuButton("Forecast Graph", symbol: "chart.xyaxis.line") { setContent(.graph) }
                    tvMenuButton("Overview", symbol: "square.grid.2x2") { setContent(.overview) }

                    Divider()

                    tvMenuButton("Settings", symbol: "gearshape") { presentTVMenuSheet(.weatherBackgroundSettings) }
                    tvMenuButton("Tutorial", symbol: "graduationcap") { presentTVMenuSheet(.tutorial) }
                    tvMenuButton("Help", symbol: "questionmark.circle") { presentTVMenuSheet(.help) }
                    tvMenuButton("About", symbol: "info.circle") { presentTVMenuSheet(.about) }

                    Divider()

                    if account.username.isEmpty {
                        tvMenuButton("Login", symbol: "person.crop.circle") { presentTVMenuSheet(.login) }
                    } else {
                        tvMenuButton("Profile", symbol: "person.crop.circle") { presentTVMenuSheet(.login) }
                        tvMenuButton("Favorites", symbol: "star") { presentTVMenuSheet(.favorites) }
                        tvMenuButton("Logout", symbol: "rectangle.portrait.and.arrow.right", role: .destructive, action: logout)
                    }
                }
                .frame(maxWidth: 700, alignment: .leading)
                .padding(48)
            }
            .navigationTitle("Menu")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(action: { showsTVMenu = false }) {
                        Image(systemName: "xmark")
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Close menu")
                }
            }
        }
    }

    private func tvMenuButton(
        _ title: String,
        symbol: String,
        role: ButtonRole? = nil,
        action: @escaping () -> Void
    ) -> some View {
        Button(role: role) {
            showsTVMenu = false
            action()
        } label: {
            Label(title, systemImage: symbol)
                .padding(.horizontal, 18)
                .frame(maxWidth: .infinity, minHeight: 56, alignment: .leading)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func presentTVMenuSheet(_ sheet: DashboardSheet) {
        showsTVMenu = false
        DispatchQueue.main.async {
            activeSheet = sheet
        }
    }
#endif

    private func setContent(_ mode: ForecastViewMode) {
        content = mode
        analytics.log(.viewModeChanged(mode.rawValue))
    }

    private func logout() {
        analytics.log(.logoutTapped)
        account.signOut()
        selectedSpotID = SavedMapLocationStore.primarySpotID
        selectedCoordinate = nil
        viewModel.resetSessionForecastState()
        viewModel.clearPersistedSessionData()
        favoriteMapLocations = []
        selectedMapLocationID = nil

        applyDevicePreferences()

        activeSheet = nil
        startForecastLoad { await refreshForecast() }
    }

    private func startSession(username: String, isProUser: Bool) {
        account.signIn(username: username, isProUser: isProUser)
        viewModel.resetSessionForecastState()
        activeSheet = nil
        startForecastLoad {
            await loadFavoriteMapLocations()
            await loadPreferredForecast()
        }
    }

    public var body: some View {
        NavigationStack {
            Group {
                if let forecast {
                    Group {
                        if content == .grid {
                            forecastGridContent(for: forecast)
                        } else if content == .workspace {
                            forecastWorkspaceContent(for: forecast)
                        } else if content == .graph {
                            ForecastGraphView(
                                forecast: forecast,
                                selectedHour: selectedHourBinding,
                                coordinateLocationName: coordinateLocationName,
                                windSpeedUnit: $viewModel.windSpeedUnit,
                                waveHeightUnit: $viewModel.waveHeightUnit,
                                temperatureUnit: $viewModel.temperatureUnit,
                                windColors: viewModel.userProfile?.windColor ?? [],
                                temperatureColors: viewModel.userProfile?.temperatureColor ?? [],
                                hourStep: gridHourStep,
                                modelForecasts: displayedModelForecasts,
                                modelNamesByID: modelNamesByID,
                                isModelComparisonEnabled: $showsDashboardModelComparison,
                                onSelectLocation: { activeSheet = .spotPicker },
                                onShowMap: { activeSheet = .forecastMap }
                            )
                        } else if content == .overview {
                            overviewContent(for: forecast)
                        } else {
                            forecastContent(for: forecast)
                        }
                    }
                } else if let cachedSnapshot {
                    ForecastCachedSnapshotView(snapshot: cachedSnapshot, viewMode: content)
                } else if isLoading {
                    ProgressView("Loading forecast…")
                } else if let errorMessage {
                    unavailableForecastContent(errorMessage: errorMessage)
                } else {
                    ContentUnavailableView("Forecast unavailable", systemImage: "cloud.sun")
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .safeAreaInset(edge: .top) {
                VStack(spacing: 0) {
                    if let severeWeatherAlert {
                        Label(severeWeatherAlert.title, systemImage: "exclamationmark.triangle.fill")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.white)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal)
                            .padding(.vertical, 8)
                            .background(.red.gradient)
                            .accessibilityLabel(severeWeatherAlert.title + ". " + severeWeatherAlert.body)
                    }
                    forecastLoadStatusBanner
                }
            }
            .background {
                if let forecast {
                    if content == .graph {
                        Group {
                            if theme.usesMaterial {
                                Rectangle().fill(.ultraThinMaterial)
                            } else {
                                theme.backgroundColor(for: colorScheme)
                            }
                        }
                        .ignoresSafeArea()
                    } else {
                        weatherBackground(for: forecast)
                    }
                }
            }
            .navigationTitle(navigationTitleText)
#if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
#endif
            .onChange(of: content) { _, _ in
                showsLocationTitle = false
            }
            .toolbar {
#if os(macOS)
                ToolbarItem(placement: .navigation) {
                    accountMenu
                }
#elseif os(tvOS)
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        showsTVMenu = true
                    } label: {
                        Image(systemName: "line.3.horizontal")
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Menu")
                }
#else
                ToolbarItem(placement: .topBarLeading) {
                    accountMenu
                }
#endif
                ToolbarItem(placement: .primaryAction) {
                    HStack {
#if os(tvOS)
                        Button {
                            if isLoading {
                                cancelForecastLoad()
                            } else {
                                startForecastRefresh()
                            }
                        } label: {
                            Image(systemName: isLoading ? "xmark" : "arrow.clockwise")
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(isLoading ? "Stop loading forecast" : "Refresh forecast")
#else
                        if isLoading {
                            Button("Stop", systemImage: "xmark") { cancelForecastLoad() }
                        } else {
                            Button("Refresh", systemImage: "arrow.clockwise") { startForecastRefresh() }
                        }
#endif
                        if (content == .dashboard || content == .graph), displayedModelForecasts.count > 1 {
#if os(tvOS)
                            Button {
                                showsDashboardModelComparison.toggle()
                            } label: {
                                Image(systemName: "square.stack.3d.up")
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Compare models")
                            .opacity(showsDashboardModelComparison ? 1 : 0.6)
#else
                            Button("Compare models", systemImage: "square.stack.3d.up") {
                                showsDashboardModelComparison.toggle()
                            }
                            .tint(showsDashboardModelComparison ? .accentColor : .secondary)
#endif
                        }
                    }
                }
            }
            .task {
                guard !usesPreviewForecast else { return }
                startInitialForecastLoad()
            }
            .onChange(of: networkConnection.isDisconnected) { _, isDisconnected in
                guard isDisconnected, isLoading else { return }
                presentOfflineForecast()
            }
            .onChange(of: selectedSpotID) { _, spotID in environment.selectedSpotStore.save(spotID) }
            .onChange(of: content) { _, mode in environment.forecastViewModeStore.save(mode) }
#if os(tvOS)
            .sheet(isPresented: $showsTVMenu) {
                tvMenu
                    .presentationSizing(.page)
            }
#endif
            .sheet(isPresented: sheetBinding(.spotPicker), onDismiss: {
                refreshSavedMapLocations()
                Task { await loadFavoriteMapLocations() }
            }) {
                WindguruSpotPicker(
                    forecastService: forecastService,
                    account: account,
                    environment: environment,
                    onSpotSelected: { spot in
                        guard let spotId = spot.identifier else { return }
                        activeSheet = nil
                        startForecastLoad { await selectSpot(spotId) }
                    },
                    onSpotIDSelected: { spotID in
                        activeSheet = nil
                        startForecastLoad { await selectSpot(spotID) }
                    },
                    onFavoriteSelected: { spot in
                        guard let spotID = spot.identifier else { return }
                        activeSheet = nil
                        startForecastLoad { await selectSpot(spotID) }
                    },
                    onCoordinateSelected: { coordinate, locationName in
                        activeSheet = nil
                        startForecastLoad { await loadForecast(coordinate: coordinate, locationName: locationName) }
                    }
                )
#if os(tvOS) || os(iOS)
                .presentationSizing(.page)
#endif
#if os(macOS)
                .macSheetFrame(widthFraction: 0.45, minWidth: 560, heightFraction: 0.55, minHeight: 520)
#endif
            }
            .sheet(isPresented: sheetBinding(.modelPicker)) {
                let forecastSpotID = displayedForecastSpotID ?? selectedSpotID
                let availableModelIDs = modelIDsBySpot[forecastSpotID] ?? []
                let shownModelIDs = displayedModelForecasts.compactMap(\.model).filter { $0 != SpotForecast.blendedModelID }
                let storedModelIDs = selectedModelIDsBySpot[forecastSpotID] ?? []
                let selectedForecastModelIDs = shownModelIDs.isEmpty ? (storedModelIDs.isEmpty ? availableModelIDs : storedModelIDs) : shownModelIDs
                ForecastModelPicker(
                    forecastService: forecastService,
                    spotID: forecastSpotID,
                    selectedModelIDs: Set(selectedForecastModelIDs),
                    usableModelIDs: Set(availableModelIDs),
                    isProUser: isProUser
                ) { modelIDs in
                    activeSheet = nil
                    startForecastLoad {
                        await loadForecast(
                            spotId: forecastSpotID,
                            modelIDs: modelIDs,
                            persistSelection: forecastSpotID == selectedSpotID
                        )
                    }
                }
            }
            .sheet(isPresented: sheetBinding(.login)) {
                WindguruLoginView(
                    forecastService: forecastService,
                    username: account.username,
                    onLoggedIn: { username, isProUser in
                        if username.isEmpty {
                            logout()
                            return
                        }
                        startSession(username: username, isProUser: isProUser)
                    },
                    onProfileLoaded: applyUserPreferences
                )
                .preferredReadingSize(preferredReadingSize)
#if os(macOS)
                .macSheetFrame(widthFraction: 0.4, minWidth: 520, heightFraction: 0.45, minHeight: 420)
#endif
            }
            .sheet(isPresented: sheetBinding(.favorites), onDismiss: {
                Task { await loadFavoriteMapLocations() }
            }) {
                WindguruFavoritesView(
                    forecastService: forecastService,
                    account: account,
                    onSpotSelected: { spot in
                        guard let spotID = spot.identifier else { return }
                        activeSheet = nil
                        startForecastLoad { await selectSpot(spotID) }
                    }
                )
#if os(macOS)
                .macSheetFrame(widthFraction: 0.45, minWidth: 560, heightFraction: 0.55, minHeight: 520)
#endif
            }
            .sheet(isPresented: sheetBinding(.weatherBackgroundSettings)) {
                SettingsView(
                    weatherBackgroundStyle: $weatherBackgroundStyle,
                    forecastViewMode: $content,
                    theme: $theme,
                    appLanguage: $appLanguage,
                    appAppearanceMode: $appAppearanceMode,
                    preferredReadingSize: $preferredReadingSize,
                    gridHourStep: $gridHourStep,
                    forecastService: forecastService,
                    account: account,
                    environment: environment
                )
                // Keep Settings stable while its own reading-size controls
                // change; only the controls and sample text should update.
                .dynamicTypeSize(deviceDynamicTypeSize)
#if os(tvOS)
                .presentationSizing(.page)
#endif
            }
            .sheet(isPresented: sheetBinding(.tutorial)) {
                VentusTutorialView(
                    automaticallyShowsTutorial: $automaticallyShowsTutorial,
                    onLogin: { activeSheet = .login }
                )
                .preferredReadingSize(preferredReadingSize)
#if os(tvOS)
                .presentationSizing(.page)
#endif
            }
            .sheet(isPresented: sheetBinding(.help)) {
                NavigationStack {
                    VentusHelpView()
                }
                .preferredReadingSize(preferredReadingSize)
#if os(tvOS)
                .presentationSizing(.page)
#endif
            }
#if os(macOS)
            .onReceive(NotificationCenter.default.publisher(for: .ventusShowHelp)) { _ in
                presentFromMenu(.help)
            }
            .onReceive(NotificationCenter.default.publisher(for: .ventusShowAbout)) { _ in
                presentFromMenu(.about)
            }
#endif
            .sheet(isPresented: sheetBinding(.about)) {
                aboutSheet
                    .preferredReadingSize(preferredReadingSize)
            }
#if os(watchOS)
            .onAppear(perform: presentInitialTutorialIfNeeded)
#endif
            .sheet(isPresented: $showsInitialTutorial) {
                VentusTutorialView(
                    automaticallyShowsTutorial: $automaticallyShowsTutorial,
                    onLogin: {
                        showsInitialTutorial = false
                        activeSheet = .login
                    }
                )
                .preferredReadingSize(preferredReadingSize)
#if os(tvOS)
                .presentationSizing(.page)
#endif
            }
#if !os(tvOS)
            .sheet(isPresented: sheetBinding(.forecastMap)) {
                MapLocationPicker(
                    initialCoordinate: forecast?.location?.coordinate,
                    isSelectionEnabled: false,
                    savedLocations: savedMapLocations,
                    favoriteLocations: favoriteMapLocations,
                    forecast: forecast,
                    selectedForecastHour: selectedHour,
                    environment: environment,
                    onSelection: { _ in }
                )
#if os(macOS)
                .macSheetFrame(widthFraction: 0.6, minWidth: 640, heightFraction: 0.6, minHeight: 520)
#endif
            }
#endif
        }
        .modifier(VentusThemeModifier(theme: theme))
        .preferredReadingSize(preferredReadingSize)
        .appLanguage(appLanguage)
        .appAppearance(appAppearanceMode)
        .id(appLanguage)
        .environment(\.appEnvironment, environment)
        .forecastAccessibilityContainer(
            "Ventus forecast dashboard",
            hint: "Choose a location, forecast hour, view mode, or settings.",
            identifier: "forecast.dashboard"
        )
#if !os(watchOS)
        .launchIntro(onFinish: presentInitialTutorialIfNeeded)
#endif
    }

    private func presentInitialTutorialIfNeeded() {
        guard automaticallyShowsTutorial, !usesPreviewForecast else { return }
        showsInitialTutorial = true
    }

    @ViewBuilder
    private var aboutSheet: some View {
        NavigationStack {
            AboutView()
        }
#if os(macOS)
        .macSheetFrame(widthFraction: 0.5, minWidth: 640, heightFraction: 0.5, minHeight: 480)
#endif
    }

    private func steppedHours(for forecast: SpotForecast) -> [String] {
        forecast.steppedForecastHours(anchorHour: forecast.currentForecastHour, step: environment.gridHourStepStore.load(), includingPast: false)
    }

    private func moveSelectedHour(by offset: Int, in forecast: SpotForecast) {
        let hours = steppedHours(for: forecast)
        guard let currentHour = selectedHour ?? forecast.currentForecastHour,
              let currentIndex = hours.firstIndex(of: currentHour) else { return }
        let newIndex = hours.index(currentIndex, offsetBy: offset)
        guard hours.indices.contains(newIndex) else { return }
        selectedHour = hours[newIndex]
    }

#if !os(tvOS)
    private func hourSwipeGesture(for forecast: SpotForecast) -> some Gesture {
        DragGesture(minimumDistance: 24)
            .onEnded { value in
                let horizontal = value.translation.width
                let vertical = value.translation.height
                guard abs(horizontal) > abs(vertical) * 1.3, abs(horizontal) > 40 else { return }
                moveSelectedHour(by: horizontal < 0 ? 1 : -1, in: forecast)
            }
    }
#endif

    @ViewBuilder
    private func overviewContent(for forecast: SpotForecast) -> some View {
#if !os(watchOS) && canImport(WidgetKit)
        WidgetPreviewScreen(
            forecast: forecast,
            coordinateLocationName: coordinateLocationName,
            theme: theme,
            temperatureUnit: $viewModel.temperatureUnit,
            onSelectLocation: { activeSheet = .spotPicker },
            onShowMap: { activeSheet = .forecastMap }
        )
#else
        forecastContent(for: forecast)
#endif
    }

    private var navigationTitleText: String {
#if os(iOS)
        guard showsLocationTitle else { return "" }
#endif
        return forecast?.locationDisplayName(coordinateLocationName: coordinateLocationName) ?? ""
    }

    private func updateLocationTitle(_ isLocationVisible: Bool) {
        withAnimation(.easeInOut(duration: 0.2)) {
            showsLocationTitle = !isLocationVisible
        }
    }

    private func forecastContent(
        for forecast: SpotForecast,
        includesLocationWorkspace: Bool = true,
        showsLocationHeader: Bool = true,
        showsModelSummary: Bool = true,
        isCompactOverview: Bool = false
    ) -> some View {
        ScrollView {
            VStack(spacing: 28) {
                ForecastHourSelector(
                    forecast: forecast,
                    selectedHour: selectedHourBinding
                )
#if os(tvOS)
                .prefersDefaultFocus(true, in: tvDashboardFocus)
#endif
                ForecastDaylightSummary(forecast: forecast, selectedHour: selectedHour)

                if usesWideLayout {
                    HStack(alignment: .top, spacing: 56) {
                        VStack(alignment: .leading, spacing: 28) {
                            ForecastOverview(forecast: forecast, selectedHour: selectedHour, temperatureUnit: $viewModel.temperatureUnit, coordinateLocationName: coordinateLocationName, modelForecasts: displayedModelForecasts, modelNamesByID: modelNamesByID, isModelComparisonEnabled: showsDashboardModelComparison, showsLocationHeader: showsLocationHeader, showsModelSummary: showsModelSummary, isCompact: isCompactOverview, onSelectLocation: { activeSheet = .spotPicker }, onSelectModel: { activeSheet = .modelPicker }, onShowMap: { activeSheet = .forecastMap }, onLocationVisibilityChange: updateLocationTitle)
                        }
                        .frame(maxWidth: .infinity)

                        VStack(alignment: .leading, spacing: 28) {
                            ForecastDetailCard {
                                ForecastWindDetails(forecast: forecast, selectedHour: selectedHour, windSpeedUnit: $viewModel.windSpeedUnit, windDirectionDisplayMode: $windDirectionDisplayMode, temperatureUnit: $viewModel.temperatureUnit, modelForecasts: displayedModelForecasts, modelNamesByID: modelNamesByID, isModelComparisonEnabled: showsDashboardModelComparison)
                                ForecastWeatherDetails(forecast: forecast, selectedHour: selectedHour, waveHeightUnit: $viewModel.waveHeightUnit, precipitationUnit: $viewModel.precipitationUnit, freezingLevelUnit: $viewModel.freezingLevelUnit, pressureUnit: $viewModel.pressureUnit, modelForecasts: displayedModelForecasts, modelNamesByID: modelNamesByID, isModelComparisonEnabled: showsDashboardModelComparison)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    if includesLocationWorkspace {
#if !os(tvOS)
                        DashboardLocationWorkspace(
                            savedLocations: savedMapLocations,
                            favoriteLocations: favoriteLocationsNotSaved,
                            mapPosition: $iPadMapPosition,
                            selectedLocationID: $selectedMapLocationID,
                            selectedHour: selectedHour,
                            forecast: forecast,
                            temperatureUnit: viewModel.temperatureUnit,
                            loadingLocationID: loadingMapLocationID,
                            onManageLocations: { activeSheet = .spotPicker },
                            onSelectLocation: selectMapLocation
                        )
#endif
                    }

                    ForecastIntelligenceSummary(forecast: forecast, hour: selectedHour, coordinateLocationName: coordinateLocationName, temperatureUnit: viewModel.temperatureUnit, windSpeedUnit: viewModel.windSpeedUnit, precipitationUnit: viewModel.precipitationUnit, freezingLevelUnit: viewModel.freezingLevelUnit, pressureUnit: viewModel.pressureUnit, waveHeightUnit: viewModel.waveHeightUnit)
                } else {
                    VStack(spacing: 24) {
                        ForecastOverview(forecast: forecast, selectedHour: selectedHour, temperatureUnit: $viewModel.temperatureUnit, coordinateLocationName: coordinateLocationName, modelForecasts: displayedModelForecasts, modelNamesByID: modelNamesByID, isModelComparisonEnabled: showsDashboardModelComparison, showsLocationHeader: showsLocationHeader, showsModelSummary: showsModelSummary, isCompact: isCompactOverview, onSelectLocation: { activeSheet = .spotPicker }, onSelectModel: { activeSheet = .modelPicker }, onShowMap: { activeSheet = .forecastMap }, onLocationVisibilityChange: updateLocationTitle)
                        ForecastDetailCard {
                            ForecastWindDetails(forecast: forecast, selectedHour: selectedHour, windSpeedUnit: $viewModel.windSpeedUnit, windDirectionDisplayMode: $windDirectionDisplayMode, temperatureUnit: $viewModel.temperatureUnit, modelForecasts: displayedModelForecasts, modelNamesByID: modelNamesByID, isModelComparisonEnabled: showsDashboardModelComparison)
                            ForecastWeatherDetails(forecast: forecast, selectedHour: selectedHour, waveHeightUnit: $viewModel.waveHeightUnit, precipitationUnit: $viewModel.precipitationUnit, freezingLevelUnit: $viewModel.freezingLevelUnit, pressureUnit: $viewModel.pressureUnit, modelForecasts: displayedModelForecasts, modelNamesByID: modelNamesByID, isModelComparisonEnabled: showsDashboardModelComparison)
                        }
                        ForecastIntelligenceSummary(forecast: forecast, hour: selectedHour, coordinateLocationName: coordinateLocationName, temperatureUnit: viewModel.temperatureUnit, windSpeedUnit: viewModel.windSpeedUnit, precipitationUnit: viewModel.precipitationUnit, freezingLevelUnit: viewModel.freezingLevelUnit, pressureUnit: viewModel.pressureUnit, waveHeightUnit: viewModel.waveHeightUnit)
                    }
                }

            }
            .frame(maxWidth: forecastContentMaximumWidth)
            .padding()
        }
#if os(tvOS)
        .focusScope(tvDashboardFocus)
#endif
#if !os(tvOS)
        .simultaneousGesture(hourSwipeGesture(for: forecast))
#endif
    }

    private var forecastContentMaximumWidth: CGFloat? {
#if os(tvOS)
        nil
#else
        1_100
#endif
    }

    @ViewBuilder
    private func weatherBackground(for forecast: SpotForecast) -> some View {
        ZStack {
            if theme.usesMaterial {
                Rectangle().fill(.ultraThinMaterial)
            } else {
                theme.backgroundColor(for: colorScheme)
            }
            WeatherBackgroundRenderer(
                style: weatherBackgroundStyle,
                forecast: forecast,
                hour: selectedHour
            )
            .opacity(theme.weatherBackgroundOpacity)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .ignoresSafeArea()
    }

    private func forecastGridContent(for forecast: SpotForecast) -> some View {
        let isCoordinateForecast = coordinateLocationName != nil
        let forecastSpotID = displayedForecastSpotID ?? selectedSpotID
        let availableModelIDs = isCoordinateForecast
            ? usableModelIDs
            : modelIDsBySpot[forecastSpotID] ?? usableModelIDs
        let selectedForecastModelIDs = isCoordinateForecast
            ? selectedModelIDs
            : selectedModelIDsBySpot[forecastSpotID] ?? selectedModelIDs

        return WindguruForecastGridView(
            forecast: forecast,
            coordinateLocationName: coordinateLocationName,
            viewModel: viewModel,
            availableModelIDs: availableModelIDs,
            selectedModelIDs: selectedForecastModelIDs,
            windDirectionDisplayMode: $windDirectionDisplayMode,
            gridHourStep: $gridHourStep,
            onSelectLocation: { activeSheet = .spotPicker },
            onToggleModel: { modelID in
                let isEnabling = !selectedForecastModelIDs.contains(modelID)
                toggleGridModel(
                    modelID,
                    for: forecastSpotID,
                    coordinate: isCoordinateForecast ? forecast.location?.coordinate : nil,
                    locationName: coordinateLocationName
                )
                analytics.log(.modelToggled(modelID: modelID, isEnabled: isEnabling))
            },
            onResetModels: {
                resetGridModels(
                    availableModelIDs,
                    for: forecastSpotID,
                    coordinate: isCoordinateForecast ? forecast.location?.coordinate : nil,
                    locationName: coordinateLocationName
                )
            },
            onSelectHour: { hour in
                selectedHour = hour
            },
            onShowMap: { activeSheet = .forecastMap },
            onModelComparisonChanged: { isEnabled in
                showsDashboardModelComparison = isEnabled
                analytics.log(.modelComparisonToggled(isEnabled: isEnabled))
            },
            showsModelComparisonInitially: false
        )
        .task(id: availableModelIDs) {
            await viewModel.loadModelNames(for: availableModelIDs)
        }
    }

    private func forecastWorkspaceContent(for forecast: SpotForecast) -> some View {
        ForecastGridDashboardWorkspace(environment: environment) {
            forecastGridContent(for: forecast)
        } dashboard: {
            forecastContent(
                for: forecast,
                includesLocationWorkspace: false,
                showsLocationHeader: false,
                showsModelSummary: false,
                isCompactOverview: true
            )
        }
    }

    private func toggleGridModel(
        _ modelID: String,
        for spotID: String,
        coordinate: CLLocationCoordinate2D? = nil,
        locationName: String? = nil
    ) {
        let availableModelIDs = coordinate == nil ? modelIDsBySpot[spotID] ?? usableModelIDs : usableModelIDs
        var selectedModelIDs = coordinate == nil ? selectedModelIDsBySpot[spotID] ?? self.selectedModelIDs : self.selectedModelIDs

        if selectedModelIDs.contains(modelID) {
            guard selectedModelIDs.count > 1 else { return }
            selectedModelIDs.removeAll { $0 == modelID }
        } else if availableModelIDs.contains(modelID) {
            selectedModelIDs.append(modelID)
        }

        startForecastLoad {
            if let coordinate {
                await loadForecast(
                    coordinate: coordinate,
                    locationName: locationName,
                    modelIDs: selectedModelIDs
                )
            } else {
                await loadForecast(
                    spotId: spotID,
                    modelIDs: selectedModelIDs,
                    persistSelection: spotID == selectedSpotID
                )
            }
        }
    }

    private func resetGridModels(
        _ modelIDs: [String],
        for spotID: String,
        coordinate: CLLocationCoordinate2D? = nil,
        locationName: String? = nil
    ) {
        guard !modelIDs.isEmpty else { return }
        startForecastLoad {
            if let coordinate {
                await loadForecast(coordinate: coordinate, locationName: locationName, modelIDs: modelIDs)
            } else {
                await loadForecast(spotId: spotID, modelIDs: modelIDs, persistSelection: spotID == selectedSpotID)
            }
        }
    }

    private func refreshSavedMapLocations() {
        savedMapLocations = environment.savedMapLocationStore.load()
    }

    private var favoriteLocationsNotSaved: [SavedMapLocation] {
        favoriteMapLocations.filter { favorite in
            !savedMapLocations.contains { SavedMapLocationStore.isSameLocation($0, favorite) }
        }
    }

    @MainActor
    private func loadFavoriteMapLocations() async {
        guard !account.username.isEmpty, let password = account.password else {
            favoriteMapLocations = []
            return
        }

        guard let spots = try? await favoriteSpotsLoader(account.username, password)?.allSpots else {
            favoriteMapLocations = []
            return
        }

        var locations = [SavedMapLocation]()
        for spot in spots {
            guard let spotID = spot.identifier,
                  let info = try? await spotInfoLoader(spotID),
                  let coordinate = info.location?.coordinate else { continue }
            let location = SavedMapLocation(
                name: spot.name?.isEmpty == false ? spot.name! : info.name ?? "Windguru spot",
                coordinate: coordinate,
                spotID: spotID,
                placeDescription: spot.countryName ?? info.countryName
            )
            guard !locations.contains(where: { SavedMapLocationStore.isSameLocation($0, location) }) else { continue }
            locations.append(location)
        }
        favoriteMapLocations = locations
    }

    private func selectMapLocation(_ location: SavedMapLocation) {
        if selectedMapLocationID == location.id {
            loadingMapLocationID = location.id
            startForecastLoad {
                await loadSavedLocation(location)
                if loadingMapLocationID == location.id {
                    loadingMapLocationID = nil
                }
            }
        } else {
            selectedMapLocationID = location.id
        }
    }

    @MainActor
    private func loadSavedLocation(_ location: SavedMapLocation) async {
        environment.selectedSpotStore.saveUsesCurrentLocation(false)
        if let spotID = location.spotID, spotID != "0" {
            await selectSpot(spotID)
            return
        }

        if isProUser {
            await loadForecast(
                coordinate: location.coordinate,
                locationName: location.placeDescription?.isEmpty == false
                    ? location.placeDescription
                    : location.name
            )
            return
        }

        isLoading = true
        errorMessage = nil
        defer { isLoading = false }
        do {
            let coordinate = CLLocationCoordinate2D(latitude: location.latitude, longitude: location.longitude)
            let clLocation = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
            let searchTerm = try await reverseGeocodedSearchTerm(for: clLocation)
            guard !Task.isCancelled else { return }
            guard let searchTerm else {
                errorMessage = "The selected map location could not be identified."
                return
            }
            let foundSpotID = try await spotSearch(searchTerm)?.allSpots.first?.identifier
            guard !Task.isCancelled else { return }
            guard let spotID = foundSpotID else {
                errorMessage = "No Windguru spot was found near the selected map location."
                return
            }
            await selectSpot(spotID)
        } catch {
            guard !Task.isCancelled, !(error is CancellationError) else { return }
            errorMessage = viewModel.forecastErrorMessage(for: error)
        }
    }

    private func reverseGeocodedSearchTerm(for location: CLLocation) async throws -> String? {
        guard let request = MKReverseGeocodingRequest(location: location),
              let mapItem = try await request.mapItems.first else {
            return nil
        }

        return mapItem.addressRepresentations?.cityName
            ?? mapItem.address?.shortAddress
            ?? mapItem.address?.fullAddress
    }

    @MainActor
    private func loadUserPreferences() async {
        guard !account.username.isEmpty,
              let password = account.password,
              let user = await viewModel.loadUserProfile(username: account.username, password: password) else {
            viewModel.applyPersistedUnitPreferences()
            return
        }
        applyUserPreferences(user)
    }

    private func applyUserPreferences(_ user: User) {
        account.update(profile: user)
        viewModel.applyUserProfile(user)
    }

    private func applyDevicePreferences() {
        viewModel.applyDeviceUnitPreferences()
    }

    @MainActor
    private func loadPreferredForecast() async {
        if environment.selectedSpotStore.usesCurrentLocation {
            guard isProUser else {
                environment.selectedSpotStore.saveUsesCurrentLocation(false)
                await loadDefaultForecast()
                return
            }
            await loadCurrentLocationForecast()
            return
        }
        if let coordinate = selectedCoordinate {
            await loadForecast(
                coordinate: CLLocationCoordinate2D(latitude: coordinate.latitude, longitude: coordinate.longitude),
                locationName: coordinate.locationName
            )
            return
        }
        guard !environment.selectedSpotStore.hasSavedSelection else {
            await loadForecast(spotId: selectedSpotID, modelIDs: [])
            return
        }
        await loadDefaultForecast()
    }

    @MainActor
    private func loadDefaultForecast() async {
        let preferredSpotID: String
        if !account.username.isEmpty,
           let password = account.password,
           let favoriteSpotID = try? await favoriteSpotsLoader(account.username, password)?.allSpots.first?.identifier {
            preferredSpotID = favoriteSpotID
        } else {
            preferredSpotID = SavedMapLocationStore.primarySpotID
        }
        await loadForecast(spotId: preferredSpotID, modelIDs: [])
    }

    @MainActor
    private func loadCurrentLocationForecast(forceRefresh: Bool = false) async {
        do {
            let location = try await CurrentLocationProvider().location()
            guard !account.username.isEmpty, account.password != nil else {
                await loadDefaultForecast()
                return
            }
            let placeName = try? await resolvePlaceDescription(for: location)
            await loadForecast(coordinate: location.coordinate, locationName: placeName, forceRefresh: forceRefresh)
        } catch {
            await loadDefaultForecast()
        }
    }

    @MainActor
    private func loadForecast(
        spotId: String? = nil,
        modelIDs: [String]? = nil,
        persistSelection: Bool = true,
        forceRefresh: Bool = false
    ) async {
        let requestedSpotID = spotId ?? selectedSpotID
        let isChangingSpot = requestedSpotID != selectedSpotID
        let didLoad = await viewModel.loadForecast(
            spotID: requestedSpotID,
            modelIDs: modelIDs,
            isChangingSpot: isChangingSpot,
            persistSelection: persistSelection,
            forceRefresh: forceRefresh,
            account: account
        )
        if didLoad, persistSelection {
            selectedSpotID = requestedSpotID
            if isChangingSpot {
                analytics.log(.spotSelected(id: requestedSpotID))
            }
        }
        if didLoad, let forecast {
            VentusSpotlightIndexer.index(forecast: forecast, savedLocations: savedMapLocations)
        }
    }

    @MainActor
    private func selectSpot(_ spotID: String) async {
        selectedCoordinate = nil
        environment.selectedSpotStore.saveUsesCurrentLocation(false)
        // Persist immediately as the spot can already be selected, in which case
        // the selectedSpotID change observer would not run to clear a prior map coordinate.
        environment.selectedSpotStore.save(spotID)
        await loadForecast(spotId: spotID)
    }

    @MainActor
    private func refreshForecast() async {
        if environment.selectedSpotStore.usesCurrentLocation {
            await loadCurrentLocationForecast(forceRefresh: true)
        } else if let coordinate = selectedCoordinate {
            await loadForecast(
                coordinate: CLLocationCoordinate2D(latitude: coordinate.latitude, longitude: coordinate.longitude),
                locationName: coordinate.locationName,
                forceRefresh: true
            )
        } else {
            await loadForecast(forceRefresh: true)
        }
    }

    private func startInitialForecastLoad() {
        startForecastLoad {
            await loadUserPreferences()
            guard !Task.isCancelled else { return }
            await loadFavoriteMapLocations()
            guard !Task.isCancelled else { return }
            await loadPreferredForecast()
        }
    }

    private func startForecastRefresh() {
        startForecastLoad {
            await refreshForecast()
        }
    }

    private func startForecastLoad(_ operation: @escaping @MainActor () async -> Void) {
        forecastLoadTask?.cancel()
        viewModel.beginForecastLoad()
        forecastLoadTask = Task {
            guard !networkConnection.isDisconnected else {
                presentOfflineForecast()
                return
            }
            await operation()
            if !Task.isCancelled {
                viewModel.finishForecastLoad()
                forecastLoadTask = nil
            }
        }
    }

    private func cancelForecastLoad() {
        forecastLoadTask?.cancel()
        forecastLoadTask = nil
        viewModel.cancelForecastLoad()
    }

    private func presentOfflineForecast() {
        cancelForecastLoad()
        // Keep a same-day forecast visible if one is already available. The
        // offline view is reserved for launches without current forecast data.
        viewModel.showNoInternetConnection()
    }

    @ViewBuilder
    private var forecastLoadStatusBanner: some View {
        if isLoading {
            HStack(spacing: 10) {
                ProgressView()
                    .controlSize(.small)
                Text(forecast == nil ? "Loading forecast…" : "Updating forecast…")
                    .font(.subheadline)
                Spacer(minLength: 8)
                Button { cancelForecastLoad() } label: {
                    Image(systemName: "xmark")
                }
                    .buttonStyle(.borderless)
                    .accessibilityLabel("Stop")
            }
            .padding(.horizontal)
            .padding(.vertical, 8)
            .background(.thinMaterial)
            .accessibilityElement(children: .combine)
            .accessibilityLabel("Forecast is updating")
        } else if let errorMessage, forecast != nil {
            HStack(spacing: 10) {
                Image(systemName: "wifi.exclamationmark")
                Text(errorMessage)
                    .font(.subheadline)
                    .lineLimit(2)
                Spacer(minLength: 8)
                Button { self.errorMessage = nil } label: {
                    Image(systemName: "xmark")
                }
                    .buttonStyle(.borderless)
                    .accessibilityLabel("Dismiss")
            }
            .foregroundStyle(.primary)
            .padding(.horizontal)
            .padding(.vertical, 8)
            .background(.thinMaterial)
            .accessibilityElement(children: .combine)
            .accessibilityLabel("Forecast update unavailable. \(errorMessage)")
        } else if let lastUpdatedAt, content != .grid, content != .workspace {
            TimelineView(.periodic(from: .now, by: 1)) { context in
                HStack(spacing: 5) {
                    Image(systemName: "clock")
                    Text("Updated")
                    Text(forecastUpdateDescription(for: lastUpdatedAt, now: context.date))
                    Spacer(minLength: 0)
                }
                .font(.caption)
                .foregroundStyle(.secondary)
                .padding(.horizontal)
                .padding(.vertical, 6)
                .background(.thinMaterial)
            }
        }
    }

#if os(macOS)
    private func presentFromMenu(_ sheet: DashboardSheet) {
        guard activeSheet != sheet else { return }
        guard activeSheet != nil else {
            activeSheet = sheet
            return
        }
        activeSheet = nil
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) {
            activeSheet = sheet
        }
    }
#endif

    private func forecastUpdateDescription(for date: Date, now: Date) -> String {
        let elapsed = max(0, now.timeIntervalSince(date))
        if elapsed < 3_600 {
            let formatter = RelativeDateTimeFormatter()
            formatter.locale = AppLanguageStore.currentLocale
            return formatter.localizedString(fromTimeInterval: -elapsed)
        }
        let time = date.formatted(.dateTime.hour().minute().locale(AppLanguageStore.currentLocale))
        return "\("Today".localized), \(time)"
    }

    @MainActor
    private func loadForecast(
        coordinate: CLLocationCoordinate2D,
        locationName: String? = nil,
        modelIDs: [String]? = nil,
        forceRefresh: Bool = false
    ) async {
        let savedCoordinate = SelectedForecastCoordinate(
            latitude: coordinate.latitude,
            longitude: coordinate.longitude,
            locationName: locationName
        )
        selectedCoordinate = savedCoordinate
        environment.selectedSpotStore.saveSelectedCoordinate(savedCoordinate)
        await viewModel.loadCoordinateForecast(
            coordinate: coordinate,
            locationName: locationName,
            modelIDs: modelIDs,
            forceRefresh: forceRefresh,
            account: account
        )
        if let forecast {
            VentusSpotlightIndexer.index(forecast: forecast, savedLocations: savedMapLocations)
        }
    }

    private func unavailableForecastContent(errorMessage: String) -> some View {
        ForecastOfflineView(retry: {
            startForecastRefresh()
        }, errorMessage: errorMessage)
    }

}

#Preview("Preview") {
    let mockup = ForecastWindguruMockup()
    ForecastDashboardView(
        forecastService: mockup,
        initialViewMode: .dashboard,
        initialWeatherBackgroundStyle: .animated,
        previewForecast: mockup.dashboardPreviewForecast,
        previewModelForecasts: mockup.dashboardPreviewForecasts,
        environment: .preview
    )
}

#Preview("Forecast Dashboard · macOS", traits: .fixedLayout(width: 1_280, height: 900)) {
    let mockup = ForecastWindguruMockup()
    ForecastDashboardView(
        forecastService: mockup,
        initialViewMode: .dashboard,
        initialWeatherBackgroundStyle: .animated,
        previewForecast: mockup.dashboardPreviewForecast,
        previewModelForecasts: mockup.dashboardPreviewForecasts,
        environment: .preview
    )
}

public extension Notification.Name {
    static let ventusShowHelp = Notification.Name("org.forescoop.ventus.showHelp")
    static let ventusShowAbout = Notification.Name("org.forescoop.ventus.showAbout")
}
#endif
