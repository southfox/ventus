package org.forescoop.ventus.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardHoursTest {
    @Test
    fun selectingLoadedModelPreservesLocationAndDoesNotMutateOriginal() {
        val source = SpotForecast(
            idSpot = "42", spotName = "Test", latitude = 12.0, longitude = -30.0,
            currentModel = "3", forecasts = listOf(
                ForecastModel("3", Forecast(modelName = "First")),
                ForecastModel("8", Forecast(modelName = "Second")),
                ForecastModel("9", null)
            )
        )
        val selected = source.selectingModel("8")!!
        assertEquals("Second", selected.forecast?.modelName)
        assertEquals("First", source.forecast?.modelName)
        assertEquals("42", selected.idSpot)
        assertEquals(12.0, selected.latitude, 0.0)
        assertNull(source.selectingModel("9"))
        assertNull(source.selectingModel("unknown"))
    }
    @Test
    fun startsAtCurrentHourAndUsesConfiguredStep() {
        val hours = listOf("0", "1", "2", "3", "4", "5", "6", "7")
        assertEquals(listOf("2", "5"), steppedDashboardHours(hours, "2", 3))
        assertEquals(listOf("2", "3", "4", "5", "6", "7"), steppedDashboardHours(hours, "2", 1))
    }

    @Test
    fun handlesMissingOrUnmatchedAnchor() {
        val hours = listOf("0", "3", "6", "9")
        assertEquals(hours, steppedDashboardHours(hours, null, 3))
        assertEquals(listOf("6", "9"), steppedDashboardHours(hours, "4", 3))
        assertEquals(emptyList<String>(), steppedDashboardHours(emptyList(), "0", 3))
    }
}
