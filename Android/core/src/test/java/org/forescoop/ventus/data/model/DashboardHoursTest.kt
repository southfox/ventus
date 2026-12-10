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

    @Test
    fun locationDisplayNameAndCoordinateSummaryBehavior() {
        val spot = SpotForecast(
            idSpot = "42", spotName = "Tarifa", latitude = 36.0123, longitude = -5.6045, altitude = 15
        )
        assertEquals("Tarifa", spot.locationDisplayName())
        assertEquals("Custom Place", spot.locationDisplayName("Custom Place"))
        assertEquals("36.0123, -5.6045 · 15 m", spot.coordinateSummary)
        assertEquals(false, spot.isCoordinateLocation)

        val coordSpot = SpotForecast(
            idSpot = "0", spotName = null, latitude = 41.13, longitude = -71.30, altitude = 50
        )
        assertEquals(true, coordSpot.isCoordinateLocation)
        assertEquals("Unknown location", coordSpot.locationDisplayName())
        assertEquals("Point X", coordSpot.locationDisplayName("Point X"))

        val mapPoint = SpotForecast(
            idSpot = "-38.0055, -57.5426", spotName = null, latitude = -38.0055, longitude = -57.5426, altitude = 0
        )
        assertEquals(true, mapPoint.isCoordinateLocation)
        assertEquals("Unknown location", mapPoint.locationDisplayName())
    }

    @Test
    fun graphHoursKeepPastHoursOnTheSameStep() {
        val hours = (0..9).map { it.toString() }
        assertEquals(listOf("1", "4", "7"), steppedHours(hours, "4", 3))
        assertEquals(listOf("0", "2", "4", "6", "8"), steppedHours(hours, "4", 2))
        assertEquals(hours, steppedHours(hours, "4", 1))
        assertEquals(hours, steppedHours(hours, null, 3))
    }
}
