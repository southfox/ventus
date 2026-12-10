package org.forescoop.ventus.wear

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.forescoop.ventus.data.model.SpotForecast

data class WearHour(
    val hour: String,
    val windKnots: Double?,
    val gustKnots: Double?,
    val directionDegrees: Double?,
    val directionName: String?,
    val temperatureCelsius: Double?,
    val symbolName: String
)

fun SpotForecast.upcomingHours(limit: Int = 24): List<WearHour> {
    val hours = availableForecastHours
    val start = currentForecastHour?.let { hours.indexOf(it) }?.takeIf { it >= 0 } ?: 0
    val weather = forecast
    return hours.drop(start).take(limit).map { hour ->
        WearHour(
            hour = hour,
            windKnots = weather?.windSpeed(hour),
            gustKnots = weather?.windGustsKnots(hour),
            directionDegrees = weather?.windDirection(hour),
            directionName = weather?.windDirectionName(hour),
            temperatureCelsius = weather?.temperatureReal(hour) ?: weather?.temperature(hour),
            symbolName = weatherSymbolName(hour)
        )
    }
}

fun SpotForecast.hourLabel(hour: String, locale: Locale = Locale.getDefault(), skeleton: String = "EEEjm"): String {
    val date = forecastDate(hour) ?: return hour
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
    return SimpleDateFormat(pattern, locale).apply {
        tz?.let { timeZone = TimeZone.getTimeZone(it) }
    }.format(date)
}
