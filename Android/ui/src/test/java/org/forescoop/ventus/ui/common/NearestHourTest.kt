package org.forescoop.ventus.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearestHourTest {
    private val hours = listOf("0", "3", "6", "9")

    @Test
    fun keepsAnExactHour() = assertEquals("6", nearestHour("6", hours))

    @Test
    fun snapsToTheClosestSteppedHour() {
        assertEquals("3", nearestHour("4", hours))
        assertEquals("6", nearestHour("5", hours))
        assertEquals("9", nearestHour("14", hours))
    }

    @Test
    fun returnsNullWithoutAnHour() {
        assertNull(nearestHour(null, hours))
        assertNull(nearestHour("x", hours))
    }
}
