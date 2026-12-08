package org.forescoop.ventus.data.local

import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PreferenceStoreTest {
    private val store = PreferenceStore(RuntimeEnvironment.getApplication())

    @Test
    fun storesAndRemovesValues() = runTest {
        store.saveString("unit", "knots")
        assertEquals("knots", store.getString("unit").first())
        store.remove("unit")
        assertNull(store.getString("unit").first())

        assertEquals(3, store.getInt("step", 3).first())
        store.saveInt("step", 6)
        assertEquals(6, store.getInt("step", 3).first())

        assertFalse(store.getBoolean("alerts", false).first())
        store.saveBoolean("alerts", true)
        assertTrue(store.getBoolean("alerts", false).first())
    }

    @Test
    fun keepsFavoritesTheirOrderAndNames() = runTest {
        store.addFavorite("64141")
        store.addFavorite("1")
        store.removeFavorite("1")
        assertEquals(setOf("64141"), store.getFavorites().first())

        store.saveFavoriteOrder(listOf("64141", "", "2"))
        assertEquals(listOf("64141", "2"), store.getFavoriteOrder().first())

        store.saveFavoriteNames(mapOf("64141" to "Bariloche"))
        assertEquals(mapOf("64141" to "Bariloche"), store.getFavoriteNames().first())
    }
}
