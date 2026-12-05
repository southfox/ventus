
package org.forescoop.ventus.ui.forecast

import org.forescoop.ventus.data.model.CustomColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ForecastGraphScaleTest {
    @Test
    fun profileWindThresholdsBecomeKnotStopsInOrder() {
        val stops = ForecastGraphScale.stopsFrom(
            listOf(
                CustomColor(info = "37", red = 255f),
                CustomColor(info = "0", blue = 255f),
                CustomColor(info = "bad", green = 255f)
            ),
            thresholdScale = 1 / 1.852
        )
        assertEquals(2, stops.size)
        assertEquals(0.0, stops[0].value, 0.0)
        assertEquals(1f, stops[0].blue, 0f)
        assertEquals(37 / 1.852, stops[1].value, 0.001)
        assertEquals(1f, stops[1].red, 0f)
    }

    @Test
    fun colorClampsOutsideTheScale() {
        val stops = ForecastGraphScale.temperatureCelsius
        assertEquals(stops.first().color, ForecastGraphScale.color(-40.0, stops))
        assertEquals(stops.last().color, ForecastGraphScale.color(60.0, stops))
    }
}
