package org.forescoop.ventus.openmeteo

import org.forescoop.ventus.data.provider.ForecastModelSelection
import org.junit.Assert.assertEquals
import org.junit.Test

class ForecastModelSelectionTest {
    private val provider = OpenMeteoForecastProvider()
    private val all = (9001..9008).map { it.toString() }

    @Test
    fun resetPicksTheFourDefaultsAmongTheModelsShown() {
        assertEquals(setOf("9001", "9002", "9004", "9005"), ForecastModelSelection.defaults(all, provider))
        assertEquals(setOf("9001"), ForecastModelSelection.defaults(listOf("9001", "9003"), provider))
        assertEquals(setOf("9003"), ForecastModelSelection.defaults(listOf("9003"), provider))
    }

    @Test
    fun selectionDropsUnknownIdsAndFallsBackToDefaults() {
        assertEquals(setOf("9001", "9002", "9004", "9005"), ForecastModelSelection.selection("3,45", provider))
        assertEquals(setOf("9003"), ForecastModelSelection.selection("9003,45", provider))
        assertEquals("", ForecastModelSelection.stored(setOf("9001", "9002", "9004", "9005"), provider))
    }
}
