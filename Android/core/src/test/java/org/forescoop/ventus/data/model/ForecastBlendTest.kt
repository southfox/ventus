package org.forescoop.ventus.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastBlendTest {
    @Test
    fun blendIsAnEqualAverage() {
        val gfs = model("3", "GFS 13 km", 1_700_000_000, "0", 10.0, 90.0)
        val ifs = model("117", "IFS-HRES 9 km", 1_700_000_000, "0", 20.0, 180.0)
        val mix = blendForecasts(listOf(gfs, ifs))!!
        assertEquals(15.0, mix.windSpeed("0")!!, 0.01)
        assertEquals("Forecast models (2)", mix.modelName)
        assertTrue(mix.windDirection("0")!! in 90.0..180.0)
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
        val mixed = spot.withMix()
        assertEquals(MIX_MODEL_ID, mixed.currentModel)
        assertEquals(listOf(MIX_MODEL_ID, "3", "117"), mixed.forecasts.map { it.model })
        assertEquals(listOf(MIX_MODEL_ID, "3", "117"), mixed.withMix().forecasts.map { it.model })
        assertNull(mixed.forecasts.precipitationAgreement("0"))
    }

    @Test
    fun restrictingToSeveralModelsRebuildsTheMix() {
        val restricted = threeModelSpot().withMix().restrictedTo(setOf("3", "117"))
        assertEquals(MIX_MODEL_ID, restricted.currentModel)
        assertEquals(listOf(MIX_MODEL_ID, "3", "117"), restricted.forecasts.map { it.model })
        assertEquals(15.0, restricted.forecast!!.windSpeed("0")!!, 0.01)
    }

    @Test
    fun restrictingToOneModelShowsThatModel() {
        val restricted = threeModelSpot().withMix().restrictedTo(setOf("45"))
        assertEquals("45", restricted.currentModel)
        assertEquals(listOf("45"), restricted.forecasts.map { it.model })
        assertEquals(30.0, restricted.forecast!!.windSpeed("0")!!, 0.0)
    }

    @Test
    fun emptyOrFullSelectionKeepsEveryModel() {
        val mixed = threeModelSpot().withMix()
        assertEquals(mixed, mixed.restrictedTo(emptySet()))
        assertEquals(mixed, mixed.restrictedTo(setOf("3", "117", "45")))
        assertEquals(mixed, mixed.restrictedTo(setOf("999")))
    }

    @Test
    fun restrictingKeepsTheSelectedSingleModel() {
        val mixed = threeModelSpot().withMix().selectingModel("117")!!
        assertEquals("117", mixed.restrictedTo(setOf("3", "117")).currentModel)
    }

    @Test
    fun everyModelHasTheSameShare() {
        val shares = threeModelSpot().withMix().modelShares()
        assertEquals(setOf("3", "117", "45"), shares.keys)
        shares.values.forEach { assertEquals(1.0 / 3, it, 0.0001) }
    }

    @Test
    fun alignedHourShiftsOlderRunsToTheSameMoment() {
        val older = model("59", "GDPS 15 km", 1_700_000_000 - 6 * 3_600L, "10", 5.0, 90.0)
        assertEquals("10", older.alignedHour("4", 1_700_000_000))
        assertEquals("4", model("3", "GFS 13 km", 1_700_000_000, "4", 5.0, 90.0).alignedHour("4", 1_700_000_000))
        assertEquals("4", older.alignedHour("4", 0))
        assertNull(older.alignedHour(null, 1_700_000_000))
    }

    private fun threeModelSpot() = SpotForecast(
        idSpot = "1", currentModel = "3",
        forecasts = listOf(
            model("3", "GFS 13 km", 1_700_000_000, "0", 10.0, 90.0),
            model("117", "IFS-HRES 9 km", 1_700_000_000, "0", 20.0, 180.0),
            model("45", "ICON 13 km", 1_700_000_000, "0", 30.0, 270.0)
        )
    )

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
