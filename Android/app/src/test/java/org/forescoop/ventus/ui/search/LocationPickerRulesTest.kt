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
    fun statusPrefersFavoritesThenSavedLocations() {
        val keys = setOf(saved.key)
        assertEquals(SavedStatus.FAVORITE, LocationPickerRules.status(PendingLocation.Result(spot), setOf("64141"), keys))
        assertEquals(SavedStatus.MAP_LOCATION, LocationPickerRules.status(PendingLocation.Place(-41.13351, -71.31029, "Home", ""), emptySet(), keys))
        assertEquals(SavedStatus.NEW, LocationPickerRules.status(PendingLocation.Result(spot), emptySet(), keys))
    }

    @Test
    fun freeAccountsOnlySeeSavedSpots() {
        val spotLocation = SavedLocation("Bariloche", spotId = "64141")
        assertEquals(listOf(spotLocation), LocationPickerRules.visibleSaved(listOf(saved, spotLocation), isPro = false))
        assertEquals(2, LocationPickerRules.visibleSaved(listOf(saved, spotLocation), isPro = true).size)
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
        assertTrue(LocationPickerRules.matches(spot, "bari"))
        assertTrue(LocationPickerRules.matches(spot, "argentina"))
        assertTrue(LocationPickerRules.matches(spot, "64141"))
        assertFalse(LocationPickerRules.matches(spot, "6414"))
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
        assertEquals("Argentina · #64141", PendingLocation.Favorite(spot).subtitle)
        assertEquals("-41.1335, -71.3103", PendingLocation.Saved(saved).subtitle)
        assertEquals("Chubut · #9", PendingLocation.Saved(SavedLocation("x", spotId = "9", placeDescription = "Chubut")).subtitle)
    }
}
