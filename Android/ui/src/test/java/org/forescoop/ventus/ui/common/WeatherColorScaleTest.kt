package org.forescoop.ventus.ui.common

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherColorScaleTest {
    @Test
    fun temperatureColorFollowsIosScale() {
        assertEquals(Color(0xFF9ECCFF), WeatherColorScale.temperatureColor(-15.0))
        assertEquals(Color(0xFF599EFF), WeatherColorScale.temperatureColor(-5.0))
        assertEquals(Color(0xFF4CD1F2), WeatherColorScale.temperatureColor(5.0))
        assertEquals(Color(0xFF66CC8C), WeatherColorScale.temperatureColor(15.0))
        assertEquals(Color(0xFFFFCC00), WeatherColorScale.temperatureColor(18.0))
        assertEquals(Color(0xFFFFCC00), WeatherColorScale.temperatureColor(24.9))
        assertEquals(Color(0xFFFF9500), WeatherColorScale.temperatureColor(25.0))
        assertEquals(Color(0xFFFF3B30), WeatherColorScale.temperatureColor(32.0))
    }
}
