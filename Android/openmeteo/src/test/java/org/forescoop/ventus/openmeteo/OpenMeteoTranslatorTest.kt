package org.forescoop.ventus.openmeteo

import org.forescoop.ventus.data.location.ForecastLocations
import org.forescoop.ventus.data.provider.ForecastLocation
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoTranslatorTest {
    private val start = 1_765_180_800L

    private fun json(text: String): JsonObject = JsonParser.parseString(text).asJsonObject

    private fun forecastJson(): JsonObject {
        val t = listOf(start, start + 3_600, start + 7_200, start + 10_800).joinToString(",")
        return json("""
        {"latitude":-41.125,"longitude":-71.375,"elevation":810,"utc_offset_seconds":-10800,"timezone":"America/Argentina/Salta",
         "daily":{"time":[$start],"sunrise_gfs_seamless":[1765187460],"sunset_gfs_seamless":[1765241640],"sunrise_ecmwf_ifs025":[1765187400]},
         "hourly":{"time":[$t],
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

    private fun spot(forecast: JsonObject = forecastJson(), marine: JsonObject? = null, models: List<String> = listOf("9001", "9002"), lat: Double? = null, lon: Double? = null) =
        OpenMeteoRepository.spotForecast(OpenMeteoTranslator.spotForecastJson(forecast, marine, models, name = "Bariloche", latitude = lat, longitude = lon)!!)

    @Test
    fun translatesEveryModelIntoTheForecastFormat() {
        val spot = spot()
        assertEquals("America/Argentina/Salta", spot.tz)
        assertEquals(-3, spot.gmtHourOffset)
        assertEquals(listOf(9001, 9002), spot.models)
        assertEquals("Bariloche", spot.spotName)
        assertEquals(-41.125, spot.latitude, 0.0)
        assertEquals("06:50", spot.sunrise)
        assertEquals("21:54", spot.sunset)
        val gfs = spot.forecasts.first { it.model == "9001" }.info!!
        assertEquals(start, gfs.initStamp)
        assertEquals("GFS", gfs.modelName)
        assertEquals(listOf("0", "1", "2", "3"), gfs.availableHours)
        assertEquals(9.5, gfs.windSpeed("2")!!, 0.0)
        assertEquals(18.2, gfs.windGustsKnots("3")!!, 0.0)
        assertEquals(319.0, gfs.windDirection("0")!!, 0.0)
        assertEquals("NW", gfs.windDirectionName("0"))
        assertEquals("WNW", gfs.windDirectionName("3"))
        assertEquals(14.0, gfs.temperature("1")!!, 0.0)
        assertEquals(14.0, gfs.temperatureReal("1")!!, 0.0)
        assertEquals(65, gfs.cloudCoverTotal("0"))
        assertEquals(70, gfs.relativeHumidity("3"))
        assertEquals(1012.4, gfs.seaLevelPressure("0")!!, 0.0)
        assertEquals(2380.0, gfs.freezingLevelHeightInMeters("0")!!, 0.0)
        assertEquals(1.1, gfs.precipitation1("2")!!, 0.0)
        assertNull(gfs.precipitation("2"))
        assertEquals(0.5, gfs.precipitationPerHour("3")!!, 0.0)
    }

    @Test
    fun keepsTheRequestedPointInsteadOfTheGridCell() {
        val spot = spot(lat = -38.0055, lon = -57.5426)
        assertEquals(-38.0055, spot.latitude, 0.0)
        assertEquals(-57.5426, spot.longitude, 0.0)
    }

    @Test
    fun missingValuesStayMissing() {
        val ecmwf = spot().forecasts.first { it.model == "9002" }.info!!
        assertNull(ecmwf.windSpeed("1"))
        assertEquals(11.0, ecmwf.windSpeed("2")!!, 0.0)
        assertNull(ecmwf.freezingLevelHeightInMeters("0"))
        assertNull(ecmwf.windDirection("0"))
        assertNull(ecmwf.windDirectionName("0"))
        assertEquals(0.3, ecmwf.precipitation1("3")!!, 0.0)
        assertNull(ecmwf.precipitation1("1"))
    }

    @Test
    fun modelsWithoutWindAreDropped() {
        val forecast = forecastJson()
        forecast.getAsJsonObject("hourly").remove("wind_speed_10m_ecmwf_ifs025")
        val json = OpenMeteoTranslator.spotForecastJson(forecast, null, listOf("9001", "9002"))!!
        assertEquals(setOf("9001"), json.getAsJsonObject("forecast").keySet())
        assertNull(OpenMeteoTranslator.spotForecastJson(json("""{"hourly":{"time":[]}}"""), null, listOf("9001")))
        assertNull(OpenMeteoTranslator.spotForecastJson(JsonObject(), null, listOf("9001")))
    }

    @Test
    fun singleModelResponsesUseUnsuffixedKeys() {
        val forecast = json("""{"latitude":1,"longitude":2,"utc_offset_seconds":0,"hourly":{"time":[$start,${start + 3_600}],"wind_speed_10m":[5,6],"temperature_2m":[20,21]}}""")
        val info = spot(forecast, models = listOf("9004")).forecasts.single().info!!
        assertEquals(6.0, info.windSpeed("1")!!, 0.0)
        assertEquals(20.0, info.temperature("0")!!, 0.0)
    }

    @Test
    fun marineValuesJoinEveryModel() {
        val marine = json("""{"hourly":{"time":[$start,${start + 3_600},${start - 3_600}],"wave_height":[1.14,1.2,0.9],"wave_period":[7.15,7.0,6.0],"wave_direction":[159,160,150],"wind_wave_height":[0.4,null,0.3]}}""")
        val info = spot(marine = marine, models = listOf("9001")).forecasts.single().info!!
        assertEquals(1.14, info.waveHeight("0")!!, 0.0)
        assertEquals(7.0, info.wavePeriod("1")!!, 0.0)
        assertEquals(159.0, info.waveDirection("0")!!, 0.0)
        assertNull(info.waveHeight("-1"))
    }

    @Test
    fun requestUrls() {
        val url = OpenMeteoTranslator.forecastUrl(-41.13, -71.3, listOf("9001", "9002", "999"), days = 40)
        assertEquals("api.open-meteo.com", url.host)
        assertEquals("gfs_seamless,ecmwf_ifs025", url.queryParameter("models"))
        assertEquals("kn", url.queryParameter("wind_speed_unit"))
        assertEquals("auto", url.queryParameter("timezone"))
        assertEquals("16", url.queryParameter("forecast_days"))
        assertEquals("-41.1300", url.queryParameter("latitude"))
        assertTrue(url.queryParameter("hourly")!!.contains("freezing_level_height"))
        assertEquals("gfs_seamless,ecmwf_ifs025,icon_seamless,gem_seamless", OpenMeteoTranslator.identifiers(listOf("999")).joinToString(","))
        assertEquals("marine-api.open-meteo.com", OpenMeteoTranslator.marineUrl(1.0, 2.0, 30).host)
        assertEquals("8", OpenMeteoTranslator.marineUrl(1.0, 2.0, 30).queryParameter("forecast_days"))
        val search = OpenMeteoTranslator.searchUrl("Mar del Plata", "es")
        assertEquals("Mar del Plata", search.queryParameter("name"))
        assertEquals("es", search.queryParameter("language"))
        assertEquals("10", search.queryParameter("count"))
    }

    @Test
    fun directionNamesWrapAround() {
        assertEquals("N", OpenMeteoTranslator.directionName(355.0))
        assertEquals("N", OpenMeteoTranslator.directionName(-5.0))
        assertEquals("S", OpenMeteoTranslator.directionName(180.0))
    }

    @Test
    fun searchResultsBecomePlaces() {
        val places = OpenMeteoRepository.places(json("""{"results":[{"name":"Mar del Plata","latitude":-38.0,"longitude":-57.55,"admin1":"Buenos Aires","country":"Argentina","timezone":"America/Argentina/Buenos_Aires"},{"name":"Broken"}]}"""))
        assertEquals(listOf(ForecastLocation(-38.0, -57.55, "Mar del Plata", "Buenos Aires", "Argentina", "America/Argentina/Buenos_Aires")), places)
        assertEquals(emptyList<ForecastLocation>(), OpenMeteoRepository.places(JsonObject()))
    }

    @Test(expected = OpenMeteoException::class)
    fun apiErrorsThrow() {
        OpenMeteoClient.parse("""{"error":true,"reason":"Latitude must be in range"}""")
    }

    @Test
    fun repositoryLoadsForecastAndToleratesMarineErrors() = runBlocking {
        val client = object : OpenMeteoClient() {
            override suspend fun get(url: HttpUrl): JsonObject =
                if (url.host.startsWith("marine")) throw OpenMeteoException(500, "HTTP 500") else forecastJson()
        }
        val spot = OpenMeteoRepository(client).forecast(-41.1281, -71.348, "Bariloche", "Argentina", "bariloche", listOf("9001", "9002"))
        assertEquals("bariloche", spot.idSpot)
        assertEquals(2, spot.forecasts.size)
        assertEquals(-41.1281, spot.latitude, 0.0)
        assertEquals("-38.0055, -57.5426", OpenMeteoRepository(client).forecast(-38.00551, -57.54259, modelIds = listOf("9001")).idSpot)
        assertEquals(emptyList<ForecastLocation>(), OpenMeteoRepository(client).searchPlaces(" a ", "en"))
    }

    @Test
    fun locationsParseCoordinatesAndCities() {
        assertEquals(-38.0055 to -57.5426, ForecastLocations.coordinate("-38.0055, -57.5426"))
        assertNull(ForecastLocations.coordinate("bariloche"))
        assertNull(ForecastLocations.coordinate("95, 10"))
        assertEquals("-38.0055, -57.5426", ForecastLocations.coordinateId(-38.00551, -57.54259))
        assertTrue(ForecastLocations.isMapPoint("-38.0055, -57.5426"))
        assertTrue(ForecastLocations.isMapPoint("0"))
        assertFalse(ForecastLocations.isMapPoint("bariloche"))
        assertEquals("Bariloche", ForecastLocations.city("bariloche")?.name)
        assertNull(ForecastLocations.city("64141"))
    }
}
