package org.forescoop.ventus.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotSearchRulesTest {
    @Test
    fun blankQueryIsIdle() = assertEquals(SearchPhase.IDLE, SpotSearchRules.phaseFor("  "))

    @Test
    fun shortTextNeedsMoreCharactersButShortIdsSearch() {
        assertEquals(SearchPhase.TOO_SHORT, SpotSearchRules.phaseFor("Ta"))
        assertNull(SpotSearchRules.phaseFor("43"))
        assertNull(SpotSearchRules.phaseFor("Tar"))
    }

    @Test
    fun recentsMoveToTheTopWithoutDuplicatesAndAreCapped() {
        val recents = (1..8).map { SearchSpot("$it", "Spot $it", null) }
        val updated = SpotSearchRules.addRecent(recents, SearchSpot("5", "Spot 5", null))
        assertEquals("5", updated.first().id)
        assertEquals(8, updated.size)
        assertEquals(8, updated.map { it.id }.toSet().size)
        assertEquals(SpotSearchRules.RECENT_LIMIT, SpotSearchRules.addRecent(recents, SearchSpot("9", null, null)).size)
    }

    @Test
    fun onlyNonFavoriteSelectionsCanBeSaved() {
        val spot = SearchSpot("1", "A", null)
        assertTrue(SpotSearchState(selected = spot).canSaveSelection)
        assertFalse(SpotSearchState(selected = spot, favorites = listOf(spot)).canSaveSelection)
        assertFalse(SpotSearchState().canSaveSelection)
    }
}
