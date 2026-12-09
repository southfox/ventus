package org.forescoop.ventus.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationPickerRulesTest {
    private val saved = SavedLocation("Home", latitude = -41.1335, longitude = -71.3103)

    @Test
    fun remoteSearchNeedsTwoCharactersAndSkipsIds() {
        assertFalse(LocationPickerRules.runsRemoteSearch("B"))
        assertTrue(LocationPickerRules.runsRemoteSearch("Ba"))
        assertFalse(LocationPickerRules.runsRemoteSearch("64141"))
        assertTrue(LocationPickerRules.isNumeric("64141"))
        assertFalse(LocationPickerRules.isNumeric(""))
    }

    @Test
    fun statusFindsSavedLocations() {
        val keys = setOf(saved.key)
        assertEquals(SavedStatus.MAP_LOCATION, LocationPickerRules.status(PendingLocation.Place(-41.13351, -71.31029, "Home", ""), keys))
        assertEquals(SavedStatus.NEW, LocationPickerRules.status(PendingLocation.Place(-38.0, -57.5, "Mar del Plata", ""), keys))
    }

    @Test
    fun addingReplacesTheSameLocationAndMovingStaysInBounds() {
        val other = SavedLocation("Cerro", spotId = "1")
        val list = LocationPickerRules.adding(listOf(saved, other), saved.copy(name = "Casa"))
        assertEquals(listOf("Cerro", "Casa"), list.map { it.name })
        assertEquals(listOf("Casa", "Cerro"), LocationPickerRules.moving(list, 1, 0).map { it.name })
        assertEquals(list, LocationPickerRules.moving(list, 1, 2))
    }

    @Test
    fun matchingUsesNameDescriptionAndExactId() {
        val bariloche = SavedLocation("Bariloche", spotId = "bariloche", placeDescription = "Argentina")
        assertTrue(LocationPickerRules.matches(bariloche, "bari"))
        assertTrue(LocationPickerRules.matches(bariloche, "argentina"))
        assertTrue(LocationPickerRules.matches(bariloche, "bariloche"))
        assertFalse(LocationPickerRules.matches(bariloche, "64141"))
        assertTrue(LocationPickerRules.matches(SavedLocation("x", spotId = "9", placeDescription = "Chubut"), "chub"))
    }

    @Test
    fun subtitlesMatchTheApplePicker() {
        assertEquals("-41.1335, -71.3103", PendingLocation.Saved(saved).subtitle)
        assertEquals("Chubut", PendingLocation.Saved(SavedLocation("x", spotId = "9", placeDescription = "Chubut")).subtitle)
    }

    @Test
    fun savedPlacesWithoutCoordinatesNeedAKnownCity() {
        assertTrue(LocationPickerRules.canLocate(SavedLocation("Tarifa", spotId = "tarifa")))
        assertTrue(LocationPickerRules.canLocate(SavedLocation("Point", spotId = "-38.0055, -57.5426")))
        assertTrue(LocationPickerRules.canLocate(SavedLocation("Home", latitude = -38.0, longitude = -57.5, spotId = "533502")))
        assertFalse(LocationPickerRules.canLocate(SavedLocation("Old", spotId = "64141")))
    }
}
