#if os(watchOS)
import SwiftUI

struct WatchLocation: Codable, Identifiable, Hashable {
    let spotID: String
    let name: String
    var id: String { spotID }
}

protocol WatchLocationStoring: Sendable {
    func load() -> [WatchLocation]
    func save(_ locations: [WatchLocation])
}

final class WatchLocationStore: WatchLocationStoring, @unchecked Sendable {
    private static let key = "watchSavedWindguruLocations"
    private static let defaultLocations = [WatchLocation(spotID: SavedMapLocationStore.primarySpotID, name: "Bariloche")]

    private let defaults: UserDefaults

    init(defaults: UserDefaults) {
        self.defaults = defaults
    }

    func load() -> [WatchLocation] {
        guard let data = defaults.data(forKey: Self.key),
              let locations = try? JSONDecoder().decode([WatchLocation].self, from: data),
              !locations.isEmpty else { return Self.defaultLocations }
        return locations
    }

    func save(_ locations: [WatchLocation]) {
        defaults.set(try? JSONEncoder().encode(locations), forKey: Self.key)
    }
}

struct WatchLocationPicker: View {
    let locations: [WatchLocation]
    let selectedSpotID: String
    let select: (WatchLocation) -> Void
    let add: (WatchLocation) -> Void

    var body: some View {
        List {
            Section("Locations") {
                ForEach(locations) { location in
                    Button {
                        select(location)
                    } label: {
                        HStack {
                            Label(location.name, systemImage: "mappin.circle")
                            Spacer()
                            if location.spotID == selectedSpotID { Image(systemName: "checkmark").foregroundStyle(.tint) }
                        }
                    }
                }
            }
            HStack {
                Spacer()
                NavigationLink { WatchPlaceSearchView(add: add) } label: { Image(systemName: "plus.circle.fill").font(.title3) }
                    .accessibilityLabel("Search and add a place")
                Spacer()
            }
        }
        .navigationTitle("Location")
        .forecastAccessibilityContainer(
            "Watch locations",
            hint: "Select a saved location or search places by name.",
            identifier: "watch.locations"
        )
    }
}

private struct WatchPlaceSearchView: View {
    @Environment(\.dismiss) private var dismiss
    var provider: any ForecastProviding = OpenMeteoForecastService()
    @State private var query = ""
    @State private var results = [ForecastLocation]()
    @State private var isSearching = false
    @State private var errorMessage: String?
    let add: (WatchLocation) -> Void

    var body: some View {
        List {
            Section("Search places") {
                TextField("Place name", text: $query)
                    .onSubmit { Task { await search() } }
                Button("Search", systemImage: "magnifyingglass") {
                    Task { await search() }
                }
                .disabled(query.trimmingCharacters(in: .whitespacesAndNewlines).count < 2 || isSearching)
                if isSearching { ProgressView("Searching places…") }
                if let errorMessage { Text(LocalizedStringKey(errorMessage)).font(.footnote).foregroundStyle(.red) }
            }

            if !results.isEmpty {
                Section("Results") {
                    ForEach(results, id: \.id) { place in
                        Button {
                            add(WatchLocation(spotID: place.id, name: place.name))
                            dismiss()
                        } label: {
                            VStack(alignment: .leading) {
                                Text(place.name)
                                Text(place.subtitle).font(.caption).foregroundStyle(.secondary)
                            }
                        }
                    }
                }
            }
        }
        .navigationTitle("Add location")
    }

    @MainActor
    private func search() async {
        let searchTerm = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard searchTerm.count >= 2 else { return }
        isSearching = true
        errorMessage = nil
        defer { isSearching = false }
        do {
            results = try await provider.searchPlaces(searchTerm)
            if results.isEmpty { errorMessage = "No places found." }
        } catch {
            results = []
            errorMessage = "Couldn’t search places."
        }
    }
}
#endif
