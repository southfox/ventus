package org.forescoop.ventus.ui.common

import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.TimeWeather
import org.forescoop.ventus.data.model.TypeOfWeather
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ForecastIntelligenceTest {
    private val context get() = RuntimeEnvironment.getApplication()

    private fun forecast(wind: Double, gust: Double, rain: Double, temp: Double): SpotForecast {
        val hours = (0..47).map { it.toString() }
        fun series(value: Double) = TimeWeather(hours.associateWith { value })
        return SpotForecast(
            idSpot = "64141", spotName = "Bariloche", tz = "UTC", currentModel = "3",
            forecasts = listOf(
                ForecastModel(
                    "3",
                    Forecast(
                        initStamp = 1_765_152_000L,
                        weathers = mapOf(
                            TypeOfWeather.WINDSPD.name to series(wind),
                            TypeOfWeather.GUST.name to series(gust),
                            TypeOfWeather.TMP.name to series(temp),
                            TypeOfWeather.TMPE.name to series(temp - 2),
                            TypeOfWeather.APCP1.name to series(rain),
                            TypeOfWeather.RH.name to series(80.0),
                            TypeOfWeather.TCDC.name to series(90.0),
                            TypeOfWeather.HCDC.name to series(20.0),
                            TypeOfWeather.MCDC.name to series(30.0),
                            TypeOfWeather.FLHGT.name to series(1500.0),
                            TypeOfWeather.SLP.name to series(1012.0),
                            TypeOfWeather.HTSGW.name to series(1.5),
                            TypeOfWeather.WVHGT.name to series(1.0)
                        )
                    )
                )
            )
        )
    }

    @Test
    fun summariesDescribeWindRainAndTemperature() {
        val windy = forecast(wind = 25.0, gust = 40.0, rain = 3.0, temp = 4.0)
        val calm = forecast(wind = 2.0, gust = 3.0, rain = 0.0, temp = 25.0)
        val windySummary = ForecastIntelligence.summary(context, windy, "6", locale = Locale.US)
        val calmSummary = ForecastIntelligence.summary(context, calm, "6", locale = Locale.US)
        assertTrue(windySummary.isNotBlank())
        assertNotEquals(windySummary, calmSummary)
    }

    @Test
    fun detailedSummaryFollowsUnitPreferences() {
        val spot = forecast(wind = 12.0, gust = 22.0, rain = 0.5, temp = 15.0)
        val metric = ForecastIntelligence.detailedSummary(context, spot, null, locale = Locale.US)
        val imperial = ForecastIntelligence.detailedSummary(
            context, spot, null,
            ForecastUnitPreferences(
                temperatureUnit = TemperatureUnit.FAHRENHEIT,
                windSpeedUnit = WindSpeedUnit.KILOMETERS_PER_HOUR,
                precipitationUnit = PrecipitationUnit.INCHES,
                freezingLevelUnit = FreezingLevelUnit.FEET,
                pressureUnit = PressureUnit.INCHES_OF_MERCURY,
                waveHeightUnit = WaveHeightUnit.FEET
            ),
            Locale.US
        )
        assertTrue(metric.contains("13" + TemperatureUnit.CELSIUS.label))
        assertTrue(imperial.contains("55" + TemperatureUnit.FAHRENHEIT.label))
        assertNotEquals(metric, imperial)
    }

    @Test
    fun summaryHandlesAForecastWithoutData() {
        val empty = SpotForecast(idSpot = "1", spotName = "Empty")
        assertTrue(ForecastIntelligence.summary(context, empty, null, locale = Locale.US).isNotBlank())
        assertTrue(ForecastIntelligence.detailedSummary(context, empty, null, locale = Locale.US).isNotBlank())
    }
}
