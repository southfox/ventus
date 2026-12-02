package org.forescoop.ventus.data.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WindguruFineTuneTest {
    private val fineTune = WindguruFineTune.fromJson(File("../../Sources/Ventus/Resources/WindguruFineTune.json").readText())

    @Test
    fun bundledJsonLoads() {
        assertTrue(fineTune.version > 0)
        assertTrue(fineTune.models.size > 50)
        assertEquals(13.0, fineTune.model("3", "GFS 13 km")?.resolutionKm)
    }

    @Test
    fun matchesWindguruDefaultMixForBariloche() {
        val models = listOf(
            Triple("117" to "IFS-HRES 9 km", 0.0, 0.299),
            Triple("29" to "WRF 12 km", 0.0, 0.224),
            Triple("3" to "GFS 13 km", 0.0, 0.207),
            Triple("45" to "ICON 13 km", 0.0, 0.186),
            Triple("59" to "GDPS 15 km", 6.0, 0.084),
            Triple("69" to "Zephr-HD 3.3 km", 30.0, 0.0)
        )
        val weights = models.map { fineTune.weight(it.first.first, it.first.second, it.second) }
        val total = weights.sum()
        models.zip(weights).forEach { (model, weight) -> assertEquals(model.first.second, model.third, weight / total, 0.01) }
    }

    @Test
    fun ageFactor() {
        assertEquals(1.0, fineTune.ageFactor(0.0), 0.0)
        assertEquals(0.5, fineTune.ageFactor(fineTune.ageScaleHours), 0.0001)
        assertEquals(0.0, fineTune.ageFactor(fineTune.cutoffHours), 0.0)
    }

    @Test
    fun resolutionFromName() {
        assertEquals(3.3, WindguruFineTune.resolutionFromName("Zephr-HD 3.3 km")!!, 0.0)
        assertEquals(1.3, WindguruFineTune.resolutionFromName("AROME 1,3 km")!!, 0.0)
        assertNull(WindguruFineTune.resolutionFromName("WG"))
        assertNull(fineTune.model("3", "Something else"))
    }

    @Test
    fun blendWeightsResolutionAndDropsOldRuns() {
        val gfs = model("3", "GFS 13 km", 1_700_000_000, "0", 10.0, 90.0)
        val ifs = model("117", "IFS-HRES 9 km", 1_700_000_000, "0", 20.0, 180.0)
        val mix = blendForecasts(listOf(gfs, ifs), fineTune)!!
        val expected = (10 / 13.0 + 20 / 9.0) / (1 / 13.0 + 1 / 9.0)
        assertEquals(expected, mix.windSpeed("0")!!, 0.01)
        assertEquals("Ventus Mix (2 models)", mix.modelName)
        assertTrue(mix.windDirection("0")!! in 90.0..180.0)

        val old = model("117", "IFS-HRES 9 km", 1_700_000_000 - 40 * 3_600L, "40", 20.0, 180.0)
        assertEquals(10.0, blendForecasts(listOf(gfs, old), fineTune)!!.windSpeed("0")!!, 0.01)
    }

    @Test
    fun withMixAddsMixFirstAndKeepsSources() {
        val spot = SpotForecast(
            idSpot = "1", currentModel = "3",
            forecasts = listOf(
                model("3", "GFS 13 km", 1_700_000_000, "0", 10.0, 90.0),
                model("117", "IFS-HRES 9 km", 1_700_000_000, "0", 20.0, 180.0)
            )
        )
        val mixed = spot.withMix(fineTune)
        assertEquals(MIX_MODEL_ID, mixed.currentModel)
        assertEquals(listOf(MIX_MODEL_ID, "3", "117"), mixed.forecasts.map { it.model })
        assertEquals(listOf(MIX_MODEL_ID, "3", "117"), mixed.withMix(fineTune).forecasts.map { it.model })
        assertEquals(2, mixed.forecasts.precipitationAgreement("0")?.modelCount)
    }

    private fun model(id: String, name: String, initStamp: Long, hour: String, wind: Double, direction: Double) =
        ForecastModel(
            id,
            Forecast(
                initStamp = initStamp,
                modelName = name,
                weathers = mapOf(
                    TypeOfWeather.WINDSPD.name to TimeWeather(mapOf(hour to wind)),
                    TypeOfWeather.WINDDIR.name to TimeWeather(mapOf(hour to direction))
                )
            )
        )
}
