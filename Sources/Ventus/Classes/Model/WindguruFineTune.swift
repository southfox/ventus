import Foundation
import Synchronization

public struct WindguruFineTune: Codable, Sendable, Equatable {
    public struct Model: Codable, Sendable, Equatable {
        public let id: Int?
        public let model: String
        public let name: String
        public let resolutionKm: Double
        public let periodHours: Int?
        public let preference: Double

        public init(id: Int?, model: String, name: String, resolutionKm: Double, periodHours: Int?, preference: Double) {
            self.id = id
            self.model = model
            self.name = name
            self.resolutionKm = resolutionKm
            self.periodHours = periodHours
            self.preference = preference
        }
    }

    public let version: Int
    public let ageScaleHours: Double
    public let cutoffHours: Double
    public let models: [Model]

    public init(version: Int, ageScaleHours: Double, cutoffHours: Double, models: [Model]) {
        self.version = version
        self.ageScaleHours = ageScaleHours
        self.cutoffHours = cutoffHours
        self.models = models
    }

    public static let fallbackResolutionKm = 13.0

    public static let bundled: WindguruFineTune = {
        guard let url = Bundle.module.url(forResource: "WindguruFineTune", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let fineTune = try? JSONDecoder().decode(WindguruFineTune.self, from: data) else {
            return WindguruFineTune(version: 0, ageScaleHours: 12, cutoffHours: 36, models: [])
        }
        return fineTune
    }()

    public static func decoded(from data: Data) -> WindguruFineTune? {
        guard let fineTune = try? JSONDecoder().decode(WindguruFineTune.self, from: data),
              fineTune.version > 0, fineTune.ageScaleHours > 0, fineTune.cutoffHours > 0, !fineTune.models.isEmpty,
              fineTune.models.allSatisfy({ !$0.name.isEmpty && $0.resolutionKm > 0 }) else {
            return nil
        }
        return fineTune
    }

    private static let active = Mutex<WindguruFineTune?>(nil)

    public static var current: WindguruFineTune {
        get { active.withLock { $0 } ?? bundled }
        set { active.withLock { $0 = newValue } }
    }

    public func model(id: String?, name: String?) -> Model? {
        if let id, let number = Int(id), let match = models.first(where: { $0.id == number }) {
            if let name, !Self.sameFamily(match.name, name) {
                return models.first { $0.name.caseInsensitiveCompare(name) == .orderedSame }
            }
            return match
        }
        guard let name else { return nil }
        return models.first { $0.name.caseInsensitiveCompare(name) == .orderedSame }
    }

    public func ageFactor(hours: Double) -> Double {
        guard hours < cutoffHours else { return 0 }
        return 1 / (1 + max(0, hours) / ageScaleHours)
    }

    public func weight(id: String?, name: String?, ageHours: Double) -> Double {
        let match = model(id: id, name: name)
        let resolution = match?.resolutionKm ?? Self.resolution(fromName: name) ?? Self.fallbackResolutionKm
        let preference = match?.preference ?? 1
        return preference * ageFactor(hours: ageHours) / max(resolution, 0.1)
    }

    static func resolution(fromName name: String?) -> Double? {
        guard let name,
              let match = name.firstMatch(of: /([0-9]+(?:[.,][0-9]+)?)\s*km/) else { return nil }
        return Double(match.1.replacingOccurrences(of: ",", with: "."))
    }

    private static func sameFamily(_ lhs: String, _ rhs: String) -> Bool {
        let left = lhs.lowercased().split(separator: " ").first
        let right = rhs.lowercased().split(separator: " ").first
        return left == right
    }
}
