package org.forescoop.ventus.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenMeteoModelsTest {
    private val all = (9001..9008).map { it.toString() }

    @Test
    fun resetPicksTheFourDefaultsAmongTheModelsShown() {
        assertEquals(setOf("9001", "9002", "9004", "9005"), OpenMeteoModels.defaults(all))
        assertEquals(setOf("9001"), OpenMeteoModels.defaults(listOf("9001", "9003")))
        assertEquals(setOf("9003"), OpenMeteoModels.defaults(listOf("9003")))
    }

    @Test
    fun selectionDropsUnknownIdsAndFallsBackToDefaults() {
        assertEquals(setOf("9001", "9002", "9004", "9005"), OpenMeteoModels.selection("3,45"))
        assertEquals(setOf("9003"), OpenMeteoModels.selection("9003,45"))
        assertEquals("", OpenMeteoModels.stored(setOf("9001", "9002", "9004", "9005")))
    }
}
