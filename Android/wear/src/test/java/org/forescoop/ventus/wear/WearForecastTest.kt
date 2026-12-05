package org.forescoop.ventus.wear

import java.util.Locale
import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.TimeWeather
import org.forescoop.ventus.data.model.TypeOfWeather
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class WearForecastTest {
    private fun forecast(hoursSinceInit: Double): SpotForecast {
        val hours = (0..30 step 3).map { it.toString() }
        fun series(value: (Int) -> Double) = TimeWeather(hours.associateWith { value(it.toInt()) })
        val initStamp = (System.currentTimeMillis() / 1000.0 - hoursSinceInit * 3600).toLong()
        return SpotForecast(
            idSpot = "43", spotName = "Tarifa", currentModel = "3",
            forecasts = listOf(
                ForecastModel(
                    "3",
                    Forecast(
                        initStamp = initStamp,
                        weathers = mapOf(
                            TypeOfWeather.WINDSPD.name to series { 10.0 + it },
                            TypeOfWeather.GUST.name to series { 15.0 + it },
                            TypeOfWeather.WINDDIR.name to series { 270.0 },
                            TypeOfWeather.TMP.name to series { 20.0 - it / 3 }
                        )
                    )
                )
            )
        )
    }

    @Test
    fun upcomingHoursStartAtTheCurrentHour() {
        val hours = forecast(hoursSinceInit = 7.5).upcomingHours(limit = 3)
        assertEquals(listOf("6", "9", "12"), hours.map { it.hour })
        assertEquals(16.0, hours.first().windKnots!!, 0.0)
        assertEquals(21.0, hours.first().gustKnots!!, 0.0)
        assertEquals(270.0, hours.first().directionDegrees!!, 0.0)
        assertEquals(18.0, hours.first().temperatureCelsius!!, 0.0)
    }

    @Test
    fun upcomingHoursAreLimited() {
        assertEquals(11, forecast(hoursSinceInit = 0.0).upcomingHours().size)
        assertEquals(2, forecast(hoursSinceInit = 28.0).upcomingHours().size)
    }

    @Test
    fun formatsWindAndTemperatureInTheChosenUnits() {
        assertEquals("19", windText(10.0, WindSpeedUnit.KILOMETERS_PER_HOUR))
        assertEquals("10", windText(10.0, WindSpeedUnit.KNOTS))
        assertEquals("--", windText(null, WindSpeedUnit.KNOTS))
        assertEquals("68°F", temperatureText(20.0, TemperatureUnit.FAHRENHEIT, Locale.US))
        assertEquals("--", temperatureText(null, TemperatureUnit.CELSIUS, Locale.US))
    }
}
