package org.forescoop.ventus.ui.overview

import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.TimeWeather
import org.forescoop.ventus.data.model.TypeOfWeather
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class OverviewDataTest {
    private fun spot(hours: IntRange): SpotForecast {
        val midnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis / 1000
        val keys = hours.map { it.toString() }
        return SpotForecast(
            idSpot = "1", tz = "UTC", currentModel = "3",
            forecasts = listOf(
                ForecastModel(
                    "3",
                    Forecast(
                        initStamp = midnight,
                        weathers = mapOf(
                            TypeOfWeather.WINDSPD.name to TimeWeather(keys.associateWith { 5.0 }),
                            TypeOfWeather.TMP.name to TimeWeather(keys.associateWith { it.toDouble() })
                        )
                    )
                )
            )
        )
    }

    @Test
    fun hoursStartAtTheCurrentHour() {
        val forecast = spot(0..71)
        val current = forecast.currentForecastHour!!
        val hours = forecast.overviewHours(limit = 5)
        assertEquals(current, hours.first())
        assertEquals(5, hours.size)
        assertEquals((current.toInt() until current.toInt() + 5).map { it.toString() }, hours)
    }

    @Test
    fun daysGroupHoursByLocalDateWithLowAndHigh() {
        val days = spot(0..71).overviewDays("Today", Locale.US)
        assertEquals(3, days.size)
        assertEquals("Today", days[0].label)
        assertEquals(0.0, days[0].low, 0.0)
        assertEquals(23.0, days[0].high, 0.0)
        assertEquals(24.0, days[1].low, 0.0)
        assertEquals(47.0, days[1].high, 0.0)
        assertEquals(71.0, days[2].high, 0.0)
    }

    @Test
    fun daysAreLimited() {
        assertEquals(2, spot(0..71).overviewDays("Today", Locale.US, maxDays = 2).size)
    }
}
