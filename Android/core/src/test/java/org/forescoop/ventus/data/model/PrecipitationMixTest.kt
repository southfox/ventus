package org.forescoop.ventus.data.model

import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrecipitationMixTest {
    private val equalWeights = WindguruFineTune(models = emptyList())

    @Test
    fun medianHidesASingleWetModelButKeepsItsCeiling() {
        val mix = blendForecasts(models(0.4, 0.0, 0.0, 0.0, 0.0), equalWeights, PrecipitationMixMode.MEDIAN)!!
        assertEquals(0.0, mix.precipitationPerHour("0")!!, 1e-4)
        assertEquals(0.4, mix.precipitationCeilingPerHour("0")!!, 1e-4)
        val display = ForecastPrecipitationDisplay.make(mix.precipitationPerHour("0"), mix.precipitationCeilingPerHour("0"), PrecipitationUnit.MILLIMETERS)
        assertEquals(ForecastPrecipitationDisplay.Kind.OTHER_MODELS, display.kind)
        assertEquals("≤0.4", display.text)
    }

    @Test
    fun fineTuneAveragesEveryModel() {
        val mix = blendForecasts(models(0.4, 0.0, 0.0, 0.0, 0.0), equalWeights, PrecipitationMixMode.FINE_TUNE)!!
        assertEquals(0.08, mix.precipitationPerHour("0")!!, 1e-4)
        assertEquals("0.1", ForecastPrecipitationDisplay.make(0.08, null, PrecipitationUnit.MILLIMETERS).text)
    }

    @Test
    fun missingModelsAreLeftOut() {
        val mix = blendForecasts(models(0.6, null, null), equalWeights, PrecipitationMixMode.MEDIAN)!!
        assertEquals(0.6, mix.precipitationPerHour("0")!!, 1e-4)
        assertNull(mix.precipitationPerHour("3"))
    }

    @Test
    fun threeHourAmountsArePerHour() {
        val sources = listOf("3" to 1.2, "45" to 0.0, "59" to 0.0).map { (id, amount) ->
            ForecastModel(id, Forecast(initStamp = 1_700_000_000, modelName = id, weathers = mapOf(
                TypeOfWeather.WINDSPD.name to TimeWeather(mapOf("0" to 5.0)),
                TypeOfWeather.APCP.name to TimeWeather(mapOf("0" to amount))
            )))
        }
        val mix = blendForecasts(sources, equalWeights, PrecipitationMixMode.MEDIAN)!!
        assertEquals(0.0, mix.precipitationPerHour("0")!!, 1e-4)
        assertEquals(0.4, mix.precipitationCeilingPerHour("0")!!, 1e-4)
    }

    @Test
    fun displayStates() {
        val mm = PrecipitationUnit.MILLIMETERS
        assertEquals(ForecastPrecipitationDisplay.Kind.UNAVAILABLE, ForecastPrecipitationDisplay.make(null, null, mm).kind)
        assertEquals("—", ForecastPrecipitationDisplay.make(null, null, mm).text)
        assertEquals(ForecastPrecipitationDisplay.Kind.NONE, ForecastPrecipitationDisplay.make(0.0, null, mm).kind)
        assertEquals(ForecastPrecipitationDisplay.Kind.NONE, ForecastPrecipitationDisplay.make(0.0, 0.05, mm).kind)
        assertEquals("<0.1", ForecastPrecipitationDisplay.make(0.03, null, mm).text)
        assertEquals("0.4", ForecastPrecipitationDisplay.make(0.4, null, mm).text)
    }

    @Test
    fun inchesUseTheirOwnPrecision() {
        val inches = PrecipitationUnit.INCHES
        assertEquals("0.10", ForecastPrecipitationDisplay.make(2.54, null, inches).text)
        assertEquals("<0.01", ForecastPrecipitationDisplay.make(0.1, null, inches).text)
        assertEquals("≤0.02", ForecastPrecipitationDisplay.make(0.0, 0.4, inches).text)
    }

    @Test
    fun agreementCountsOnlyModelsWithData() {
        val agreement = models(0.4, 0.0, 0.0, 0.0, 0.0, null).precipitationAgreement("0")!!
        assertEquals(1, agreement.rainyModelCount)
        assertEquals(5, agreement.modelCount)
        assertEquals(20, agreement.percentage)
        assertNull(models(0.4, null).precipitationAgreement("0"))
    }

    @Test
    fun settingsDefaultToHiddenAgreementAndMedian() {
        assertEquals(PrecipitationMixMode.MEDIAN, PrecipitationMixMode.from(null))
        assertEquals(PrecipitationMixMode.FINE_TUNE, PrecipitationMixMode.from("fineTune"))
        assertEquals(false, ForecastPrecipitationSettings.showsRainAgreement.value)
    }

    private fun models(vararg amounts: Double?): List<ForecastModel> {
        val ids = listOf("3", "45", "59", "64", "21", "36")
        return amounts.mapIndexed { index, amount ->
            val weathers = buildMap {
                put(TypeOfWeather.WINDSPD.name, TimeWeather(mapOf("0" to 5.0, "3" to 5.0)))
                if (amount != null) put(TypeOfWeather.APCP1.name, TimeWeather(mapOf("0" to amount)))
            }
            ForecastModel(ids[index], Forecast(initStamp = 1_700_000_000, modelName = "Model ${ids[index]}", weathers = weathers))
        }
    }
}
