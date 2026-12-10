import XCTest
@testable import Ventus

final class WidgetNightIconTests: XCTestCase {
    private func clearSkyForecast(timeZone: String, offsetHours: Int, midnightUTC: Int, sunrise: Int, sunset: Int) throws -> SpotForecast {
        let times = (0..<48).map { midnightUTC + $0 * 3_600 }
        let forecast: [String: Any] = [
            "latitude": -41.13, "longitude": -71.31, "elevation": 800,
            "timezone": timeZone, "utc_offset_seconds": offsetHours * 3_600,
            "hourly": [
                "time": times,
                "temperature_2m": times.map { _ in 9.0 },
                "precipitation": times.map { _ in 0.0 },
                "cloud_cover": times.map { _ in 0 },
                "wind_speed_10m": times.map { _ in 4.0 },
            ],
            "daily": ["time": [midnightUTC, midnightUTC + 86_400], "sunrise": [sunrise], "sunset": [sunset]],
        ]
        let map = try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(forecast: forecast, modelIDs: ["9002"]))
        return try XCTUnwrap(SpotForecast(map: map))
    }

    func testClearNightHoursKeepNightIconsInTheSouth() throws {
        let midnight = 1_796_871_600
        let spot = try clearSkyForecast(timeZone: "America/Argentina/Buenos_Aires", offsetHours: -3, midnightUTC: midnight,
                                        sunrise: midnight + 6 * 3_600 + 300, sunset: midnight + 21 * 3_600 + 600)
        for hour in ["0", "2", "5", "22", "26"] {
            XCTAssertFalse(spot.widgetWeatherSymbolName(hour: hour).hasPrefix("sun"), "hour \(hour)")
        }
        for hour in ["7", "12", "20"] {
            XCTAssertEqual(spot.widgetWeatherSymbolName(hour: hour), "sun.max.fill", "hour \(hour)")
        }
    }

    func testClearNightHoursKeepNightIconsInTheNorth() throws {
        let midnight = 1_796_857_200
        let spot = try clearSkyForecast(timeZone: "Europe/Berlin", offsetHours: 1, midnightUTC: midnight,
                                        sunrise: midnight + 8 * 3_600 + 900, sunset: midnight + 16 * 3_600 + 900)
        for hour in ["2", "7", "17", "23"] {
            XCTAssertFalse(spot.widgetWeatherSymbolName(hour: hour).hasPrefix("sun"), "hour \(hour)")
        }
        XCTAssertEqual(spot.widgetWeatherSymbolName(hour: "12"), "sun.max.fill")
    }

    func testDailyRowsStillUseDaySymbols() throws {
        let midnight = 1_796_871_600
        let spot = try clearSkyForecast(timeZone: "America/Argentina/Buenos_Aires", offsetHours: -3, midnightUTC: midnight,
                                        sunrise: midnight + 6 * 3_600 + 300, sunset: midnight + 21 * 3_600 + 600)
        XCTAssertEqual(spot.widgetWeatherSymbolName(hours: ["0", "1", "2", "3"]), "sun.max.fill")
    }
}
