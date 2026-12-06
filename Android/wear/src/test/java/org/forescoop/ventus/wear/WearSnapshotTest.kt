package org.forescoop.ventus.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WearSnapshotTest {
    private val hour = WearSnapshotHour("Sat 14:00", "14:00", 12.0, 18.0, 270.0, "W", 18.0, "sun.max.fill")

    @Test
    fun freshForThirtyMinutes() {
        val snapshot = WearSnapshot("43", "Tarifa", fetchedAtMillis = 1_000_000L, hours = listOf(hour))
        assertTrue(snapshot.isFresh(1_000_000L))
        assertTrue(snapshot.isFresh(1_000_000L + WearSnapshot.MAX_AGE_MILLIS - 1))
        assertFalse(snapshot.isFresh(1_000_000L + WearSnapshot.MAX_AGE_MILLIS))
        assertFalse(snapshot.isFresh(999_999L))
    }

    @Test
    fun currentIsTheFirstHour() {
        assertEquals(hour, WearSnapshot("43", "Tarifa", 0, listOf(hour, hour.copy(label = "later"))).current)
        assertNull(WearSnapshot("43", "Tarifa", 0, emptyList()).current)
    }

    @Test
    fun snapshotsBelongToTheAccountThatFetchedThem() {
        val signedOut = WearSnapshot("43", "Tarifa", 0L, emptyList())
        assertTrue(signedOut.belongsTo(""))
        assertFalse(signedOut.belongsTo("rider"))
        val pro = signedOut.copy(account = "rider")
        assertTrue(pro.belongsTo("rider"))
        assertFalse(pro.belongsTo(""))
        assertFalse(pro.belongsTo("other"))
    }
}
