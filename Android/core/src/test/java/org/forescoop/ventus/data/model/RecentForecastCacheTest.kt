package org.forescoop.ventus.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentForecastCacheTest {
    private val fetchedAt = 1_796_018_400_000L
    private val minute = 60_000L

    @Test
    fun freshWithinThirtyMinutes() {
        val cache = RecentForecastCache<String>()
        cache.store("spot:64141", "Bariloche", fetchedAt)
        val entry = cache.fresh("spot:64141", fetchedAt + 29 * minute)
        assertEquals("Bariloche", entry?.value)
        assertEquals(fetchedAt, entry?.fetchedAtMillis)
    }

    @Test
    fun staleAfterThirtyMinutes() {
        val cache = RecentForecastCache<String>()
        cache.store("spot:64141", "Bariloche", fetchedAt)
        assertNull(cache.fresh("spot:64141", fetchedAt + 30 * minute))
        assertNull(cache.fresh("spot:64141", fetchedAt + 120 * minute))
    }

    @Test
    fun futureFetchTimeIsNotFresh() {
        val cache = RecentForecastCache<String>()
        cache.store("spot:64141", "Bariloche", fetchedAt)
        assertNull(cache.fresh("spot:64141", fetchedAt - minute))
    }

    @Test
    fun keysAreSeparateAndClearRemovesEverything() {
        val cache = RecentForecastCache<String>()
        cache.store(RecentForecastCache.spotKey("64141"), "Bariloche", fetchedAt)
        cache.store(RecentForecastCache.coordinateKey(-41.13191, -71.37728), "Point", fetchedAt)
        val now = fetchedAt + minute
        assertNull(cache.fresh(RecentForecastCache.spotKey("117363"), now))
        assertEquals("Point", cache.fresh(RecentForecastCache.coordinateKey(-41.131912, -71.377284), now)?.value)
        cache.clear()
        assertNull(cache.fresh(RecentForecastCache.spotKey("64141"), now))
    }
}
