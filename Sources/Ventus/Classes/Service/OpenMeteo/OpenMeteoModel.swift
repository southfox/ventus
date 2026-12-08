import Foundation

public struct OpenMeteoModel: Sendable, Equatable {
    public let id: String
    public let identifier: String
    public let name: String
    public let provider: String

    public static let catalog: [OpenMeteoModel] = [
        OpenMeteoModel(id: "3", identifier: "gfs_seamless", name: "GFS", provider: "NOAA NCEP"),
        OpenMeteoModel(id: "101", identifier: "ecmwf_ifs025", name: "ECMWF IFS", provider: "ECMWF"),
        OpenMeteoModel(id: "102", identifier: "ecmwf_aifs025_single", name: "ECMWF AIFS", provider: "ECMWF"),
        OpenMeteoModel(id: "103", identifier: "icon_seamless", name: "ICON", provider: "DWD"),
        OpenMeteoModel(id: "104", identifier: "gem_seamless", name: "GEM", provider: "Environment and Climate Change Canada"),
        OpenMeteoModel(id: "105", identifier: "meteofrance_seamless", name: "Météo-France", provider: "Météo-France"),
        OpenMeteoModel(id: "106", identifier: "ukmo_seamless", name: "UK Met Office", provider: "UK Met Office"),
        OpenMeteoModel(id: "107", identifier: "jma_seamless", name: "JMA", provider: "Japan Meteorological Agency"),
    ]

    public static let defaultModels = ["3", "101", "103", "104"]

    public static func model(id: String) -> OpenMeteoModel? {
        catalog.first { $0.id == id }
    }

    public static func model(identifier: String) -> OpenMeteoModel? {
        catalog.first { $0.identifier == identifier }
    }
}
