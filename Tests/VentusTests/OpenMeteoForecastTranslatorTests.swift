import XCTest
@testable import Ventus

final class OpenMeteoForecastTranslatorTests: XCTestCase {
    private let start = 1_765_180_800

    private func json(_ text: String) throws -> [String: Any] {
        try XCTUnwrap(JSONSerialization.jsonObject(with: Data(text.utf8)) as? [String: Any])
    }

    private func forecastJSON() throws -> [String: Any] {
        let t = [start, start + 3_600, start + 7_200, start + 10_800]
        return try json("""
        {"latitude":-41.125,"longitude":-71.375,"elevation":810,"utc_offset_seconds":-10800,"timezone":"America/Argentina/Salta",
         "daily":{"time":[\(start)],"sunrise_gfs_seamless":[1765187460],"sunset_gfs_seamless":[1765241640],"sunrise_ecmwf_ifs025":[1765187400]},
         "hourly":{"time":[\(t.map(String.init).joined(separator: ","))],
          "wind_speed_10m_gfs_seamless":[7.2,8.0,9.5,10.1],
          "wind_gusts_10m_gfs_seamless":[12.0,14.5,16.0,18.2],
          "wind_direction_10m_gfs_seamless":[319,315,300,290],
          "temperature_2m_gfs_seamless":[13.4,14.0,15.2,16.0],
          "precipitation_gfs_seamless":[0.0,0.4,1.1,0.5],
          "cloud_cover_gfs_seamless":[64.6,70,80,90],
          "relative_humidity_2m_gfs_seamless":[55,60,65,70],
          "pressure_msl_gfs_seamless":[1012.4,1012.0,1011.6,1011.0],
          "freezing_level_height_gfs_seamless":[2380,2400,2420,2440],
          "wind_speed_10m_ecmwf_ifs025":[9.4,null,11.0,12.0],
          "wind_gusts_10m_ecmwf_ifs025":[24.7,25.0,26.0,27.0],
          "temperature_2m_ecmwf_ifs025":[15.8,16.0,16.2,16.4],
          "freezing_level_height_ecmwf_ifs025":[null,null,null,null],
          "precipitation_ecmwf_ifs025":[0.1,null,0.2,0.3]}}
        """)
    }

    func testKeepsTheRequestedPointInsteadOfTheGridCell() throws {
        let map = try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(
            forecast: forecastJSON(), modelIDs: ["9001"], coordinate: (-38.0055, -57.5426)))
        let spot = try XCTUnwrap(SpotForecast(map: map))
        XCTAssertEqual(spot.latitude, -38.0055)
        XCTAssertEqual(spot.longitude, -57.5426)
    }

    func testTranslatesEveryModelIntoTheForecastFormat() throws {
        let map = try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(
            forecast: forecastJSON(), modelIDs: ["9001", "9002"], name: "Bariloche"))
        XCTAssertEqual(map["tz"] as? String, "America/Argentina/Salta")
        XCTAssertEqual(map["gmt_hour_offset"] as? Int, -3)
        XCTAssertEqual(map["models"] as? [Int], [9001, 9002])

        let spot = try XCTUnwrap(SpotForecast(map: map))
        XCTAssertEqual(spot.forecasts.count, 2)
        XCTAssertEqual(spot.currentModel, "9001")
        XCTAssertEqual(spot.latitude, -41.125)
        XCTAssertEqual(spot.timezone?.identifier, "America/Argentina/Salta")

        let gfs = try XCTUnwrap(spot.forecast)
        XCTAssertEqual(gfs.initStamp, start)
        XCTAssertEqual(gfs.availableHours, ["0", "1", "2", "3"])
        XCTAssertEqual(gfs.windSpeed(hh: "2"), 9.5)
        XCTAssertEqual(gfs.windGustsKnots(hh: "3"), 18.2)
        XCTAssertEqual(gfs.windDirection(hh: "0"), 319)
        XCTAssertEqual(gfs.windDirectionName(hh: "0"), "NW")
        XCTAssertEqual(gfs.windDirectionName(hh: "3"), "WNW")
        XCTAssertEqual(map["sunrise"] as? String, "06:50")
        XCTAssertEqual(map["sunset"] as? String, "21:54")
        XCTAssertFalse(spot.isDaylight(at: Date(timeIntervalSince1970: TimeInterval(start))))
        XCTAssertTrue(spot.isDaylight(at: Date(timeIntervalSince1970: TimeInterval(start + 12 * 3_600))))
        XCTAssertEqual(gfs.temperature(hh: "1"), 14.0)
        XCTAssertEqual(gfs.temperatureReal(hh: "1"), 14.0)
        XCTAssertEqual(gfs.cloudCoverTotal(hh: "0"), 65)
        XCTAssertEqual(gfs.relativeHumidity(hh: "3"), 70)
        XCTAssertEqual(gfs.seaLevelPressure(hh: "0"), 1012.4)
        XCTAssertEqual(gfs.freezingLevelHeightInMeters(hh: "0"), 2380)
        XCTAssertEqual(gfs.precipitation1(hh: "2"), 1.1)
        XCTAssertNil(gfs.precipitation(hh: "2"))
        XCTAssertNil(gfs.precipitation6(hh: "3"))
        XCTAssertEqual(gfs.precipitationPerHour(hh: "3"), 0.5)
        XCTAssertEqual(spot.forecastDate(hour: "2"), Date(timeIntervalSince1970: TimeInterval(start + 7_200)))
    }

    func testMissingValuesStayMissing() throws {
        let map = try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(forecast: forecastJSON(), modelIDs: ["9001", "9002"]))
        let spot = try XCTUnwrap(SpotForecast(map: map))
        let ecmwf = try XCTUnwrap(spot.forecasts.first { $0.model == "9002" }?.info)
        XCTAssertNil(ecmwf.windSpeed(hh: "1"))
        XCTAssertEqual(ecmwf.windSpeed(hh: "2"), 11.0)
        XCTAssertNil(ecmwf.freezingLevelHeightInMeters(hh: "0"))
        XCTAssertNil(ecmwf.windDirection(hh: "0"))
        XCTAssertNil(ecmwf.windDirectionName(hh: "0"))
        XCTAssertEqual(ecmwf.precipitation1(hh: "3"), 0.3)
        XCTAssertNil(ecmwf.precipitation1(hh: "1"))
    }

    func testModelsWithoutWindAreDropped() throws {
        var forecast = try forecastJSON()
        var hourly = try XCTUnwrap(forecast["hourly"] as? [String: Any])
        hourly = hourly.filter { !$0.key.hasPrefix("wind_speed_10m_ecmwf") }
        forecast["hourly"] = hourly
        let map = try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(forecast: forecast, modelIDs: ["9001", "9002"]))
        XCTAssertEqual((map["forecast"] as? [String: Any])?.keys.sorted(), ["9001"])
        XCTAssertNil(OpenMeteoForecastTranslator.spotForecastMap(forecast: ["hourly": ["time": []]], modelIDs: ["9001"]))
        XCTAssertNil(OpenMeteoForecastTranslator.spotForecastMap(forecast: [:], modelIDs: ["9001"]))
    }

    func testSingleModelResponsesUseUnsuffixedKeys() throws {
        let forecast = try json("""
        {"latitude":1,"longitude":2,"utc_offset_seconds":0,"hourly":{"time":[\(start),\(start + 3_600)],"wind_speed_10m":[5,6],"temperature_2m":[20,21]}}
        """)
        let map = try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(forecast: forecast, modelIDs: ["9004"]))
        let spot = try XCTUnwrap(SpotForecast(map: map))
        XCTAssertEqual(spot.forecast?.windSpeed(hh: "1"), 6)
        XCTAssertEqual(spot.forecast?.temperature(hh: "0"), 20)
    }

    func testMarineValuesJoinEveryModel() throws {
        let marine = try json("""
        {"hourly":{"time":[\(start),\(start + 3_600),\(start - 3_600)],"wave_height":[1.14,1.2,0.9],"wave_period":[7.15,7.0,6.0],"wave_direction":[159,160,150],"wind_wave_height":[0.4,null,0.3]}}
        """)
        let map = try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(forecast: forecastJSON(), marine: marine, modelIDs: ["9001"]))
        let spot = try XCTUnwrap(SpotForecast(map: map))
        let forecast = try XCTUnwrap(spot.forecast)
        XCTAssertEqual(forecast.waveHeight(hh: "0"), 1.14)
        XCTAssertEqual(forecast.wavePeriod(hh: "1"), 7.0)
        XCTAssertEqual(forecast.waveDirection(hh: "0"), 159)
        XCTAssertNil(forecast.waveHeight(hh: "-1"))
    }

    func testRequestURLs() throws {
        let url = try XCTUnwrap(OpenMeteoForecastTranslator.forecastURL(latitude: -41.13, longitude: -71.3, modelIDs: ["9001", "9002", "999"], days: 40))
        let items = Dictionary(uniqueKeysWithValues: (URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []).map { ($0.name, $0.value ?? "") })
        XCTAssertEqual(url.host, "api.open-meteo.com")
        XCTAssertEqual(items["models"], "gfs_seamless,ecmwf_ifs025")
        XCTAssertEqual(items["wind_speed_unit"], "kn")
        XCTAssertEqual(items["timezone"], "auto")
        XCTAssertEqual(items["forecast_days"], "16")
        XCTAssertEqual(items["latitude"], "-41.1300")
        XCTAssertTrue(items["hourly"]?.contains("freezing_level_height") == true)
        XCTAssertEqual(items["daily"], "sunrise,sunset")

        let fallback = try XCTUnwrap(OpenMeteoForecastTranslator.forecastURL(latitude: 0, longitude: 0, modelIDs: []))
        XCTAssertEqual(URLComponents(url: fallback, resolvingAgainstBaseURL: false)?.queryItems?.first { $0.name == "models" }?.value,
                       "gfs_seamless,ecmwf_ifs025,icon_seamless,gem_seamless")

        let marine = try XCTUnwrap(OpenMeteoForecastTranslator.marineURL(latitude: -38, longitude: -57.5, days: 30))
        XCTAssertEqual(marine.host, "marine-api.open-meteo.com")
        XCTAssertTrue(marine.absoluteString.contains("forecast_days=8"))
    }

    func testDirectionNamesAndMissingSunTimes() {
        XCTAssertEqual(OpenMeteoForecastTranslator.directionName(0), "N")
        XCTAssertEqual(OpenMeteoForecastTranslator.directionName(11), "N")
        XCTAssertEqual(OpenMeteoForecastTranslator.directionName(12), "NNE")
        XCTAssertEqual(OpenMeteoForecastTranslator.directionName(90), "E")
        XCTAssertEqual(OpenMeteoForecastTranslator.directionName(350), "N")
        XCTAssertEqual(OpenMeteoForecastTranslator.directionName(360), "N")
        XCTAssertEqual(OpenMeteoForecastTranslator.directionName(-90), "W")
        XCTAssertEqual(OpenMeteoForecastTranslator.firstDaily("sunrise", in: ["daily": ["sunrise": [0]]], timeZone: TimeZone(identifier: "UTC")), "00:00")
        XCTAssertNil(OpenMeteoForecastTranslator.firstDaily("sunrise", in: [:], timeZone: nil))
        XCTAssertNil(OpenMeteoForecastTranslator.firstDaily("sunset", in: ["daily": ["sunset_gfs_seamless": []]], timeZone: nil))
    }

    func testDryHoursAfterRainShowNoRain() throws {
        let forecast = try json("""
        {"latitude":1,"longitude":2,"utc_offset_seconds":0,"hourly":{"time":[\(start),\(start + 3_600),\(start + 7_200)],"wind_speed_10m":[5,5,5],"temperature_2m":[15,15,15],"precipitation":[6.0,0.0,0.0],"cloud_cover":[90,40,40]}}
        """)
        let spot = try XCTUnwrap(SpotForecast(map: try XCTUnwrap(OpenMeteoForecastTranslator.spotForecastMap(forecast: forecast, modelIDs: ["9004"]))))
        XCTAssertTrue(spot.weatherSymbolNames(hour: "0").contains { $0.contains("rain") })
        for hour in ["1", "2"] {
            XCTAssertFalse(spot.weatherSymbolNames(hour: hour).contains { $0.contains("rain") || $0.contains("snow") }, hour)
            XCTAssertEqual(spot.forecast?.precipitationPerHour(hh: hour), 0)
        }
    }

    func testModelCatalog() {
        XCTAssertEqual(OpenMeteoModel.model(id: "9001")?.identifier, "gfs_seamless")
        XCTAssertEqual(OpenMeteoModel.model(identifier: "icon_seamless")?.provider, "DWD")
        XCTAssertNil(OpenMeteoModel.model(id: "999"))
        XCTAssertEqual(Set(OpenMeteoModel.catalog.map(\.id)).count, OpenMeteoModel.catalog.count)
        XCTAssertTrue(OpenMeteoModel.defaultModels.allSatisfy { OpenMeteoModel.model(id: $0) != nil })
    }
}
