package org.forescoop.ventus.wear

import org.forescoop.ventus.data.model.SpotForecast
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CachedForecastTest {
    private val fetchedAt = 1_000_000_000L
    private val entry = CachedForecast(SpotForecast(idSpot = "bariloche"), fetchedAt)

    @Test
    fun freshWithinTheSnapshotWindow() {
        assertTrue(entry.isFresh(fetchedAt))
        assertTrue(entry.isFresh(fetchedAt + WearSnapshot.MAX_AGE_MILLIS - 1))
    }

    @Test
    fun staleAfterTheWindowOrWithAFutureTimestamp() {
        assertFalse(entry.isFresh(fetchedAt + WearSnapshot.MAX_AGE_MILLIS))
        assertFalse(entry.isFresh(fetchedAt - 1))
    }
}
