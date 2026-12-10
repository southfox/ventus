package org.forescoop.ventus.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastConditionIconTest {
    private fun day(count: Int = 24, build: (Int) -> ForecastHourCondition = { ForecastHourCondition() }) = (0 until count).map(build)
    private fun symbol(hours: List<ForecastHourCondition>) = ForecastConditionIconResolver.icon(hours).symbolName

    @Test
    fun sunnyDayWithOneWindyHourStaysSunny() {
        val icon = ForecastConditionIconResolver.icon(day { if (it == 15) ForecastHourCondition(beaufort = 7) else ForecastHourCondition() })
        assertEquals("sun.max.fill", icon.symbolName)
        assertFalse(icon.showsWindBadge)
    }

    @Test
    fun persistentStrongWindAddsBadge() {
        val icon = ForecastConditionIconResolver.icon(day { ForecastHourCondition(oktas = 3, beaufort = if (it < 10) 6 else 0) })
        assertEquals("cloud.sun.fill", icon.symbolName)
        assertTrue(icon.showsWindBadge)
    }

    @Test
    fun galeAndStorm() {
        assertEquals("wind", symbol(day { ForecastHourCondition(beaufort = if (it < 8) 8 else 0) }))
        assertEquals(ForecastConditionIconResolver.windSymbolName(11), symbol(day { ForecastHourCondition(beaufort = if (it == 14 || it == 15) 11 else 0) }))
    }

    @Test
    fun oneShowerStaysSunnyButRainyDayIsRain() {
        assertEquals("sun.max.fill", symbol(day { ForecastHourCondition(precipitation = if (it == 16) 0.6 else 0.0) }))
        assertEquals("cloud.rain.fill", symbol(day { ForecastHourCondition(precipitation = if (it < 8) 0.8 else 0.0, oktas = 7) }))
        assertEquals("cloud.heavyrain.fill", symbol(day { ForecastHourCondition(precipitation = if (it < 4) 6.0 else 0.0, oktas = 8) }))
        assertEquals("cloud.sun.rain.fill", symbol(day { ForecastHourCondition(precipitation = if (it < 6) 0.3 else 0.0, oktas = 2) }))
    }

    @Test
    fun steadyDrizzleBelowTheWetHourThresholdIsRain() {
        assertEquals("cloud.drizzle.fill", symbol(day { if (it < 15) ForecastHourCondition(precipitation = 0.1 + (it % 2) * 0.05, oktas = 7) else ForecastHourCondition(oktas = 7) }))
        assertEquals("cloud.rain.fill", symbol(day { if (it < 20) ForecastHourCondition(precipitation = 0.15, oktas = 7) else ForecastHourCondition(oktas = 7) }))
    }

    @Test
    fun traceAmountsStayDry() {
        assertEquals("cloud", symbol(day { if (it < 4) ForecastHourCondition(precipitation = 0.1, oktas = 7) else ForecastHourCondition(oktas = 7) }))
        assertEquals("cloud", symbol(day { ForecastHourCondition(precipitation = 0.04, oktas = 7) }))
        assertEquals("cloud", symbol(day { if (it < 4) ForecastHourCondition(precipitation = 0.3, oktas = 7) else ForecastHourCondition(oktas = 7) }))
        assertEquals("cloud", symbol(day { if (it < 15) ForecastHourCondition(precipitation = 0.1, phase = PrecipitationPhase.SNOW, oktas = 7) else ForecastHourCondition(oktas = 7) }))
    }

    @Test
    fun snowSleetAndBlizzard() {
        assertEquals("cloud.snow.fill", symbol(day { ForecastHourCondition(precipitation = if (it < 6) 0.5 else 0.0, phase = PrecipitationPhase.SNOW, oktas = 8) }))
        assertEquals("cloud.sleet.fill", symbol(day { ForecastHourCondition(precipitation = if (it < 6) 0.5 else 0.0, phase = PrecipitationPhase.SLEET, oktas = 8) }))
        assertEquals("wind.snow", symbol(day { ForecastHourCondition(precipitation = if (it < 8) 0.5 else 0.0, phase = PrecipitationPhase.SNOW, oktas = 8, beaufort = if (it < 8) 8 else 0) }))
    }

    @Test
    fun nightWithAndWithoutMoon() {
        assertEquals("moon.stars.fill", symbol(day(8) { ForecastHourCondition(isNight = true, isMoonVisible = true) }))
        assertEquals("sparkles", symbol(day(8) { ForecastHourCondition(isNight = true) }))
        assertEquals("cloud.moon.fill", symbol(day(8) { ForecastHourCondition(oktas = 3, isNight = true, isMoonVisible = true) }))
        assertEquals("cloud", symbol(day(8) { ForecastHourCondition(oktas = 3, isNight = true) }))
        assertEquals("cloud.rain.fill", symbol(day(8) { ForecastHourCondition(precipitation = 0.4, oktas = 2, isNight = true) }))
    }

    @Test
    fun skyLevelsFogAndHeat() {
        assertEquals("cloud", symbol(day { ForecastHourCondition(oktas = 6) }))
        assertEquals("cloud.fill", symbol(day { ForecastHourCondition(oktas = 8) }))
        assertEquals("sun.haze.fill", symbol(day { ForecastHourCondition(temperature = 33.0) }))
        assertEquals("cloud.fog.fill", symbol(day { ForecastHourCondition(oktas = if (it < 10) 8 else 5, isFoggy = it < 10) }))
        assertEquals("sun.max.fill", symbol(emptyList()))
    }

    @Test
    fun phaseRuleMatchesApple() {
        assertEquals(PrecipitationPhase.SNOW, PrecipitationPhase.of(900.0, 1030.0, 5.0))
        assertEquals(PrecipitationPhase.RAIN, PrecipitationPhase.of(null, 0.0, 5.0))
        assertEquals(PrecipitationPhase.SLEET, PrecipitationPhase.of(null, 0.0, 2.0))
        assertEquals(PrecipitationPhase.SNOW, PrecipitationPhase.of(null, 0.0, 0.0))
    }
}
