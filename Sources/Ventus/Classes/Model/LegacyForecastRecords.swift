import Foundation
import SwiftData

@Model final class WindguruFineTuneRecord {
    @Attribute(.unique) var key: String
    var version: Int
    var ageScaleHours: Double
    var cutoffHours: Double
    var appBuild: String = ""
    var updatedAt: Date

    init(key: String = "default", version: Int, ageScaleHours: Double, cutoffHours: Double) {
        self.key = key
        self.version = version
        self.ageScaleHours = ageScaleHours
        self.cutoffHours = cutoffHours
        updatedAt = .now
    }
}

@Model final class WindguruModelRecord {
    @Attribute(.unique) var model: String
    var identifier: Int?
    var name: String
    var resolutionKm: Double
    var periodHours: Int?
    var preference: Double

    init(model: String, identifier: Int?, name: String, resolutionKm: Double, periodHours: Int?, preference: Double) {
        self.model = model
        self.identifier = identifier
        self.name = name
        self.resolutionKm = resolutionKm
        self.periodHours = periodHours
        self.preference = preference
    }
}
