package org.forescoop.ventus.ui.widget

import org.forescoop.ventus.ui.R as UiR
import android.content.Context
import java.util.Locale
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.ForecastWidgetDay
import org.forescoop.ventus.data.model.ForecastWidgetEntry
import org.forescoop.ventus.data.model.ForecastWidgetHour
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.ForecastDateFormatter
import org.forescoop.ventus.ui.common.ForecastIntelligence
import org.forescoop.ventus.ui.common.ForecastUnitPreferences
import org.forescoop.ventus.ui.common.Knots
import org.forescoop.ventus.ui.common.Temperature
import org.forescoop.ventus.ui.overview.overviewDays
import org.forescoop.ventus.ui.overview.overviewHours

object WidgetCondition {
    fun labelRes(symbols: List<String>): Int = when {
        symbols.any { it.contains("snow") } -> R.string.widget_cond_snow
        symbols.any { it.contains("rain") || it.contains("drizzle") } -> R.string.widget_cond_rain
        symbols.any { it.contains("fog") } -> R.string.widget_cond_fog
        "cloud.fill" in symbols -> R.string.widget_cond_overcast
        symbols.any { it.startsWith("cloud.sun") || it.startsWith("cloud.moon") } -> R.string.widget_cond_partly
        "cloud" in symbols -> R.string.widget_cond_cloudy
        symbols.any { it.startsWith("wind") || it.startsWith("tornado") || it.startsWith("tropicalstorm") || it.startsWith("hurricane") } -> R.string.widget_cond_windy
        else -> R.string.widget_cond_clear
    }
}

object ForecastWidgetEntryBuilder {

    fun build(
        context: Context,
        forecast: SpotForecast,
        prefs: ForecastUnitPreferences,
        updatedAtMillis: Long = System.currentTimeMillis()
    ): ForecastWidgetEntry {
        val hour = forecast.currentForecastHour ?: forecast.availableForecastHours.firstOrNull() ?: "0"
        val weather = forecast.forecast
        val locale = Locale.getDefault()
        val tempUnit = prefs.temperatureUnit
        fun degrees(celsius: Double) = String.format(locale, "%.0f°", Temperature(celsius).value(tempUnit))

        val tempValue = weather?.temperatureReal(hour) ?: weather?.temperature(hour) ?: 0.0
        val windValue = weather?.windSpeed(hour) ?: 0.0
        val gustValue = weather?.windGustsKnots(hour) ?: 0.0
        val rainValue = weather?.precipitation(hour) ?: weather?.precipitation1(hour) ?: 0.0
        val range = forecast.dailyTemperatureRange(hour)

        fun windText(knots: Double) = String.format(locale, "%.0f %s", Knots(knots).value(prefs.windSpeedUnit), prefs.windSpeedUnit.label)
        val zone = java.util.TimeZone.getTimeZone(forecast.tz ?: "UTC")
        fun middayHour(hours: List<String>): String? = hours.minByOrNull { h ->
            val calendar = java.util.Calendar.getInstance(zone)
            forecast.forecastDate(h)?.let { calendar.time = it }
            kotlin.math.abs(calendar.get(java.util.Calendar.HOUR_OF_DAY) - 12)
        }

        val hourly = forecast.overviewHours(limit = 11).drop(1).map { h ->
            val t = weather?.temperatureReal(h) ?: weather?.temperature(h) ?: 0.0
            ForecastWidgetHour(
                label = ForecastDateFormatter.formatHour(context, forecast.forecastDate(h), forecast.tz),
                symbolName = forecast.weatherSymbolName(h),
                temperature = degrees(t),
                temperatureCelsius = t
            )
        }

        val daily = forecast.overviewDays(context.getString(UiR.string.today), locale, maxDays = 11).map { day ->
            val midday = middayHour(day.hours)
            ForecastWidgetDay(
                wind = midday?.let { weather?.windSpeed(it) }?.let(::windText),
                gust = midday?.let { weather?.windGustsKnots(it) }?.let(::windText),
                windDirectionDegrees = midday?.let { weather?.windDirection(it) },
                label = day.label,
                symbolName = day.symbolName,
                low = degrees(day.low),
                high = degrees(day.high),
                lowValue = day.low,
                highValue = day.high
            )
        }

        val updated = ForecastDateFormatter.formatHour(context, java.util.Date(updatedAtMillis), null)

        return ForecastWidgetEntry(
            locationName = forecast.displayName,
            temperature = String.format(locale, "%.0f%s", Temperature(tempValue).value(tempUnit), tempUnit.label),
            temperatureCelsius = tempValue,
            wind = windText(windValue),
            gust = windText(gustValue),
            windDirection = weather?.windDirectionName(hour) ?: "--",
            windDirectionDegrees = weather?.windDirection(hour) ?: 0.0,
            rain = String.format(locale, "%.1f mm", rainValue),
            humidity = "${weather?.relativeHumidity(hour) ?: 0}%",
            cloudCover = "${weather?.cloudCoverTotal(hour) ?: 0}%",
            pressure = String.format(locale, "%.0f hPa", weather?.seaLevelPressure(hour) ?: 1013.0),
            symbolName = forecast.weatherSymbolName(hour),
            condition = context.getString(WidgetCondition.labelRes(forecast.weatherSymbolNames(hour))),
            high = range?.let { degrees(it.second) } ?: "--",
            low = range?.let { degrees(it.first) } ?: "--",
            insight = ForecastIntelligence.summary(context, forecast, hour, prefs, locale),
            hourly = hourly,
            daily = daily,
            spotId = forecast.idSpot,
            updated = context.getString(R.string.widget_updated, updated)
        )
    }
}
