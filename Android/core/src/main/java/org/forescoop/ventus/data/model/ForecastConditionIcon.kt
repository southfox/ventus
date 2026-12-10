package org.forescoop.ventus.data.model

import java.util.Date
import org.forescoop.ventus.ui.common.Knots

enum class PrecipitationPhase { RAIN, SLEET, SNOW;
    companion object {
        fun of(freezingLevelMeters: Double?, altitudeMeters: Double, temperatureCelsius: Double): PrecipitationPhase = when {
            freezingLevelMeters != null && freezingLevelMeters <= altitudeMeters -> SNOW
            temperatureCelsius > 3 -> RAIN
            temperatureCelsius >= 1 -> SLEET
            else -> SNOW
        }
    }
}

data class ForecastHourCondition(
    val precipitation: Double = 0.0,
    val phase: PrecipitationPhase = PrecipitationPhase.RAIN,
    val oktas: Int = 0,
    val beaufort: Int = 0,
    val isFoggy: Boolean = false,
    val temperature: Double = 15.0,
    val isNight: Boolean = false,
    val isMoonVisible: Boolean = false
)

data class ForecastConditionIcon(val symbolName: String, val showsWindBadge: Boolean)

object ForecastConditionIconResolver {
    const val WET_HOUR = 0.2
    const val RAIN_SHARE = 0.25
    const val RAIN_TOTAL = 5.0
    const val HEAVY_RAIN_TOTAL = 20.0
    const val HEAVY_RAIN_HOUR = 8.0
    const val DRIZZLE_TOTAL = 2.0
    const val DRIZZLE_DAY_TOTAL = 1.0
    const val SNOW_SHARE = 0.2
    const val SNOW_TOTAL = 2.0
    const val GALE_BEAUFORT = 8
    const val GALE_SHARE = 0.25
    const val STORM_BEAUFORT = 10
    const val STRONG_BEAUFORT = 6
    const val STRONG_SHARE = 1.0 / 3.0
    const val FOG_SHARE = 1.0 / 3.0
    const val HOT_TEMPERATURE = 30.0

    private val windLadder = listOf(
        "wind", "wind.circle", "wind.circle.fill",
        "tornado", "tornado.circle", "tornado.circle.fill",
        "tropicalstorm", "tropicalstorm.circle", "tropicalstorm.circle.fill",
        "hurricane", "hurricane.circle", "hurricane.circle.fill"
    )

    fun windSymbolName(beaufort: Int): String? =
        if (beaufort <= 0) null else windLadder[minOf(beaufort, windLadder.size) - 1]

    fun icon(hours: List<ForecastHourCondition>): ForecastConditionIcon {
        if (hours.isEmpty()) return ForecastConditionIcon("sun.max.fill", false)
        val count = hours.size.toDouble()
        val isNight = hours.all { it.isNight }
        val nightHours = hours.filter { it.isNight }
        val isMoonVisible = isNight && nightHours.count { it.isMoonVisible } * 2 >= nightHours.size
        val averageOktas = hours.sumOf { it.oktas }.toDouble() / count
        val isMostlyClear = averageOktas <= 4.5
        fun share(predicate: (ForecastHourCondition) -> Boolean) = hours.count(predicate) / count

        val stormHours = hours.filter { it.beaufort >= STORM_BEAUFORT }
        if (stormHours.size >= minOf(2, hours.size)) {
            windSymbolName(stormHours.maxOf { it.beaufort })?.let { return ForecastConditionIcon(it, false) }
        }

        val wetHours = hours.filter { it.precipitation >= WET_HOUR }
        val frozenHours = wetHours.filter { it.phase != PrecipitationPhase.RAIN }
        val frozenTotal = frozenHours.sumOf { it.precipitation }
        val isGale = share { it.beaufort >= GALE_BEAUFORT } >= GALE_SHARE
        val showsBadge = share { it.beaufort >= STRONG_BEAUFORT } >= STRONG_SHARE

        if (frozenHours.size / count >= SNOW_SHARE || frozenTotal >= SNOW_TOTAL) {
            if (isGale) return ForecastConditionIcon("wind.snow", false)
            val isSleet = frozenHours.count { it.phase == PrecipitationPhase.SLEET } * 2 > frozenHours.size
            return ForecastConditionIcon(if (isSleet) "cloud.sleet.fill" else "cloud.snow.fill", showsBadge)
        }

        val liquidHours = hours.filter { it.precipitation > 0 && it.phase == PrecipitationPhase.RAIN }
        val rainTotal = liquidHours.sumOf { it.precipitation }
        val isSteadyDrizzle = rainTotal >= DRIZZLE_DAY_TOTAL && liquidHours.size / count >= RAIN_SHARE
        if (wetHours.size / count >= RAIN_SHARE || rainTotal >= RAIN_TOTAL || isSteadyDrizzle) {
            val heaviestHour = wetHours.maxOfOrNull { it.precipitation } ?: 0.0
            val symbol = when {
                rainTotal >= HEAVY_RAIN_TOTAL || heaviestHour >= HEAVY_RAIN_HOUR -> "cloud.heavyrain.fill"
                isMostlyClear -> if (isNight) (if (isMoonVisible) "cloud.moon.rain.fill" else "cloud.rain.fill") else "cloud.sun.rain.fill"
                rainTotal < DRIZZLE_TOTAL -> "cloud.drizzle.fill"
                else -> "cloud.rain.fill"
            }
            return ForecastConditionIcon(symbol, showsBadge)
        }

        if (isGale) return ForecastConditionIcon("wind", false)
        if (share { it.isFoggy } >= FOG_SHARE) return ForecastConditionIcon("cloud.fog.fill", showsBadge)

        val symbol = when {
            averageOktas < 2.5 -> when {
                isNight -> if (isMoonVisible) "moon.stars.fill" else "sparkles"
                hours.maxOf { it.temperature } >= HOT_TEMPERATURE -> "sun.haze.fill"
                else -> "sun.max.fill"
            }
            averageOktas < 4.5 -> if (isNight) (if (isMoonVisible) "cloud.moon.fill" else "cloud") else "cloud.sun.fill"
            averageOktas < 7.5 -> "cloud"
            else -> "cloud.fill"
        }
        return ForecastConditionIcon(symbol, showsBadge)
    }
}

fun SpotForecast.hourCondition(hour: String?): ForecastHourCondition {
    val date = forecastDate(hour) ?: Date()
    val night = !isDaylight(date)
    val weather = forecast
    val cloudCover = weather?.cloudCoverTotal(hour) ?: 0
    val humidity = weather?.relativeHumidity(hour) ?: 0
    val temperature = weather?.temperatureReal(hour) ?: weather?.temperature(hour) ?: 0.0
    val precipitation = weather?.precipitation1(hour) ?: weather?.precipitation(hour)?.div(3.0) ?: 0.0
    return ForecastHourCondition(
        precipitation = precipitation,
        phase = PrecipitationPhase.of(weather?.freezingLevelHeightInMeters(hour), altitude.toDouble(), temperature),
        oktas = Math.round(cloudCover / 100.0 * 8.0).toInt(),
        beaufort = Knots(weather?.windSpeed(hour) ?: 0.0).bft,
        isFoggy = humidity >= 95 && cloudCover >= 80,
        temperature = weather?.temperature(hour) ?: temperature,
        isNight = night,
        isMoonVisible = night && isMoonVisible(date)
    )
}

fun SpotForecast.conditionIcon(hours: List<String>): ForecastConditionIcon =
    ForecastConditionIconResolver.icon(hours.map { hourCondition(it) })

fun SpotForecast.isMoonVisible(date: Date): Boolean {
    val info = runCatching { ForecastMoonCalendar.info(this, date) }.getOrNull() ?: return false
    if (info.illumination < 0.1) return false
    val rise = info.moonrise
    val set = info.moonset
    return when {
        rise != null && set != null -> if (rise < set) date >= rise && date < set else date >= rise || date < set
        rise != null -> date >= rise
        set != null -> date < set
        else -> true
    }
}
