//
//  WeatherUnits.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus.ui.common

import java.util.Locale
import kotlin.math.roundToInt

enum class WindSpeedUnit(val label: String) {
    KNOTS("knots"),
    METERS_PER_SECOND("m/s"),
    KILOMETERS_PER_HOUR("km/h"),
    MILES_PER_HOUR("mph"),
    BEAUFORT("Bft");

    fun next(): WindSpeedUnit {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromWindguruPreference(pref: String?): WindSpeedUnit? {
            return when (pref?.trim()?.lowercase()) {
                "knots", "knot", "kt", "kts" -> KNOTS
                "m/s", "ms", "mps", "meters_per_second" -> METERS_PER_SECOND
                "km/h", "kmh", "kph", "kilometers_per_hour" -> KILOMETERS_PER_HOUR
                "mph", "miles_per_hour" -> MILES_PER_HOUR
                "bft", "beaufort" -> BEAUFORT
                else -> null
            }
        }
    }
}

fun formatDashboardWindSpeed(knots: Double?, unit: WindSpeedUnit, locale: Locale = Locale.getDefault()): String {
    if (knots == null) return "—"
    val precision = if (unit == WindSpeedUnit.BEAUFORT) 0 else 1
    return "${String.format(locale, "%.${precision}f", Knots(knots).value(unit))} ${unit.label}"
}

fun formatWindDirection(degrees: Double?, showDegrees: Boolean): String {
    if (degrees == null || !degrees.isFinite()) return "—"
    if (showDegrees) return "${degrees.roundToInt()}°"
    val toward = ((degrees + 180.0) % 360.0 + 360.0) % 360.0
    val arrows = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
    return arrows[((toward + 22.5) / 45.0).toInt() % arrows.size]
}

enum class TemperatureUnit(val label: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F");

    fun next(): TemperatureUnit {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromWindguruPreference(pref: String?): TemperatureUnit? {
            return when (pref?.trim()?.lowercase()) {
                "c", "°c", "celsius" -> CELSIUS
                "f", "°f", "fahrenheit" -> FAHRENHEIT
                else -> null
            }
        }
    }
}

enum class WaveHeightUnit(val label: String) {
    METERS("m"),
    FEET("ft");

    fun next(): WaveHeightUnit {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class PressureUnit(val label: String) {
    HECTOPASCALS("hPa"),
    MILLIBARS("mbar"),
    INCHES_OF_MERCURY("inHg"),
    MILLIMETERS_OF_MERCURY("mmHg");

    fun next(): PressureUnit {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class PrecipitationUnit(val label: String) {
    MILLIMETERS("mm"),
    INCHES("in");

    fun next(): PrecipitationUnit {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class FreezingLevelUnit(val label: String) {
    METERS("m"),
    FEET("ft");

    fun next(): FreezingLevelUnit {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

class Knots(val value: Double) {
    val kmh: Double get() = value * 1.852
    val mph: Double get() = value * 1.15078
    val mps: Double get() = value * 0.514444
    
    val bft: Int
        get() = when {
            value < 1 -> 0
            value < 4 -> 1
            value < 7 -> 2
            value < 11 -> 3
            value < 16 -> 4
            value < 22 -> 5
            value < 28 -> 6
            value < 34 -> 7
            value < 41 -> 8
            value < 48 -> 9
            value < 56 -> 10
            value < 64 -> 11
            else -> 12
        }

    fun value(unit: WindSpeedUnit): Double {
        return when (unit) {
            WindSpeedUnit.KNOTS -> value
            WindSpeedUnit.METERS_PER_SECOND -> mps
            WindSpeedUnit.KILOMETERS_PER_HOUR -> kmh
            WindSpeedUnit.MILES_PER_HOUR -> mph
            WindSpeedUnit.BEAUFORT -> bft.toDouble()
        }
    }
}

data class Temperature(val celsius: Double) {
    fun value(unit: TemperatureUnit): Double {
        return when (unit) {
            TemperatureUnit.CELSIUS -> celsius
            TemperatureUnit.FAHRENHEIT -> celsius * 9 / 5 + 32
        }
    }
}

data class Precipitation(val millimeters: Double) {
    fun value(unit: PrecipitationUnit): Double {
        return when (unit) {
            PrecipitationUnit.MILLIMETERS -> millimeters
            PrecipitationUnit.INCHES -> millimeters / 25.4
        }
    }
}

data class AtmosphericPressure(val hectopascals: Double) {
    fun value(unit: PressureUnit): Double {
        return when (unit) {
            PressureUnit.HECTOPASCALS, PressureUnit.MILLIBARS -> hectopascals
            PressureUnit.INCHES_OF_MERCURY -> hectopascals * 0.0295299830714
            PressureUnit.MILLIMETERS_OF_MERCURY -> hectopascals * 0.750061683
        }
    }
}

data class FreezingLevel(val meters: Double) {
    fun value(unit: FreezingLevelUnit): Double {
        return when (unit) {
            FreezingLevelUnit.METERS -> meters
            FreezingLevelUnit.FEET -> meters * 3.280839895
        }
    }
}

data class WaveHeight(val meters: Double) {
    fun value(unit: WaveHeightUnit): Double {
        return when (unit) {
            WaveHeightUnit.METERS -> meters
            WaveHeightUnit.FEET -> meters * 3.280839895
        }
    }
}
