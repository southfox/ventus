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

    init(_ model: WindguruFineTune.Model) {
        self.model = model.model
        identifier = model.id
        name = model.name
        resolutionKm = model.resolutionKm
        periodHours = model.periodHours
        preference = model.preference
    }

    var value: WindguruFineTune.Model {
        WindguruFineTune.Model(id: identifier, model: model, name: name, resolutionKm: resolutionKm, periodHours: periodHours, preference: preference)
    }
}

public protocol WindguruFineTuneStoring: Sendable {
    func load() -> WindguruFineTune?
    func seed(with fineTune: WindguruFineTune)
    func seededBuild() -> String?
    func markSeeded(build: String)
}

public final class WindguruFineTuneStore: WindguruFineTuneStoring {
    private let container: ModelContainer

    public init(container: ModelContainer) {
        self.container = container
    }

    public func load() -> WindguruFineTune? {
        let context = ModelContext(container)
        guard let settings = (try? context.fetch(FetchDescriptor<WindguruFineTuneRecord>()))?.first(where: { $0.key == "default" }) else {
            return nil
        }
        let models = (try? context.fetch(FetchDescriptor<WindguruModelRecord>(sortBy: [SortDescriptor(\.model)]))) ?? []
        return WindguruFineTune(
            version: settings.version,
            ageScaleHours: settings.ageScaleHours,
            cutoffHours: settings.cutoffHours,
            models: models.map(\.value)
        )
    }

    public func seed(with fineTune: WindguruFineTune) {
        let context = ModelContext(container)
        let existing = (try? context.fetch(FetchDescriptor<WindguruFineTuneRecord>()))?.first(where: { $0.key == "default" })
        if let existing, existing.version >= fineTune.version { return }
        try? context.delete(model: WindguruModelRecord.self)
        if let existing {
            existing.version = fineTune.version
            existing.ageScaleHours = fineTune.ageScaleHours
            existing.cutoffHours = fineTune.cutoffHours
            existing.updatedAt = .now
        } else {
            context.insert(WindguruFineTuneRecord(version: fineTune.version, ageScaleHours: fineTune.ageScaleHours, cutoffHours: fineTune.cutoffHours))
        }
        for model in fineTune.models {
            context.insert(WindguruModelRecord(model))
        }
        try? context.save()
    }

    public func seededBuild() -> String? {
        let context = ModelContext(container)
        return (try? context.fetch(FetchDescriptor<WindguruFineTuneRecord>()))?.first(where: { $0.key == "default" })?.appBuild
    }

    public func markSeeded(build: String) {
        let context = ModelContext(container)
        guard let record = (try? context.fetch(FetchDescriptor<WindguruFineTuneRecord>()))?.first(where: { $0.key == "default" }) else { return }
        record.appBuild = build
        try? context.save()
    }

    @discardableResult
    public func applyRemote(_ data: Data?) -> Bool {
        guard let data, let fineTune = WindguruFineTune.decoded(from: data),
              fineTune.version > (load()?.version ?? WindguruFineTune.current.version) else {
            return false
        }
        seed(with: fineTune)
        WindguruFineTune.current = load() ?? fineTune
        return true
    }

    @discardableResult
    public func activate(
        build: String = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "",
        bundled: () -> WindguruFineTune = { .bundled }
    ) -> WindguruFineTune {
        if !build.isEmpty, seededBuild() == build, let stored = load() {
            WindguruFineTune.current = stored
            return stored
        }
        let fineTune = bundled()
        seed(with: fineTune)
        markSeeded(build: build)
        let active = load() ?? fineTune
        WindguruFineTune.current = active
        return active
    }
}
