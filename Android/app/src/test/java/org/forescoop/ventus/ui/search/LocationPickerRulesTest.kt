package org.forescoop.ventus.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationPickerRulesTest {
    private val spot = SearchSpot("64141", "Bariloche", "Argentina")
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
    fun favoritesBecomeSavedLocationsWithCityCoordinates() {
        val existing = listOf(SavedLocation("Bariloche", spotId = "64141"))
        val migrated = LocationPickerRules.migratingFavorites(existing, listOf("64141", "43", "999"), mapOf("999" to "Home spot"))
        assertEquals(listOf("64141", "43", "999"), migrated.map { it.spotId })
        assertEquals("Tarifa", migrated[1].name)
        assertEquals(36.0139, migrated[1].latitude!!, 0.0)
        assertEquals("Home spot", migrated[2].name)
        assertEquals(null, migrated[2].latitude)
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
        val bariloche = SavedLocation("Bariloche", spotId = "64141", placeDescription = "Argentina")
        assertTrue(LocationPickerRules.matches(bariloche, "bari"))
        assertTrue(LocationPickerRules.matches(bariloche, "argentina"))
        assertTrue(LocationPickerRules.matches(bariloche, "64141"))
        assertFalse(LocationPickerRules.matches(bariloche, "6414"))
        assertTrue(LocationPickerRules.matches(SavedLocation("x", spotId = "9", placeDescription = "Chubut"), "chub"))
    }

    @Test
    fun recentsMigrateWithoutDuplicates() {
        val existing = listOf(SavedLocation("Bariloche", spotId = "64141"))
        val migrated = LocationPickerRules.migratingRecents(existing, listOf(spot, SearchSpot("2", null, "Chile")))
        assertEquals(listOf("64141", "2"), migrated.map { it.spotId })
        assertEquals("#2", migrated.last().name)
    }

    @Test
    fun subtitlesMatchTheApplePicker() {
        assertEquals("-41.1335, -71.3103", PendingLocation.Saved(saved).subtitle)
        assertEquals("Chubut · #9", PendingLocation.Saved(SavedLocation("x", spotId = "9", placeDescription = "Chubut")).subtitle)
    }
}
