package org.forescoop.ventus.ui.common

import org.forescoop.ventus.data.model.ForecastGraphPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date
import java.util.Locale

class WeatherUnitsTest {
    @Test
    fun unitsCycleThroughEveryValue() {
        assertEquals(WindSpeedUnit.KNOTS, WindSpeedUnit.BEAUFORT.next())
        assertEquals(WindSpeedUnit.METERS_PER_SECOND, WindSpeedUnit.KNOTS.next())
        assertEquals(TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT.next())
        assertEquals(WaveHeightUnit.FEET, WaveHeightUnit.METERS.next())
        assertEquals(PressureUnit.HECTOPASCALS, PressureUnit.MILLIMETERS_OF_MERCURY.next())
        assertEquals(PrecipitationUnit.INCHES, PrecipitationUnit.MILLIMETERS.next())
        assertEquals(FreezingLevelUnit.METERS, FreezingLevelUnit.FEET.next())
    }

    @Test
    fun windguruPreferencesMapToUnits() {
        assertEquals(WindSpeedUnit.KNOTS, WindSpeedUnit.fromWindguruPreference(" KTS "))
        assertEquals(WindSpeedUnit.METERS_PER_SECOND, WindSpeedUnit.fromWindguruPreference("m/s"))
        assertEquals(WindSpeedUnit.KILOMETERS_PER_HOUR, WindSpeedUnit.fromWindguruPreference("kmh"))
        assertEquals(WindSpeedUnit.MILES_PER_HOUR, WindSpeedUnit.fromWindguruPreference("mph"))
        assertEquals(WindSpeedUnit.BEAUFORT, WindSpeedUnit.fromWindguruPreference("Bft"))
        assertNull(WindSpeedUnit.fromWindguruPreference("furlongs"))
        assertNull(WindSpeedUnit.fromWindguruPreference(null))
        assertEquals(TemperatureUnit.CELSIUS, TemperatureUnit.fromWindguruPreference("°C"))
        assertEquals(TemperatureUnit.FAHRENHEIT, TemperatureUnit.fromWindguruPreference("fahrenheit"))
        assertNull(TemperatureUnit.fromWindguruPreference("k"))
    }

    @Test
    fun windConversions() {
        val wind = Knots(10.0)
        assertEquals(10.0, wind.value(WindSpeedUnit.KNOTS), 1e-9)
        assertEquals(18.52, wind.value(WindSpeedUnit.KILOMETERS_PER_HOUR), 1e-9)
        assertEquals(11.5078, wind.value(WindSpeedUnit.MILES_PER_HOUR), 1e-9)
        assertEquals(5.14444, wind.value(WindSpeedUnit.METERS_PER_SECOND), 1e-9)
        assertEquals(3.0, wind.value(WindSpeedUnit.BEAUFORT), 0.0)
        val limits = listOf(0.5 to 0, 3.0 to 1, 6.0 to 2, 15.0 to 4, 21.0 to 5, 27.0 to 6, 33.0 to 7, 40.0 to 8, 47.0 to 9, 55.0 to 10, 63.0 to 11, 70.0 to 12)
        limits.forEach { (knots, bft) -> assertEquals("$knots kt", bft, Knots(knots).bft) }
    }

    @Test
    fun otherConversions() {
        assertEquals(212.0, Temperature(100.0).value(TemperatureUnit.FAHRENHEIT), 1e-9)
        assertEquals(100.0, Temperature(100.0).value(TemperatureUnit.CELSIUS), 1e-9)
        assertEquals(1.0, Precipitation(25.4).value(PrecipitationUnit.INCHES), 1e-9)
        assertEquals(25.4, Precipitation(25.4).value(PrecipitationUnit.MILLIMETERS), 1e-9)
        assertEquals(1013.0, AtmosphericPressure(1013.0).value(PressureUnit.MILLIBARS), 1e-9)
        assertEquals(29.914, AtmosphericPressure(1013.0).value(PressureUnit.INCHES_OF_MERCURY), 1e-3)
        assertEquals(759.81, AtmosphericPressure(1013.0).value(PressureUnit.MILLIMETERS_OF_MERCURY), 1e-2)
        assertEquals(3280.84, FreezingLevel(1000.0).value(FreezingLevelUnit.FEET), 1e-2)
        assertEquals(1000.0, FreezingLevel(1000.0).value(FreezingLevelUnit.METERS), 1e-9)
        assertEquals(3.28084, WaveHeight(1.0).value(WaveHeightUnit.FEET), 1e-5)
        assertEquals(1.0, WaveHeight(1.0).value(WaveHeightUnit.METERS), 1e-9)
    }

    @Test
    fun dashboardWindAndDirectionFormatting() {
        assertEquals("—", formatDashboardWindSpeed(null, WindSpeedUnit.KNOTS, Locale.US))
        assertEquals("12.0 knots", formatDashboardWindSpeed(12.0, WindSpeedUnit.KNOTS, Locale.US))
        assertEquals("4 Bft", formatDashboardWindSpeed(12.0, WindSpeedUnit.BEAUFORT, Locale.US))
        assertEquals("—", formatWindDirection(null, true))
        assertEquals("—", formatWindDirection(Double.NaN, false))
        assertEquals("248°", formatWindDirection(247.6, true))
        assertEquals("↓", formatWindDirection(0.0, false))
        assertEquals("→", formatWindDirection(270.0, false))
    }

    @Test
    fun graphPointsMarkAstronomyEvents() {
        fun point(id: String) = ForecastGraphPoint(id, Date(0), 1.0, 2.0, null, 0.0, 0.0, 0.0, 0.0, 0.0)
        assertTrue(point("sun:rise").isAstronomyEvent)
        assertTrue(point("moon:set").isAstronomyEvent)
        assertFalse(point("12").isAstronomyEvent)
    }
}
