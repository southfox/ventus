import Foundation

enum ForecastLocationError: LocalizedError, Equatable {
    case needsReAdding

    var message: String {
        "This location was saved with the old forecast source. Search for it again to add it back.".localized
    }

    var errorDescription: String? { message }
}
