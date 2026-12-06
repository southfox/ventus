//
//  WindguruSpotPicker.swift
//  Ventus
//
//  Created by Javier on 23/07/2026.
//  Copyright © 2026 Ventus. All rights reserved.

#if !os(watchOS)
import CoreLocation
@preconcurrency import MapKit
import SwiftUI

public struct WindguruSpotPicker: View {
    public enum Purpose {
        case chooseLocation
        case addFavorite
    }

    private let purpose: Purpose
    let account: WindguruAccount
    private var username: String { account.username }
    private var isProUser: Bool { account.isProUser }
    let onSpotSelected: (SpotOwner) -> Void
    let onSpotIDSelected: (String) -> Void
    let onFavoriteSelected: (SpotOwner) -> Void
    let onCoordinateSelected: (CLLocationCoordinate2D, String?) -> Void
    let onFavoriteAdded: () -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.appEnvironment) private var environment
    @StateObject private var viewModel: WindguruSpotPickerViewModel
    @State private var showsMap = false
    @State private var mapCoordinateToShow: CLLocationCoordinate2D?
    @State private var locationToRename: SavedMapLocation?
    @State private var renamedLocation = ""
#if !os(macOS)
    @State private var editMode: EditMode = .active
#endif
    @State private var pending: PendingLocation?
    @State private var previewLocation: PendingLocation?
    @State private var filter: LocationFilter = .all
    @State private var showsManage = false
    @State private var placeResults = [PendingLocation]()
    @State private var coordinatesBySpotID = [String: CLLocationCoordinate2D]()
    @State private var mapPosition: MapCameraPosition = .automatic
    @State private var isApplying = false
    @State private var usesSplitLayout = false
    @State private var spotsQuery = ""
    @State private var currentLocation: PendingLocation?
    @FocusState private var isSearchFocused: Bool
    @State private var placesQuery = ""
    @State private var isSearchingSpots = false
    @State private var isSearchingPlaces = false
    @State private var savesNewLocation = false

    public init(
        forecastService: ForecastWindguruProtocol,
        account: WindguruAccount,
        environment: AppEnvironment,
        onSpotSelected: @escaping (SpotOwner) -> Void,
        onSpotIDSelected: @escaping (String) -> Void = { _ in },
        onFavoriteSelected: @escaping (SpotOwner) -> Void = { _ in },
        onCoordinateSelected: @escaping (CLLocationCoordinate2D, String?) -> Void,
        purpose: Purpose = .chooseLocation,
        onFavoriteAdded: @escaping () -> Void = {}
    ) {
        _viewModel = StateObject(wrappedValue: WindguruSpotPickerViewModel(forecastService: forecastService, environment: environment))
        self.purpose = purpose
        self.account = account
        self.onSpotSelected = onSpotSelected
        self.onSpotIDSelected = onSpotIDSelected
        self.onFavoriteSelected = onFavoriteSelected
        self.onCoordinateSelected = onCoordinateSelected
        self.onFavoriteAdded = onFavoriteAdded
    }

    private var query: String { get { viewModel.query } nonmutating set { viewModel.query = newValue } }
    private var spots: [SpotOwner] { get { viewModel.spots } nonmutating set { viewModel.spots = newValue } }
    private var favoriteSpots: [SpotOwner] { get { viewModel.favoriteSpots } nonmutating set { viewModel.favoriteSpots = newValue } }
    private var isLoading: Bool { get { viewModel.isLoading } nonmutating set { viewModel.isLoading = newValue } }
    private var isLoadingFavorites: Bool { get { viewModel.isLoadingFavorites } nonmutating set { viewModel.isLoadingFavorites = newValue } }
    private var errorMessage: String? { get { viewModel.errorMessage } nonmutating set { viewModel.errorMessage = newValue } }
    private var favoritesErrorMessage: String? { get { viewModel.favoritesErrorMessage } nonmutating set { viewModel.favoritesErrorMessage = newValue } }
    private var favoriteIDsBeingRemoved: Set<String> { get { viewModel.favoriteIDsBeingRemoved } nonmutating set { viewModel.favoriteIDsBeingRemoved = newValue } }
    private var favoriteIDsBeingAdded: Set<String> { get { viewModel.favoriteIDsBeingAdded } nonmutating set { viewModel.favoriteIDsBeingAdded = newValue } }
    private var savedLocations: [SavedMapLocation] { get { viewModel.savedLocations } nonmutating set { viewModel.savedLocations = newValue } }

    private var lastSavedCoordinate: CLLocationCoordinate2D? { savedLocations.last?.coordinate }

    public var body: some View {
        NavigationStack {
#if os(tvOS)
            tvPickerBody
#else
            GeometryReader { geometry in
                let isWide = geometry.size.width >= 680
                Group {
                if isWide {
                    HStack(spacing: 0) {
                        selectionList
                            .frame(width: min(420, geometry.size.width * 0.45))
                        Divider()
                        mapPreview
                            .padding(16)
                    }
                } else {
                    selectionList
                }
                }
                .onAppear { usesSplitLayout = isWide }
                .onChange(of: isWide) { _, wide in usesSplitLayout = wide }
            }
            .navigationTitle(purpose == .addFavorite ? "Add Favorite" : "Choose location")
#if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            .searchable(text: $viewModel.query, placement: .navigationBarDrawer(displayMode: .always), prompt: Text("Search city, spot or ID"))
            .searchFocused($isSearchFocused)
#else
            .searchable(text: $viewModel.query, prompt: Text("Search city, spot or ID"))
#endif
            .onSubmit(of: .search) { Task { await submitSearchField() } }
            .task(id: viewModel.query) { await searchAsYouType() }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .primaryAction) {
                    VentusGuideButton(.locations)
                        .labelStyle(.iconOnly)
                }
            }
            .sheet(isPresented: $showsManage, onDismiss: { Task { await loadFavorites() } }) {
                manageSheet
            }
#endif
        }
        .task {
            await loadFavorites()
        }
#if !os(tvOS)
        .task {
            await showCurrentLocationOnMap()
        }
#endif
#if !os(tvOS)
        .sheet(isPresented: $showsMap) {
            WindguruMapSpotPicker(initialCoordinate: lastSavedCoordinate) { coordinate in
                showsMap = false
                Task {
                    if purpose == .addFavorite {
                        await selectMapCoordinate(coordinate)
                    } else {
                        let location = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
                        let name = (try? await placeDescription(for: location)) ?? "Selected map location"
                        let place = PendingLocation(place: coordinate, name: name, subtitle: "")
                        withAnimation(.easeInOut(duration: 0.15)) { pending = place }
                        await focusMap(on: place)
                    }
                }
            }
#if os(macOS)
            .macSheetFrame(widthFraction: 0.6, minWidth: 640, heightFraction: 0.6, minHeight: 520)
#endif
        }
        .sheet(isPresented: Binding(
            get: { mapCoordinateToShow != nil },
            set: { if !$0 { mapCoordinateToShow = nil } }
        )) {
            MapLocationPicker(
                initialCoordinate: mapCoordinateToShow,
                isSelectionEnabled: false,
                environment: environment,
                onSelection: { _ in }
            )
#if os(macOS)
            .macSheetFrame(widthFraction: 0.6, minWidth: 640, heightFraction: 0.6, minHeight: 520)
#endif
        }
#endif
        .alert("Rename location", isPresented: Binding(
            get: { locationToRename != nil },
            set: { if !$0 { locationToRename = nil } }
        )) {
            TextField("Location name", text: $renamedLocation)
            Button("Save") { renameLocation() }
            Button("Cancel", role: .cancel) { locationToRename = nil }
        }
        .trackScreenView("Spot Picker")
    }

#if os(tvOS)
    private var tvPickerBody: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 28) {
                HStack {
                    Text(purpose == .addFavorite ? "Add Favorite" : "Choose location")
                        .font(.title2.weight(.semibold))
                    Spacer()
                    Button(action: dismiss.callAsFunction) {
                        Image(systemName: "xmark")
                            .frame(width: 44, height: 44)
                            .contentShape(Circle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Close")
                }

                if isProUser {
                    Button("Use Current Location", systemImage: "location.fill") {
                        Task { await searchCurrentLocation() }
                    }
                    .buttonStyle(.plain)
                    .frame(height: 58)
                    .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .disabled(isLoading)
                } else {
                    Text("Enter a Windguru spot ID, or sign in with Windguru PRO to use your current location.")
                        .font(.body)
                        .foregroundStyle(.secondary)
                }

                if purpose == .chooseLocation {
                    let locations = isProUser ? savedLocations : savedLocations.filter { $0.spotID != nil }
                    if !locations.isEmpty {
                        tvSectionTitle("Map locations")
                        LazyVStack(spacing: 10) {
                            ForEach(locations) { location in
                                tvSavedLocationRow(location)
                            }
                        }
                    }
                }

                tvSectionTitle("Search Windguru spots")
                HStack(spacing: 14) {
                    TextField("City or spot", text: $viewModel.query)
                        .textInputAutocapitalization(.words)
                        .onSubmit { Task { await submitSearch() } }
                        .padding(.horizontal, 18)
                        .frame(height: 58)
                        .background(.quaternary, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    Button {
                        Task { await submitSearch() }
                    } label: {
                        Image(systemName: "magnifyingglass")
                            .frame(width: 58, height: 58)
                            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .disabled(query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || isLoading)
                    .accessibilityLabel("Search")
                }

                if isLoading {
                    ProgressView("Searching spots…")
                } else if let errorMessage {
                    ContentUnavailableView("Location unavailable", systemImage: "location.slash", description: Text(errorMessage))
                } else if !spots.isEmpty {
                    tvSectionTitle("Windguru spots")
                    LazyVStack(spacing: 10) {
                        ForEach(spots.indices, id: \.self) { index in
                            let spot = spots[index]
                            Button {
                                clearCurrentLocationMode()
                                Task { await selectSpot(spot) }
                            } label: {
                                tvSpotRow(name: spot.displayName, subtitle: spot.countryName ?? "", symbol: "mappin.and.ellipse")
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(.horizontal, 72)
            .padding(.vertical, 38)
            .frame(maxWidth: 1_000, alignment: .leading)
        }
        .toolbar(.hidden, for: .navigationBar)
    }

    private func tvSectionTitle(_ title: LocalizedStringKey) -> some View {
        Text(title)
            .font(.title3.weight(.semibold))
            .foregroundStyle(.secondary)
    }

    private func tvSavedLocationRow(_ location: SavedMapLocation) -> some View {
        Button {
            selectSavedLocation(location)
        } label: {
            tvSpotRow(name: location.displayName, subtitle: location.placeDescription ?? "", symbol: "mappin.and.ellipse")
        }
        .buttonStyle(.plain)
        .disabled(isLoading || favoriteIDsBeingAdded.contains(location.spotID ?? ""))
    }

    private func tvSpotRow(name: String, subtitle: String, symbol: String) -> some View {
        HStack(spacing: 16) {
            Image(systemName: symbol)
                .font(.title3)
                .frame(width: 30)
            VStack(alignment: .leading, spacing: 3) {
                Text(name).font(.title3)
                if !subtitle.isEmpty {
                    Text(subtitle).font(.body).foregroundStyle(.secondary)
                }
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.right")
                .font(.caption.weight(.bold))
                .foregroundStyle(.tertiary)
        }
        .padding(.horizontal, 20)
        .frame(height: 76)
        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
#endif

    private var trimmedQuery: String { query.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var isSearching: Bool { !trimmedQuery.isEmpty }
    private var visibleSavedLocations: [SavedMapLocation] { isProUser ? savedLocations : savedLocations.filter { $0.spotID != nil } }

    private var currentKey: String {
        if let coordinate = environment.selectedSpotStore.selectedCoordinate {
            return PendingLocation.coordinateKey(latitude: coordinate.latitude, longitude: coordinate.longitude)
        }
        return PendingLocation.spotKey(environment.selectedSpotStore.load())
    }

    private var selectedKey: String { pending?.key ?? currentLocation?.key ?? currentKey }
    private var canApply: Bool { pending != nil && !isApplying }

    private var favoriteKeys: Set<String> { Set(favoriteSpots.compactMap { $0.identifier.map(PendingLocation.spotKey) }) }
    private var savedKeys: Set<String> { Set(visibleSavedLocations.map { PendingLocation(saved: $0).key }) }

    private enum SavedStatus { case favorite, mapLocation, new }

    private func status(of location: PendingLocation) -> SavedStatus {
        if favoriteKeys.contains(location.key) { return .favorite }
        if savedKeys.contains(location.key) { return .mapLocation }
        return .new
    }

    private var savedMatches: [SavedMapLocation] {
        visibleSavedLocations.filter {
            $0.name.localizedStandardContains(trimmedQuery)
                || ($0.placeDescription ?? "").localizedStandardContains(trimmedQuery)
                || ($0.spotID ?? "") == trimmedQuery
        }
    }

    private var favoriteMatches: [SpotOwner] {
        favoriteSpots.filter {
            ($0.name ?? "").localizedStandardContains(trimmedQuery)
                || ($0.countryName ?? "").localizedStandardContains(trimmedQuery)
                || ($0.identifier ?? "") == trimmedQuery
        }
    }

    private var discoveredSpots: [SpotOwner] {
        guard spotsQuery == trimmedQuery else { return [] }
        let known = favoriteKeys.union(savedKeys)
        return spots.filter { !known.contains(PendingLocation.spotKey($0.identifier ?? "")) }
    }

    private var discoveredPlaces: [PendingLocation] {
        placesQuery == trimmedQuery ? placeResults : []
    }

    private var isNumericQuery: Bool { trimmedQuery.allSatisfy(\.isNumber) }

    private var shownInBar: PendingLocation? {
        guard purpose == .chooseLocation else { return nil }
        return pending ?? currentLocation
    }

    private var selectionList: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if purpose == .chooseLocation {
                    Picker("Show", selection: $filter) {
                        ForEach(LocationFilter.allCases) { filter in
                            Text(filter.title).tag(filter)
                        }
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                }
                if isSearching {
                    searchResults
                } else {
                    browseContent
                }
                if isLoading {
                    ProgressView(isSearching ? "Searching spots…" : "Finding your location…")
                        .frame(maxWidth: .infinity)
                }
                if let errorMessage, shownInBar == nil {
                    errorLabel(errorMessage)
                }
            }
            .padding(16)
            .animation(.easeInOut(duration: 0.2), value: filter)
        }
#if os(iOS)
        .scrollDismissesKeyboard(.immediately)
#endif
        .safeAreaInset(edge: .bottom) {
            if let shown = shownInBar {
                confirmationBar(for: shown)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
    }

    private func errorLabel(_ message: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Label(message, systemImage: "exclamationmark.triangle")
                .font(.footnote)
                .foregroundStyle(.secondary)
#if os(iOS) || os(macOS) || os(visionOS)
            if DeviceLocationError.isLocationMessage(message), let url = DeviceLocationError.settingsURL {
                Link(destination: url) {
                    Label("Open System Settings".localized, systemImage: "gear")
                        .font(.footnote.weight(.semibold))
                }
            }
#endif
        }
    }

    private func confirmationBar(for location: PendingLocation) -> some View {
        let status = status(of: location)
        let saveOption = saveOption(for: location, status: status)
        return VStack(alignment: .leading, spacing: 10) {
            Text(barCaption(for: location, status: status))
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
                .textCase(.uppercase)
            HStack(spacing: 12) {
                Image(systemName: "checkmark.circle.fill")
                    .font(.title3)
                    .foregroundStyle(Color.accentColor)
                VStack(alignment: .leading, spacing: 2) {
                    Text(location.title)
                        .font(.headline)
                        .lineLimit(1)
                    if !location.subtitle.isEmpty {
                        Text(location.subtitle)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                    statusLabel(status)
                }
                Spacer(minLength: 8)
                Button(action: commit) {
                    Group {
                        if isApplying {
                            ProgressView().tint(.white)
                        } else {
                            Text("Done")
                        }
                    }
                    .font(.headline)
                    .foregroundStyle(.white)
                    .padding(.horizontal, 22)
                    .padding(.vertical, 10)
                    .background(Color.accentColor, in: Capsule())
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)
#if !os(tvOS)
                .keyboardShortcut(.defaultAction)
#endif
                .disabled(isApplying)
            }
            if let saveOption {
                Divider()
                Toggle(isOn: $savesNewLocation) {
                    Label(saveOption.title, systemImage: saveOption.symbol)
                        .font(.subheadline)
                }
                Text(saveOption.footnote)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            if let errorMessage {
                errorLabel(errorMessage)
            }
        }
        .padding(14)
        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(Color.primary.opacity(0.08))
        }
        .padding(.horizontal, 12)
        .padding(.bottom, 8)
    }

    private func barCaption(for location: PendingLocation, status: SavedStatus) -> LocalizedStringKey {
        if status != .new { return "Selected location" }
        switch location.kind {
        case .result: return "New Windguru spot"
        case .place: return "Geographic place"
        case .currentLocation: return "Current location"
        case .saved, .favorite: return "Selected location"
        }
    }

    @ViewBuilder
    private func statusLabel(_ status: SavedStatus) -> some View {
        switch status {
        case .favorite:
            Label("Saved favorite", systemImage: "star.fill")
                .font(.caption)
                .foregroundStyle(.secondary)
        case .mapLocation:
            Label("Saved location", systemImage: "bookmark.fill")
                .font(.caption)
                .foregroundStyle(.secondary)
        case .new:
            Text("Not in your saved locations")
                .font(.caption)
                .foregroundStyle(Color.accentColor)
        }
    }

    private struct SaveOption {
        let title: LocalizedStringKey
        let symbol: String
        let footnote: LocalizedStringKey
    }

    private func saveOption(for location: PendingLocation, status: SavedStatus) -> SaveOption? {
        guard status == .new, location.key == pending?.key else { return nil }
        switch location.kind {
        case .result where !username.isEmpty && account.password != nil:
            return SaveOption(
                title: "Also save to Favorites",
                symbol: "star",
                footnote: "View this forecast without saving the location, or add it to your favorites."
            )
        case .place where isProUser:
            return SaveOption(
                title: "Also save to Map locations",
                symbol: "bookmark",
                footnote: "View this forecast without saving the location, or keep it in your map locations."
            )
        default:
            return nil
        }
    }

    private func commit() {
        guard pending != nil else {
            dismiss()
            return
        }
        applyPending()
    }

    @ViewBuilder
    private var quickActions: some View {
        if isProUser {
            HStack(spacing: 10) {
                quickActionTile(title: "Current location", subtitle: "Use GPS", symbol: "location.fill") {
                    Task { await searchCurrentLocation() }
                }
                .disabled(isLoading)
                quickActionTile(title: "Pick on map", subtitle: "Any coordinate", symbol: "map") {
                    showsMap = true
                }
            }
        } else {
            Text("Search a Windguru spot or type its ID. Sign in with Windguru PRO to use your current location or any coordinate.")
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
    }

    private func quickActionTile(title: LocalizedStringKey, subtitle: LocalizedStringKey, symbol: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                Image(systemName: symbol)
                    .font(.title3)
                Text(title)
                    .font(.headline)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            .foregroundStyle(Color.accentColor)
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.accentColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private var browseContent: some View {
        if purpose == .addFavorite {
            quickActions
        } else {
            switch filter {
            case .discover:
                quickActions
                VStack(alignment: .leading, spacing: 6) {
                    Label("Discover new forecasts", systemImage: "globe")
                        .font(.headline)
                    Text("Search a city, a Windguru spot or its ID. Viewing a forecast doesn’t save the location.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .padding(.top, 4)
            case .all:
                quickActions
                savedContent
            case .favorites, .mapSpots:
                savedContent
            }
        }
    }

    @ViewBuilder
    private var savedContent: some View {
        let locations = filter == .favorites ? [] : visibleSavedLocations
        let favorites = filter == .mapSpots ? [SpotOwner]() : favoriteSpots
        HStack {
            Text("\(locations.count + favorites.count) saved locations")
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Spacer()
            Button("Manage") { showsManage = true }
                .font(.subheadline.weight(.semibold))
                .buttonStyle(.borderless)
        }
        if !locations.isEmpty {
            sectionHeader("Map locations", symbol: "mappin.circle", count: locations.count)
            ForEach(locations) { location in
                locationRow(PendingLocation(saved: location), symbol: "mappin.circle")
                    .contextMenu { savedLocationMenu(location) }
            }
        }
        if filter != .mapSpots, isLoadingFavorites {
            ProgressView("Loading favorites…").frame(maxWidth: .infinity)
        } else if filter != .mapSpots, let favoritesErrorMessage {
            Text(favoritesErrorMessage).font(.footnote).foregroundStyle(.secondary)
        } else if !favorites.isEmpty {
            sectionHeader("Favorites", symbol: "star", count: favorites.count)
            ForEach(favorites, id: \.favoriteRowID) { spot in
                locationRow(PendingLocation(favorite: spot), symbol: "star")
                    .disabled(favoriteIDsBeingRemoved.contains(spot.identifier ?? ""))
                    .contextMenu {
                        Button("Remove from Favorites", systemImage: "star.slash", role: .destructive) {
                            Task { await removeFavorite(spot) }
                        }
                    }
            }
        } else if locations.isEmpty, !isLoadingFavorites {
            noMatches
        }
    }

    @ViewBuilder
    private func savedLocationMenu(_ location: SavedMapLocation) -> some View {
        if !location.isPrimaryLocation {
            Button("Rename", systemImage: "pencil") { beginRenaming(location) }
        }
        if location.spotID != nil, !location.isPrimaryLocation {
            Button("Move to Favorites", systemImage: "star") {
                Task { await moveToFavorites(location) }
            }
        }
        if !location.isPrimaryLocation {
            Button("Delete", systemImage: "trash", role: .destructive) { delete(location) }
        }
    }

    @ViewBuilder
    private var searchResults: some View {
        let includesLocal = purpose == .chooseLocation && filter != .discover
        let includesRemote = purpose == .addFavorite || filter == .all || filter == .discover
        let saved = includesLocal && filter != .favorites ? savedMatches.map(PendingLocation.init(saved:)) : []
        let favorites = includesLocal && filter != .mapSpots ? favoriteMatches.map(PendingLocation.init(favorite:)) : []
        let local = saved + favorites
        let remoteSpots = includesRemote ? discoveredSpots.map(PendingLocation.init(result:)) : []
        let places = includesRemote && purpose == .chooseLocation ? discoveredPlaces : []
        let loadsSpots = includesRemote && isSearchingSpots
        let loadsPlaces = includesRemote && purpose == .chooseLocation && isSearchingPlaces

        if includesRemote, isNumericQuery {
            sectionHeader("Windguru spot ID", symbol: "number", count: nil)
            Button {
                Task { await chooseSpotID() }
            } label: {
                Label("Open spot #\(trimmedQuery)", systemImage: "arrow.up.right.circle")
                    .frame(maxWidth: .infinity, minHeight: 36, alignment: .leading)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 12)
                    .background(rowBackground(isSelected: false))
            }
            .buttonStyle(.plain)
            .foregroundStyle(Color.accentColor)
            .disabled(isLoading)
        }
        if !local.isEmpty {
            sectionHeader(localSectionTitle, symbol: "bookmark", count: local.count)
            groupedRows(local)
        }
        if loadsSpots || !remoteSpots.isEmpty {
            sectionHeader("Windguru spots", symbol: "globe", count: remoteSpots.count, isLoading: loadsSpots)
            if !remoteSpots.isEmpty {
                groupedRows(remoteSpots)
            }
        }
        if loadsPlaces || !places.isEmpty {
            sectionHeader("Geographic places", symbol: "mappin.and.ellipse", count: places.count, isLoading: loadsPlaces)
            if !places.isEmpty {
                groupedRows(places)
            }
        }
        if local.isEmpty, remoteSpots.isEmpty, places.isEmpty, !loadsSpots, !loadsPlaces, !isLoading, !(includesRemote && isNumericQuery) {
            noMatches
        }
    }

    private var localSectionTitle: LocalizedStringKey {
        switch filter {
        case .favorites: "Favorites"
        case .mapSpots: "Map locations"
        default: "Your locations"
        }
    }

    private var noMatches: some View {
        VStack(spacing: 6) {
            Image(systemName: "magnifyingglass")
                .font(.title2)
                .foregroundStyle(.secondary)
            Text("No matching locations")
                .font(.headline)
            Text("Try another search or filter.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 32)
    }

    private func sectionHeader(_ title: LocalizedStringKey, symbol: String, count: Int?, isLoading: Bool = false) -> some View {
        HStack {
            Label(title, systemImage: symbol)
                .font(.headline)
            Spacer()
            if isLoading {
                ProgressView()
                    .controlSize(.small)
            } else if let count {
                Text(verbatim: "\(count)")
                    .font(.subheadline.monospacedDigit())
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.top, 4)
    }

    private func rowBackground(isSelected: Bool) -> some View {
        RoundedRectangle(cornerRadius: 14, style: .continuous)
            .fill(isSelected ? Color.accentColor.opacity(0.14) : Color.primary.opacity(0.04))
            .overlay {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .stroke(isSelected ? Color.accentColor : Color.primary.opacity(0.12), lineWidth: isSelected ? 1.5 : 1)
            }
    }

    private func symbol(for location: PendingLocation) -> String {
        switch location.kind {
        case .saved: "mappin.circle"
        case .favorite: "star"
        case .result: "globe"
        case .place: "mappin.and.ellipse"
        case .currentLocation: "location"
        }
    }

    private func groupedRows(_ locations: [PendingLocation]) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(locations.enumerated()), id: \.element.rowID) { index, location in
                compactRow(location, showsDivider: index < locations.count - 1)
            }
        }
        .background(Color.primary.opacity(0.04))
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(Color.primary.opacity(0.12))
        }
    }

    private func compactRow(_ location: PendingLocation, showsDivider: Bool) -> some View {
        let isSelected = purpose == .chooseLocation && location.key == selectedKey
        return HStack(spacing: 10) {
            Button {
                choose(location)
            } label: {
                LocationSelectionLabel(
                    title: location.title,
                    subtitle: location.subtitle,
                    symbol: symbol(for: location),
                    isFavorite: status(of: location) == .favorite,
                    isSelected: isSelected
                )
                .frame(maxHeight: .infinity)
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(isSelected ? .isSelected : [])

            LocationMapButton(locationName: location.title) {
                Task { await preview(location) }
            }
        }
        .padding(.horizontal, 12)
        .frame(minHeight: 60)
        .background(isSelected ? Color.accentColor.opacity(0.14) : Color.clear)
        .overlay(alignment: .bottom) {
            if showsDivider {
                Divider().padding(.leading, 48)
            }
        }
        .disabled(isLoading || isApplying)
    }

    private func locationRow(_ location: PendingLocation, symbol: String) -> some View {
        let isSelected = purpose == .chooseLocation && location.key == selectedKey
        return HStack(spacing: 12) {
            Button {
                choose(location)
            } label: {
                LocationSelectionLabel(
                    title: location.title,
                    subtitle: location.subtitle,
                    symbol: symbol,
                    isFavorite: status(of: location) == .favorite,
                    isSelected: isSelected
                )
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(isSelected ? .isSelected : [])

            LocationMapButton(locationName: location.title) {
                Task { await preview(location) }
            }
        }
        .padding(.horizontal, 14)
        .frame(minHeight: 60)
        .background(LocationSelectionBackground(isSelected: isSelected))
        .disabled(isLoading || isApplying)
    }

    private var mapPreview: some View {
        let shown = previewLocation ?? pending ?? currentLocation
        return Map(position: $mapPosition) {
            if let shown, let coordinate = shown.coordinate ?? shown.spotID.flatMap({ coordinatesBySpotID[$0] }) {
                Marker(shown.title, coordinate: coordinate)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(alignment: .bottom) {
            if let shown {
                VStack(alignment: .leading, spacing: 4) {
                    Text(shown.title).font(.headline)
                    if !shown.subtitle.isEmpty {
                        Text(shown.subtitle).font(.subheadline).foregroundStyle(.secondary)
                    }
                    if shown.key == selectedKey {
                        Label("Selected location", systemImage: "checkmark")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(Color.accentColor)
                    }
                }
                .padding(14)
                .frame(maxWidth: 320, alignment: .leading)
                .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .padding(16)
            }
        }
        .overlay {
            if shown == nil {
                ContentUnavailableView("Select a location", systemImage: "map", description: Text("Its position appears here."))
            }
        }
    }

    private var manageSheet: some View {
        NavigationStack {
            List {
                if !visibleSavedLocations.isEmpty {
                    Section("Map locations") {
                        ForEach(savedLocations) { location in
                            if isProUser || location.spotID != nil {
                                manageRow(location)
                                    .deleteDisabled(location.isPrimaryLocation)
                                    .moveDisabled(location.isPrimaryLocation)
                            }
                        }
                        .onDelete(perform: delete)
                        .onMove(perform: move)
                    }
                }
                if !favoriteSpots.isEmpty {
                    Section("Favorites") {
                        ForEach(favoriteSpots.indices, id: \.self) { index in
                            let spot = favoriteSpots[index]
                            VStack(alignment: .leading, spacing: 2) {
                                Text(spot.name ?? spot.displayName)
                                Text(PendingLocation(favorite: spot).subtitle)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            .contextMenu {
                                Button("Remove from Favorites", systemImage: "star.slash", role: .destructive) {
                                    Task { await removeFavorite(spot) }
                                }
                            }
                        }
                        .onDelete(perform: removeFavorites)
                    }
                }
            }
            .navigationTitle("Manage locations")
#if !os(macOS)
            .environment(\.editMode, $editMode)
#endif
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { showsManage = false }
                }
            }
        }
#if os(macOS)
        .frame(minWidth: 420, minHeight: 480)
#endif
    }

    private func manageRow(_ location: SavedMapLocation) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(location.name)
                Text(PendingLocation(saved: location).subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 8)
            if !location.isPrimaryLocation {
                Button("Rename \(location.name)", systemImage: "pencil") { beginRenaming(location) }
                    .labelStyle(.iconOnly)
                    .buttonStyle(.borderless)
            }
            if location.spotID != nil, !location.isPrimaryLocation {
                Button("Move \(location.name) to Favorites", systemImage: "star") {
                    Task { await moveToFavorites(location) }
                }
                .labelStyle(.iconOnly)
                .buttonStyle(.borderless)
                .disabled(favoriteIDsBeingAdded.contains(location.spotID ?? ""))
            }
        }
        .contextMenu { savedLocationMenu(location) }
    }

    private func choose(_ location: PendingLocation) {
        if purpose == .addFavorite {
            if case .result(let spot) = location.kind {
                Task { await selectSpot(spot) }
            }
            return
        }
        isSearchFocused = false
        if location.key != pending?.key {
            savesNewLocation = false
        }
        errorMessage = nil
        withAnimation(.easeInOut(duration: 0.2)) {
            pending = location
            previewLocation = nil
        }
        Task { await focusMap(on: location) }
    }

    @MainActor
    private func preview(_ location: PendingLocation) async {
        guard let coordinate = await coordinate(for: location) else {
            errorMessage = "This location has no map position."
            return
        }
        previewLocation = location
        mapPosition = .region(MKCoordinateRegion(center: coordinate, latitudinalMeters: 30_000, longitudinalMeters: 30_000))
        if !usesSplitLayout {
            mapCoordinateToShow = coordinate
        }
    }

    @MainActor
    private func showCurrentLocationOnMap() async {
        guard purpose == .chooseLocation else { return }
        let key = currentKey
        let location: PendingLocation
        if let coordinate = environment.selectedSpotStore.selectedCoordinate {
            if let saved = savedLocations.first(where: { PendingLocation(saved: $0).key == key }) {
                location = PendingLocation(saved: saved)
            } else {
                location = PendingLocation(
                    place: CLLocationCoordinate2D(latitude: coordinate.latitude, longitude: coordinate.longitude),
                    name: coordinate.locationName ?? String(localized: "Selected map location"),
                    subtitle: ""
                )
            }
        } else if let saved = savedLocations.first(where: { PendingLocation(saved: $0).key == key }) {
            location = PendingLocation(saved: saved)
        } else if let favorite = favoriteSpots.first(where: { PendingLocation(favorite: $0).key == key }) {
            location = PendingLocation(favorite: favorite)
        } else {
            let spotID = environment.selectedSpotStore.load()
            guard let info = try? await viewModel.spotInfo(spotID), let coordinate = info.location?.coordinate else { return }
            coordinatesBySpotID[spotID] = coordinate
            location = PendingLocation(saved: SavedMapLocation(
                name: info.name ?? "Windguru spot",
                coordinate: coordinate,
                spotID: spotID,
                placeDescription: info.countryName
            ))
        }
        currentLocation = location
        guard let coordinate = await coordinate(for: location) else { return }
        mapPosition = .region(MKCoordinateRegion(center: coordinate, latitudinalMeters: 30_000, longitudinalMeters: 30_000))
    }

    @MainActor
    private func focusMap(on location: PendingLocation) async {
        guard let coordinate = await coordinate(for: location) else { return }
        withAnimation(.easeInOut(duration: 0.4)) {
            mapPosition = .region(MKCoordinateRegion(center: coordinate, latitudinalMeters: 30_000, longitudinalMeters: 30_000))
        }
    }

    @MainActor
    private func coordinate(for location: PendingLocation) async -> CLLocationCoordinate2D? {
        if let coordinate = location.coordinate { return coordinate }
        guard let spotID = location.spotID else { return nil }
        if let cached = coordinatesBySpotID[spotID] { return cached }
        guard let coordinate = try? await viewModel.spotInfo(spotID)?.location?.coordinate else { return nil }
        coordinatesBySpotID[spotID] = coordinate
        return coordinate
    }

    private func applyPending() {
        guard let pending, canApply else { return }
        isApplying = true
        switch pending.kind {
        case .saved(let location):
            selectSavedLocation(location)
        case .favorite(let spot):
            clearCurrentLocationMode()
            onFavoriteSelected(spot)
        case .result(let spot):
            clearCurrentLocationMode()
            let savesFavorite = savesNewLocation && status(of: pending) == .new
            Task {
                if savesFavorite, let spotID = spot.identifier {
                    guard await saveFavorite(spotID) else {
                        isApplying = false
                        return
                    }
                }
                onSpotSelected(spot)
            }
        case .currentLocation(let coordinate, let name):
            environment.selectedSpotStore.saveUsesCurrentLocation(true)
            onCoordinateSelected(coordinate, name)
        case .place(let coordinate, _):
            let savesLocation = savesNewLocation && isProUser && status(of: pending) == .new
            Task {
                if savesLocation {
                    await saveMapCoordinate(coordinate)
                } else {
                    await selectMapCoordinate(coordinate)
                }
                isApplying = false
            }
        }
    }

    @MainActor
    private func searchAsYouType() async {
        let term = trimmedQuery
        errorMessage = nil
        let runsRemote = term.count >= 2 && !term.allSatisfy(\.isNumber)
        isSearchingSpots = runsRemote
        isSearchingPlaces = runsRemote && purpose == .chooseLocation
        guard runsRemote else { return }
        try? await Task.sleep(for: .milliseconds(350))
        guard !Task.isCancelled, term == trimmedQuery else { return }
        await runRemoteSearch(term)
    }

    @MainActor
    private func submitSearchField() async {
        let term = trimmedQuery
        guard !term.isEmpty else { return }
        if term.allSatisfy(\.isNumber) {
            await chooseSpotID()
        } else {
            isSearchingSpots = true
            isSearchingPlaces = purpose == .chooseLocation
            await runRemoteSearch(term)
        }
    }

    @MainActor
    private func runRemoteSearch(_ term: String) async {
        if purpose == .chooseLocation {
            Task { await searchPlaces(term) }
        }
        do {
            let results = try await viewModel.searchSpots(term)?.allSpots ?? []
            guard term == trimmedQuery else { return }
            spots = results
            spotsQuery = term
        } catch {
            guard term == trimmedQuery else { return }
            spots = []
            spotsQuery = term
            if !(error is CancellationError), (error as? URLError)?.code != .cancelled {
                errorMessage = error.localizedDescription
            }
        }
        isSearchingSpots = false
    }

    @MainActor
    private func searchPlaces(_ term: String) async {
        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = term
        request.resultTypes = [.address, .pointOfInterest]
        let response = try? await MKLocalSearch(request: request).start()
        guard term == trimmedQuery else { return }
        placesQuery = term
        placeResults = (response?.mapItems ?? []).prefix(5).map { item in
            PendingLocation(
                place: item.location.coordinate,
                name: item.name ?? term,
                subtitle: item.address?.shortAddress ?? ""
            )
        }
        isSearchingPlaces = false
    }

    @MainActor
    private func chooseSpotID() async {
        guard purpose == .chooseLocation else {
            await openSpotID()
            return
        }
        let spotID = trimmedQuery
        guard !spotID.isEmpty, spotID.allSatisfy(\.isNumber) else { return }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }
        do {
            guard let info = try await viewModel.spotInfo(spotID),
                  let spot = try SpotOwner(map: [
                    "id_spot": spotID,
                    "spotname": info.name ?? "Windguru spot",
                    "country": info.countryName ?? ""
                  ]) else { throw DeviceLocationError.noWindguruSpot }
            if let coordinate = info.location?.coordinate {
                coordinatesBySpotID[spotID] = coordinate
            }
            let location = favoriteSpots.first { $0.identifier == spotID }.map(PendingLocation.init(favorite:))
                ?? savedLocations.first { $0.spotID == spotID }.map(PendingLocation.init(saved:))
                ?? PendingLocation(result: spot)
            choose(location)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func saveFavorite(_ spotID: String) async -> Bool {
        guard !username.isEmpty, let password = account.password else {
            errorMessage = "Sign in to add Windguru favorites."
            return false
        }
        favoriteIDsBeingAdded.insert(spotID)
        defer { favoriteIDsBeingAdded.remove(spotID) }
        do {
            _ = try await viewModel.addFavorite(spotID: spotID, username: username, password: password)
            return true
        } catch {
            errorMessage = "Couldn’t add this spot to Favorites."
            return false
        }
    }

    @MainActor
    private func loadFavorites() async {
        guard !username.isEmpty,
              let password = account.password else {
            return
        }

        isLoadingFavorites = true
        favoritesErrorMessage = nil
        defer { isLoadingFavorites = false }
        do {
            favoriteSpots = try await viewModel.favorites(username: username, password: password)?.allSpots ?? []
        } catch {
            favoritesErrorMessage = "Favorites are unavailable right now."
        }
    }

    private func removeFavorites(at offsets: IndexSet) {
        let spotsToRemove = offsets.map { favoriteSpots[$0] }
        for spot in spotsToRemove {
            Task { await removeFavorite(spot) }
        }
    }

    @MainActor
    private func removeFavorite(_ spot: SpotOwner) async {
        guard let identifier = spot.identifier,
              !username.isEmpty,
              let password = account.password else {
            return
        }
        favoriteIDsBeingRemoved.insert(identifier)
        defer { favoriteIDsBeingRemoved.remove(identifier) }
        do {
            _ = try await viewModel.removeFavorite(spotID: identifier, username: username, password: password)
            favoriteSpots.removeAll { $0.identifier == identifier }
        } catch {
            favoritesErrorMessage = "Couldn’t remove this favorite."
        }
    }

    @MainActor
    private func moveToFavorites(_ location: SavedMapLocation) async {
        guard !location.isPrimaryLocation,
              let spotID = location.spotID,
              !username.isEmpty,
              let password = account.password else {
            return
        }
        favoriteIDsBeingAdded.insert(spotID)
        defer { favoriteIDsBeingAdded.remove(spotID) }
        do {
            _ = try await viewModel.addFavorite(spotID: spotID, username: username, password: password)
            savedLocations.removeAll { $0.id == location.id }
            saveLocations()
            await loadFavorites()
        } catch {
            favoritesErrorMessage = "Couldn’t add this spot to Favorites."
        }
    }

    @MainActor
    private func searchCurrentLocation() async {
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        do {
            let location = try await CurrentLocationProvider().location()
            if purpose == .chooseLocation,
               !username.isEmpty,
               account.password != nil {
                let placeName = try? await placeDescription(for: location)
                let current = PendingLocation(currentLocation: location.coordinate, name: placeName)
                withAnimation(.easeInOut(duration: 0.15)) { pending = current }
                await focusMap(on: current)
                return
            }
            guard let searchTerm = try await searchTerm(for: location) else {
                throw DeviceLocationError.noPlacemark
            }
            query = searchTerm
            spots = try await viewModel.searchSpots(searchTerm)?.allSpots ?? []
            spotsQuery = searchTerm
            guard let closestSpot = spots.first else { throw DeviceLocationError.noWindguruSpot }
            if purpose == .chooseLocation {
                environment.selectedSpotStore.saveUsesCurrentLocation(true)
            }
            await selectSpot(closestSpot)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func search() async {
        let searchTerm = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !searchTerm.isEmpty else { return }

        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        do {
            let results = try await viewModel.searchSpots(searchTerm)?.allSpots ?? []
            guard searchTerm == trimmedQuery else { return }
            spots = results
            spotsQuery = searchTerm
        } catch {
            guard searchTerm == trimmedQuery else { return }
            spots = []
            spotsQuery = searchTerm
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func submitSearch() async {
        await search()
    }

    @MainActor
    private func openSpotID() async {
        let spotID = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !spotID.isEmpty, spotID.allSatisfy(\.isNumber) else { return }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }
        do {
            guard let info = try await viewModel.spotInfo(spotID) else { throw DeviceLocationError.noWindguruSpot }
            if let coordinate = info.location?.coordinate {
                appendSavedLocation(SavedMapLocation(
                    name: info.name ?? "Windguru spot",
                    coordinate: coordinate,
                    spotID: spotID,
                    placeDescription: info.countryName
                ))
            }
            if purpose == .addFavorite {
                guard let spot = try SpotOwner(map: [
                    "id_spot": spotID,
                    "spotname": info.name ?? "Windguru spot",
                    "country": info.countryName ?? ""
                ]) else { throw DeviceLocationError.noWindguruSpot }
                await addFavorite(spot)
            } else {
                clearCurrentLocationMode()
                onSpotIDSelected(spotID)
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func selectSavedLocation(_ location: SavedMapLocation) {
        clearCurrentLocationMode()
        if let spotID = location.spotID, spotID != "0" {
            onSpotIDSelected(spotID)
        } else {
            onCoordinateSelected(
                location.coordinate,
                location.placeDescription?.isEmpty == false ? location.placeDescription : location.name
            )
        }
    }

    @MainActor
    private func selectMapCoordinate(_ coordinate: CLLocationCoordinate2D) async {
        if purpose == .chooseLocation, isProUser,
           !username.isEmpty,
           account.password != nil {
            let location = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
            let placeName = try? await placeDescription(for: location)
            clearCurrentLocationMode()
            onCoordinateSelected(coordinate, placeName)
            return
        }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }
        do {
            let location = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
            guard let term = try await searchTerm(for: location) else { throw DeviceLocationError.noPlacemark }
            guard let spot = try await spotForMapCoordinate(coordinate, placeName: term) else {
                throw DeviceLocationError.noWindguruSpot
            }
            clearCurrentLocationMode()
            await selectSpot(spot)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func saveMapCoordinate(_ coordinate: CLLocationCoordinate2D) async {
        var name = "Selected map location"
        var resolvedPlaceDescription: String?
        var spotID: String?
        var savedCoordinate = coordinate
        do {
            let location = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
            resolvedPlaceDescription = try await placeDescription(for: location)
            guard let term = try await searchTerm(for: location) else { return }
            if let spot = try await spotForMapCoordinate(coordinate, placeName: term) {
                name = spot.name ?? name
                spotID = spot.identifier
                resolvedPlaceDescription = spot.countryName ?? resolvedPlaceDescription
                if let spotID,
                   let spotCoordinate = try await viewModel.spotInfo(spotID)?.location?.coordinate {
                    savedCoordinate = spotCoordinate
                }
            }
        } catch {
            // The coordinate remains usable even if a public spot cannot be resolved.
        }
        let isCoordinateOnly = spotID == nil || spotID == "0"
        let savedLocation = SavedMapLocation(
            name: isCoordinateOnly ? (resolvedPlaceDescription ?? name) : name,
            coordinate: savedCoordinate,
            spotID: isCoordinateOnly ? nil : spotID,
            placeDescription: isCoordinateOnly ? nil : resolvedPlaceDescription
        )
        appendSavedLocation(savedLocation)

        clearCurrentLocationMode()
        if let spotID, spotID != "0" {
            onSpotIDSelected(spotID)
        } else {
            onCoordinateSelected(
                savedLocation.coordinate,
                savedLocation.placeDescription?.isEmpty == false
                    ? savedLocation.placeDescription
                    : savedLocation.name
            )
        }
    }

    @MainActor
    private func clearCurrentLocationMode() {
        guard purpose == .chooseLocation else { return }
        environment.selectedSpotStore.saveUsesCurrentLocation(false)
    }

    @MainActor
    private func selectSpot(_ spot: SpotOwner) async {
        if purpose == .addFavorite {
            await addFavorite(spot)
            return
        }
#if os(tvOS)
        if let identifier = spot.identifier,
           let spotInfo = try? await viewModel.spotInfo(identifier),
           let coordinate = spotInfo.location?.coordinate {
            appendSavedLocation(SavedMapLocation(
                name: spot.name ?? "Windguru spot",
                coordinate: coordinate,
                spotID: identifier,
                placeDescription: spot.countryName
            ))
        }
#endif
        onSpotSelected(spot)
    }

    @MainActor
    private func addFavorite(_ spot: SpotOwner) async {
        guard let spotID = spot.identifier,
              !username.isEmpty,
              let password = account.password else {
            errorMessage = "Sign in to add Windguru favorites."
            return
        }

        favoriteIDsBeingAdded.insert(spotID)
        defer { favoriteIDsBeingAdded.remove(spotID) }
        do {
            _ = try await viewModel.addFavorite(spotID: spotID, username: username, password: password)
            onFavoriteAdded()
            dismiss()
        } catch {
            errorMessage = "Couldn’t add this spot to Favorites."
        }
    }

    private func beginRenaming(_ location: SavedMapLocation) {
        locationToRename = location
        renamedLocation = location.name
    }

    private func renameLocation() {
        guard let locationToRename,
              let index = savedLocations.firstIndex(where: { $0.id == locationToRename.id }) else { return }
        savedLocations[index].name = renamedLocation.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? locationToRename.name : renamedLocation
        self.locationToRename = nil
        saveLocations()
    }

    private func delete(_ offsets: IndexSet) {
        let idsToDelete = Set(offsets.map { savedLocations[$0].id })
        savedLocations.removeAll { idsToDelete.contains($0.id) && !$0.isPrimaryLocation }
        saveLocations()
    }

    private func delete(_ location: SavedMapLocation) {
        guard !location.isPrimaryLocation else { return }
        savedLocations.removeAll { $0.id == location.id }
        saveLocations()
    }

    private func move(from source: IndexSet, to destination: Int) {
        savedLocations.move(fromOffsets: source, toOffset: destination)
        saveLocations()
    }

    private func saveLocations() {
        viewModel.saveLocations()
    }

    private func appendSavedLocation(_ location: SavedMapLocation) {
        guard !savedLocations.contains(where: { SavedMapLocationStore.isSameLocation($0, location) }) else { return }
        savedLocations.append(location)
        saveLocations()
    }

    @MainActor
    private func showMap(for spot: SpotOwner) async {
        guard let spotID = spot.identifier,
              let coordinate = try? await viewModel.spotInfo(spotID)?.location?.coordinate else {
            errorMessage = "This favorite has no map location."
            return
        }
        mapCoordinateToShow = coordinate
    }

    @MainActor
    private func spotForMapCoordinate(
        _ coordinate: CLLocationCoordinate2D,
        placeName: String
    ) async throws -> SpotOwner? {
        let placeMatches = (try? await viewModel.searchSpots(placeName))?.allSpots ?? []
        let matches: [SpotOwner]
        if placeMatches.isEmpty {
            let coordinateQuery = "\(coordinate.latitude),\(coordinate.longitude)"
            matches = (try? await viewModel.searchSpots(coordinateQuery))?.allSpots ?? []
        } else {
            matches = placeMatches
        }

        var nearest: (spot: SpotOwner, distance: CLLocationDistance)?
        for spot in matches.prefix(12) {
            guard let spotID = spot.identifier,
                  let spotCoordinate = try? await viewModel.spotInfo(spotID)?.location?.coordinate else {
                continue
            }
            let distance = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
                .distance(from: CLLocation(latitude: spotCoordinate.latitude, longitude: spotCoordinate.longitude))
            if nearest == nil || distance < nearest!.distance {
                nearest = (spot, distance)
            }
        }
        return nearest?.spot ?? bestSpot(in: matches, matching: placeName)
    }

    private func bestSpot(in spots: [SpotOwner], matching searchTerm: String) -> SpotOwner? {
        let normalizedTerm = searchTerm.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return spots.first(where: {
            $0.name?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() == normalizedTerm
        }) ?? spots.first
    }

    private func searchTerm(for location: CLLocation) async throws -> String? {
        try await resolvePlaceSearchTerm(for: location)
    }

    private func placeDescription(for location: CLLocation) async throws -> String? {
        try await resolvePlaceDescription(for: location)
    }
}

private enum LocationFilter: String, CaseIterable, Identifiable {
    case all, favorites, mapSpots, discover

    var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .all: "All"
        case .favorites: "Favorites"
        case .mapSpots: "Map spots"
        case .discover: "Discover"
        }
    }
}

private struct PendingLocation: Identifiable {
    enum Kind {
        case saved(SavedMapLocation)
        case favorite(SpotOwner)
        case result(SpotOwner)
        case currentLocation(CLLocationCoordinate2D, String?)
        case place(CLLocationCoordinate2D, String)

    }

    let key: String
    let title: String
    let subtitle: String
    let coordinate: CLLocationCoordinate2D?
    let spotID: String?
    let kind: Kind

    var id: String { key }

    var rowID: String {
        switch kind {
        case .saved(let location): "saved:\(location.id)"
        case .favorite: "favorite:\(key)"
        case .result: "result:\(key)"
        case .currentLocation: "current:\(key)"
        case .place: "place:\(key):\(title)"
        }
    }

    static func spotKey(_ spotID: String) -> String { "spot:\(spotID)" }

    static func coordinateKey(latitude: Double, longitude: Double) -> String {
        "coord:\((latitude * 1_000).rounded() / 1_000),\((longitude * 1_000).rounded() / 1_000)"
    }

    private static func detail(_ parts: [String?]) -> String {
        parts.compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }.joined(separator: " · ")
    }

    init(saved location: SavedMapLocation) {
        let hasSpot = location.spotID != nil && location.spotID != "0"
        key = hasSpot ? Self.spotKey(location.spotID!) : Self.coordinateKey(latitude: location.latitude, longitude: location.longitude)
        let parts = location.name.split(separator: ",", maxSplits: 1).map { $0.trimmingCharacters(in: .whitespaces) }
        if hasSpot {
            title = location.name
            subtitle = Self.detail([location.placeDescription, "#\(location.spotID!)"])
        } else {
            title = parts.first ?? location.name
            subtitle = parts.count > 1 ? parts[1] : location.coordinateText
        }
        coordinate = location.coordinate
        spotID = hasSpot ? location.spotID : nil
        kind = .saved(location)
    }

    init(favorite spot: SpotOwner) {
        key = Self.spotKey(spot.identifier ?? "")
        title = spot.name ?? spot.displayName
        subtitle = Self.detail([spot.countryName, spot.identifier.map { "#\($0)" }])
        coordinate = nil
        spotID = spot.identifier
        kind = .favorite(spot)
    }

    init(result spot: SpotOwner) {
        key = Self.spotKey(spot.identifier ?? "")
        title = spot.name ?? spot.displayName
        subtitle = Self.detail([spot.countryName, spot.identifier.map { "#\($0)" }])
        coordinate = nil
        spotID = spot.identifier
        kind = .result(spot)
    }

    init(currentLocation coordinate: CLLocationCoordinate2D, name: String?) {
        key = Self.coordinateKey(latitude: coordinate.latitude, longitude: coordinate.longitude)
        title = String(localized: "Current location")
        subtitle = name ?? ""
        self.coordinate = coordinate
        spotID = nil
        kind = .currentLocation(coordinate, name)
    }

    init(place coordinate: CLLocationCoordinate2D, name: String, subtitle: String) {
        key = Self.coordinateKey(latitude: coordinate.latitude, longitude: coordinate.longitude)
        title = name
        self.subtitle = subtitle.isEmpty
            ? "\(coordinate.latitude.formatted(.number.precision(.fractionLength(4)))), \(coordinate.longitude.formatted(.number.precision(.fractionLength(4))))"
            : subtitle
        self.coordinate = coordinate
        spotID = nil
        kind = .place(coordinate, name)
    }
}

func resolvePlaceSearchTerm(for location: CLLocation) async throws -> String? {
    guard let request = MKReverseGeocodingRequest(location: location),
          let mapItem = try await request.mapItems.first else {
        return nil
    }
    return mapItem.address?.shortAddress
        ?? mapItem.addressRepresentations?.cityName
        ?? mapItem.address?.fullAddress
}

func resolvePlaceDescription(for location: CLLocation) async throws -> String? {
    guard let request = MKReverseGeocodingRequest(location: location),
          let mapItem = try await request.mapItems.first else {
        return nil
    }
    return mapItem.address?.fullAddress
        ?? mapItem.address?.shortAddress
        ?? mapItem.addressRepresentations?.cityName
}

@MainActor
final class CurrentLocationProvider: NSObject, @preconcurrency CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var continuation: CheckedContinuation<CLLocation, Error>?
    private var timeoutTask: Task<Void, Never>?
    private let timeout: Duration

    init(timeout: Duration = .seconds(15)) {
        self.timeout = timeout
        super.init()
        manager.delegate = self
    }

    func location() async throws -> CLLocation {
        try await withCheckedThrowingContinuation { continuation in
            self.continuation = continuation
            let timeout = timeout
            timeoutTask = Task { [weak self] in
                try? await Task.sleep(for: timeout)
                guard !Task.isCancelled else { return }
                self?.manager.stopUpdatingLocation()
                self?.finish(with: .failure(DeviceLocationError.locationUnavailable))
            }
            requestLocationIfAuthorized()
        }
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        requestLocationIfAuthorized()
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        finish(with: .success(locations.last ?? locations[0]))
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        finish(with: .failure(DeviceLocationError(locationError: error)))
    }

    private func requestLocationIfAuthorized() {
        guard continuation != nil else { return }
        switch manager.authorizationStatus {
        case .notDetermined:
            manager.requestWhenInUseAuthorization()
        case .authorizedAlways, .authorizedWhenInUse:
            manager.requestLocation()
        case .denied, .restricted:
            finish(with: .failure(DeviceLocationError.permissionDenied))
        @unknown default:
            finish(with: .failure(DeviceLocationError.permissionDenied))
        }
    }

    private func finish(with result: Result<CLLocation, Error>) {
        guard let continuation else { return }
        self.continuation = nil
        timeoutTask?.cancel()
        timeoutTask = nil
        continuation.resume(with: result)
    }
}

enum DeviceLocationError: LocalizedError {
    case permissionDenied
    case noPlacemark
    case noWindguruSpot
    case locationUnavailable

    var errorDescription: String? {
        switch self {
        case .locationUnavailable: "Ventus couldn't get your current location. Check that Location Services are on for Ventus in System Settings.".localized
        case .permissionDenied: "Allow location access to use the Device's current location.".localized
        case .noPlacemark: "The current coordinate could not be resolved to a city.".localized
        case .noWindguruSpot: "Windguru has no public spot matching this location.".localized
        }
    }

    init(locationError error: Error) {
        if (error as? CLError)?.code == .denied {
            self = .permissionDenied
        } else {
            self = .locationUnavailable
        }
    }

    static func isLocationMessage(_ message: String) -> Bool {
        message == DeviceLocationError.permissionDenied.errorDescription
            || message == DeviceLocationError.locationUnavailable.errorDescription
    }

    static var settingsURL: URL? {
#if os(macOS)
        URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_LocationServices")
#elseif os(iOS) || os(visionOS)
        URL(string: UIApplication.openSettingsURLString)
#else
        nil
#endif
    }
}

#Preview("Windguru spot picker") {
    WindguruSpotPicker(
        forecastService: ForecastWindguruMockup(),
        account: WindguruAccount(credentialStore: AppEnvironment.preview.windguruCredentialStore),
        environment: .preview,
        onSpotSelected: { _ in },
        onCoordinateSelected: { _, _ in }
    )
}

#if !os(tvOS)
#Preview("Map location picker") {
    MapLocationPicker(environment: .preview, onSelection: { _ in })
}
#endif
#endif

private extension SpotOwner {
    var favoriteRowID: String { identifier ?? name ?? displayName }
}
