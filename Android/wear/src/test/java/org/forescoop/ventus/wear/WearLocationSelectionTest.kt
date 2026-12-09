package org.forescoop.ventus.wear

import org.junit.Assert.assertEquals
import org.junit.Test

class WearLocationSelectionTest {
    @Test
    fun unsupportedSavedLocationsFallBackToBariloche() {
        val restored = WearLocationSelection.restore(listOf(WearSpot("64141", "Old location")), "64141")

        assertEquals(listOf(WearStore.DEFAULT_SPOT), restored.spots)
        assertEquals("bariloche", restored.selectedId)
    }

    @Test
    fun coordinateLocationsKeepTheirNamesOrderAndSelection() {
        val locations = listOf(
            WearSpot("-38.0055, -57.5426", "Home"),
            WearSpot("tarifa", "Beach")
        )
        val restored = WearLocationSelection.restore(locations, locations.first().id)

        assertEquals(locations, restored.spots)
        assertEquals(locations.first().id, restored.selectedId)
    }

    @Test
    fun unknownSelectionUsesTheFirstRemainingSavedLocation() {
        val home = WearSpot("-38.0055, -57.5426", "Home")
        val restored = WearLocationSelection.restore(listOf(WearSpot("64141", "Old location"), home), "64141")

        assertEquals(listOf(home), restored.spots)
        assertEquals(home.id, restored.selectedId)
    }

    @Test
    fun validSelectedCitySurvivesUnsupportedLocations() {
        val home = WearSpot("-38.0055, -57.5426", "Home")
        val city = WearSpot("tarifa", "Tarifa")
        val restored = WearLocationSelection.restore(listOf(home, WearSpot("261", "Old location"), city), city.id)

        assertEquals(listOf(home, city), restored.spots)
        assertEquals(city.id, restored.selectedId)
    }

    @Test
    fun emptyAndInvalidCoordinatesAlwaysProduceAUsableSelection() {
        for (locations in listOf(emptyList(), listOf(WearSpot("95,10", "Invalid"), WearSpot("", "Empty")))) {
            val restored = WearLocationSelection.restore(locations, null)

            assertEquals(listOf(WearStore.DEFAULT_SPOT), restored.spots)
            assertEquals("bariloche", restored.selectedId)
        }
    }
}
