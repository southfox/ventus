package org.forescoop.ventus.ui.forecast

import org.junit.Assert.assertEquals
import org.junit.Test

class CircularMeanTest {
    @Test
    fun wrapsAroundNorth() {
        assertEquals(0.0, circularMean(350.0, 10.0) % 360.0, 0.001)
    }

    @Test
    fun averagesPlainAngles() {
        assertEquals(90.0, circularMean(60.0, 120.0), 0.001)
    }
}
