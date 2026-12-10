import Foundation

public enum ForecastPreviewData {
    public static var forecast: SpotForecast? {
        forecasts.first
    }

    public static var forecasts: [SpotForecast] {
        [
            try? SpotForecast(map: previewForecastMap(modelID: "3", name: "GFS 13 km", windAdjustment: 0, temperatureAdjustment: 0)),
            try? SpotForecast(map: previewForecastMap(modelID: "5", name: "ICON 13 km", windAdjustment: 3, temperatureAdjustment: 1.5)),
            try? SpotForecast(map: previewForecastMap(modelID: "15", name: "GDPS 15 km", windAdjustment: -2, temperatureAdjustment: -1))
        ]
        .compactMap { $0 }
    }

    private static let previewInitStamp: Int = {
        let calendar = Calendar(identifier: .gregorian)
        let startOfToday = calendar.startOfDay(for: Date())
        return Int(startOfToday.addingTimeInterval(-6 * 3_600).timeIntervalSince1970)
    }()

    private static let previewInitDate: String = {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd HH:mm:ss"
        formatter.timeZone = TimeZone(secondsFromGMT: -3 * 3_600)
        return formatter.string(from: Date(timeIntervalSince1970: TimeInterval(previewInitStamp)))
    }()

    private static func previewForecastMap(
        modelID: String,
        name: String,
        windAdjustment: Double,
        temperatureAdjustment: Double
    ) -> [String: Any] {
        let hours = Array(0...239)
        func values(_ transform: (Int) -> Any) -> [String: Any] {
            Dictionary(uniqueKeysWithValues: hours.map { (String($0), transform($0)) })
        }

        let model: [String: Any] = [
            "initstamp": Self.previewInitStamp,
            "initdate": Self.previewInitDate,
            "model_name": name,
            "WINDSPD": values { Double(8 + ($0 % 6)) + windAdjustment },
            "GUST": values { Double(13 + ($0 % 8)) + windAdjustment },
            "WINDDIR": values { Double(240 + ($0 % 5) * 12) },
            "WINDIRNAME": values { _ in "WSW" },
            "TMP": values { -3 + Double($0 % 8) * 0.8 + temperatureAdjustment },
            "TMPE": values { -4 + Double($0 % 8) * 0.8 + temperatureAdjustment },
            "TCDC": values { 72 + ($0 % 4) * 7 },
            "HCDC": values { 45 + ($0 % 5) * 5 },
            "MCDC": values { 55 + ($0 % 4) * 6 },
            "LCDC": values { 68 + ($0 % 3) * 8 },
            "RH": values { 78 + ($0 % 5) * 3 },
            "APCP": values { $0 % 5 == 0 ? 1.4 : 0.0 },
            "APCP1": values { $0 % 5 == 0 ? 0.7 : 0.0 },
            "SLP": values { 1_012 + Double($0 % 7) },
            "FLHGT": values { Double(900 + ($0 % 6) * 80) },
            "HTSGW": values { 0.8 + Double($0 % 4) * 0.2 },
            "WVPER": values { Double(6 + ($0 % 3)) },
            "WVDIR": values { Double(220 + ($0 % 5) * 10) }
        ]

        return [
            "id_spot": SavedMapLocationStore.primarySpotID,
            "spotname": "Bariloche",
            "country": "Argentina",
            "id_country": 32,
            "lat": -41.1281,
            "lon": -71.348,
            "alt": 770,
            "tz": "America/Argentina/Mendoza",
            "gmt_hour_offset": -3,
            "sunrise": "08:30",
            "sunset": "18:45",
            "models": [Int(modelID) ?? 3],
            "tides": "0",
            "forecast": [modelID: model]
        ]
    }
}
