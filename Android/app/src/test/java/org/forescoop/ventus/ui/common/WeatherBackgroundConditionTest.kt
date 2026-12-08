package org.forescoop.ventus.ui.common

import org.forescoop.ventus.data.model.SpotForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class WeatherBackgroundConditionTest {
    private fun condition(symbols: List<String>, rain: Double = 0.0, temp: Double = 15.0, humidity: Int = 50, clouds: Int = 0) =
        WeatherBackgroundCondition(symbols, rain, 10.0, 15.0, 90.0, clouds, humidity, temp, Date(0))

    @Test
    fun symbolsDriveTheScene() {
        val sunnyShower = condition(listOf("wb_sunny", "rain"), rain = 2.0)
        assertTrue(sunnyShower.isSunny)
        assertTrue(sunnyShower.isRainy)
        assertTrue(sunnyShower.hasPrecipitation)
        assertTrue(sunnyShower.showsRainbow)
        assertFalse(sunnyShower.isHeavyRain)
        assertTrue(condition(listOf("rain"), rain = 9.0).isHeavyRain)
        assertTrue(condition(listOf("nightlight")).isNight)
        assertTrue(condition(listOf("sparkles")).isNight)
        assertTrue(condition(listOf("cloud")).isCloudy)
        assertTrue(condition(listOf("wind")).isWindy)
        assertTrue(condition(listOf("tornado")).isWindy)
        assertTrue(condition(listOf("snow", "wb_sunny"), rain = 1.0).isSnowy)
        assertFalse(condition(listOf("snow", "wb_sunny"), rain = 1.0).showsRainbow)
        assertTrue(condition(listOf("fog")).isFoggy)
        assertTrue(condition(emptyList(), humidity = 96, clouds = 85).isFoggy)
        assertFalse(condition(emptyList(), humidity = 96, clouds = 50).isFoggy)
    }

    @Test
    fun temperatureAndWindDerivedValues() {
        assertTrue(condition(emptyList(), temp = 0.0).isFreezing)
        assertTrue(condition(emptyList(), temp = 31.0).isHot)
        assertFalse(condition(emptyList(), temp = 20.0).isHot)
        assertEquals(270.0, condition(emptyList()).windTravelDirectionDegrees, 0.0)
    }

    @Test
    fun aForecastWithoutDataUsesDefaults() {
        val condition = WeatherBackgroundCondition(SpotForecast(idSpot = "1"))
        assertEquals(0.0, condition.precipitationMillimeters, 0.0)
        assertEquals(270.0, condition.windDirectionDegrees, 0.0)
        assertEquals(0, condition.cloudCoverPercent)
    }
}
