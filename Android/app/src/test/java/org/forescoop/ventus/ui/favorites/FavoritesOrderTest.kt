package org.forescoop.ventus.ui.favorites

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesOrderTest {
    @Test
    fun keepsSavedOrderAndAppendsNewFavoritesSorted() {
        assertEquals(listOf("3", "1", "2", "9"), FavoritesOrder.ordered(setOf("1", "2", "3", "9"), listOf("3", "1")))
    }

    @Test
    fun dropsRemovedAndDuplicateIdsFromTheOrder() {
        assertEquals(listOf("2", "1"), FavoritesOrder.ordered(setOf("1", "2"), listOf("2", "7", "2", "1")))
    }

    @Test
    fun movesAnItemAndIgnoresInvalidMoves() {
        val ids = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), FavoritesOrder.move(ids, 0, 1))
        assertEquals(listOf("c", "a", "b"), FavoritesOrder.move(ids, 2, 0))
        assertEquals(ids, FavoritesOrder.move(ids, 0, 3))
        assertEquals(ids, FavoritesOrder.move(ids, 1, 1))
    }

    @Test
    fun renameTrimsAndBlankClearsTheCustomName() {
        val names = FavoritesOrder.rename(emptyMap(), "1", "  Home beach ")
        assertEquals(mapOf("1" to "Home beach"), names)
        assertEquals(emptyMap<String, String>(), FavoritesOrder.rename(names, "1", " "))
        assertEquals(emptyMap<String, String>(), FavoritesOrder.rename(names, "1", null))
    }
}
