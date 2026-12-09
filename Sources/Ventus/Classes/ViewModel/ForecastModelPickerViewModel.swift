//
//  ForecastModelPickerViewModel.swift
//  Ventus package
//
//  Created by Javier Fuchs on 07/30/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if !os(watchOS)
import Combine
import Foundation

@MainActor
final class ForecastModelPickerViewModel: ObservableObject {
    @Published private(set) var models = [ForecastModelOption]()
    @Published private(set) var isLoading = true
    @Published private(set) var errorMessage: String?
    @Published var selectedIDs: Set<String>
    @Published private(set) var defaultIDs = Set<String>()
    private(set) var initialIDs: Set<String>

    init(selectedModelIDs: Set<String>) {
        selectedIDs = selectedModelIDs
        initialIDs = selectedModelIDs
    }

    func toggle(_ identifier: String) {
        if selectedIDs.contains(identifier) { selectedIDs.remove(identifier) } else { selectedIDs.insert(identifier) }
    }

    var availableIDs: Set<String> { Set(models.map(\.identifier)) }
    var allSelected: Bool { !models.isEmpty && selectedIDs.isSuperset(of: availableIDs) }
    var hasChanges: Bool { selectedIDs != initialIDs }
    var isDefaultSelection: Bool { selectedIDs == defaultIDs }

    func selectAll() { selectedIDs = availableIDs }
    func deselectAll() { selectedIDs = [] }
    func resetToDefaults() { selectedIDs = defaultIDs }

    func loadModels(selectedModelIDs: Set<String>) {
        isLoading = false
        errorMessage = nil
        models = OpenMeteoModel.catalog.map { ForecastModelOption(identifier: $0.id, name: $0.name) }
        let available = Set(models.map(\.identifier))
        defaultIDs = Set(OpenMeteoModel.defaultModels).intersection(available)
        let validSelection = selectedIDs.intersection(available)
        selectedIDs = validSelection.isEmpty ? defaultIDs : validSelection
        initialIDs = selectedIDs
    }
}
#endif
