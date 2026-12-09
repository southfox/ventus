import Foundation

public struct OpenMeteoModel: Sendable, Equatable {
    public let id: String
    public let identifier: String
    public let name: String
    public let provider: String

    public static let catalog: [OpenMeteoModel] = [
        OpenMeteoModel(id: "9001", identifier: "gfs_seamless", name: "GFS", provider: "NOAA NCEP"),
        OpenMeteoModel(id: "9002", identifier: "ecmwf_ifs025", name: "ECMWF IFS", provider: "ECMWF"),
        OpenMeteoModel(id: "9003", identifier: "ecmwf_aifs025_single", name: "ECMWF AIFS", provider: "ECMWF"),
        OpenMeteoModel(id: "9004", identifier: "icon_seamless", name: "ICON", provider: "DWD"),
        OpenMeteoModel(id: "9005", identifier: "gem_seamless", name: "GEM", provider: "Environment and Climate Change Canada"),
        OpenMeteoModel(id: "9006", identifier: "meteofrance_seamless", name: "Météo-France", provider: "Météo-France"),
        OpenMeteoModel(id: "9007", identifier: "ukmo_seamless", name: "UK Met Office", provider: "UK Met Office"),
        OpenMeteoModel(id: "9008", identifier: "jma_seamless", name: "JMA", provider: "Japan Meteorological Agency"),
    ]

    public static let defaultModels = ["9001", "9002", "9004", "9005"]

    public static func model(id: String) -> OpenMeteoModel? {
        catalog.first { $0.id == id }
    }

    public static func model(identifier: String) -> OpenMeteoModel? {
        catalog.first { $0.identifier == identifier }
    }
}
