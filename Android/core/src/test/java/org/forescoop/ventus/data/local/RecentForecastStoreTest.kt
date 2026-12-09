package org.forescoop.ventus.data.local

import org.forescoop.ventus.data.remote.RemoteSettings
import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.RecentForecastCache
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.TimeWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecentForecastStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val fetchedAt = 1_796_018_400_000L
    private val minute = 60_000L

    private fun forecast(spotId: String = "bariloche") = SpotForecast(
        idSpot = spotId, spotName = "Bariloche", country = "Argentina", idCountry = 32,
        latitude = -41.1281, longitude = -71.348, altitude = 770, gmtHourOffset = -3,
        sunrise = "06:10", sunset = "20:58", models = listOf(3, 45), tz = "America/Argentina/Mendoza",
        currentModel = "45",
        forecasts = listOf(
            ForecastModel("3", Forecast(initStamp = 1_796_000_000, modelName = "GFS", weathers = mapOf(
                "WINDSPD" to TimeWeather(mapOf("0" to 5.0, "3" to 7.5)),
                "TMP" to TimeWeather(mapOf("0" to 14.0, "3" to 16.5))
            ))),
            ForecastModel("45", Forecast(initStamp = 1_796_000_000, modelName = "ICON", weathers = mapOf(
                "WINDSPD" to TimeWeather(mapOf("0" to 4.0, "3" to 6.0))
            )))
        )
    )

    @Test
    fun savesAndLoadsAForecastByKey() {
        val store = RecentForecastStore(folder.root)
        store.save(RecentForecastCache.spotKey("bariloche"), forecast(), fetchedAt)

        val entry = store.load(RecentForecastCache.spotKey("bariloche"))!!
        assertEquals(fetchedAt, entry.fetchedAtMillis)
        val loaded = entry.value
        assertEquals("bariloche", loaded.idSpot)
        assertEquals("Bariloche", loaded.spotName)
        assertEquals(-41.1281, loaded.latitude, 0.0001)
        assertEquals(listOf(3, 45), loaded.models)
        assertEquals("45", loaded.currentModel)
        assertEquals(2, loaded.forecasts.size)
        val gfs = loaded.forecasts.first { it.model == "3" }.info!!
        assertEquals("GFS", gfs.modelName)
        assertEquals(7.5, gfs.weathers["WINDSPD"]?.value<Double>("3")!!, 0.0001)
        assertEquals(16.5, gfs.weathers["TMP"]?.value<Double>("3")!!, 0.0001)
        assertNull(store.load(RecentForecastCache.spotKey("117363")))
    }

    @Test
    fun forecastsSavedBeforeOpenMeteoAreIgnored() {
        val store = RecentForecastStore(folder.root)
        store.save("spot:bariloche", forecast(), fetchedAt)
        val file = folder.root.listFiles()!!.single()
        file.writeText(file.readText().replace("\"source\":\"open-meteo\",", ""))
        assertNull(store.load("spot:bariloche"))
    }

    @Test
    fun coordinateKeysAreStoredAsSafeFileNames() {
        val store = RecentForecastStore(folder.root)
        val key = RecentForecastCache.coordinateKey(-41.13191, -71.37728)
        store.save(key, forecast(), fetchedAt)
        assertNotNull(store.load(key))
    }

    @Test
    fun pruneKeepsNewestWithinLimitAndAge() {
        val store = RecentForecastStore(folder.root)
        (0 until 5).forEach { index ->
            store.save(RecentForecastCache.spotKey("$index"), forecast("$index"), fetchedAt + index * minute)
        }
        store.save(RecentForecastCache.spotKey("old"), forecast("old"), fetchedAt - 25 * 60 * minute)

        store.prune(3, RemoteSettings().storedMaxAgeMillis, fetchedAt + 10 * minute)

        assertNotNull(store.load(RecentForecastCache.spotKey("4")))
        assertNotNull(store.load(RecentForecastCache.spotKey("3")))
        assertNotNull(store.load(RecentForecastCache.spotKey("2")))
        assertNull(store.load(RecentForecastCache.spotKey("1")))
        assertNull(store.load(RecentForecastCache.spotKey("0")))
        assertNull(store.load(RecentForecastCache.spotKey("old")))
    }

    @Test
    fun clearRemovesEverything() {
        val store = RecentForecastStore(folder.root)
        store.save(RecentForecastCache.spotKey("bariloche"), forecast(), fetchedAt)
        store.clear()
        assertNull(store.load(RecentForecastCache.spotKey("bariloche")))
    }
}
