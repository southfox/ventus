package org.forescoop.ventus.ui.forecast

import java.util.Date
import org.forescoop.ventus.data.model.ForecastGraphPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphLayerSelectionTest {
    private val all = GraphLayer.entries.toSet()

    @Test
    fun toggleHidesAndShowsALayer() {
        val hidden = GraphLayerSelection.toggle(all, GraphLayer.HUMIDITY)
        assertFalse(GraphLayer.HUMIDITY in hidden)
        assertEquals(all, GraphLayerSelection.toggle(hidden, GraphLayer.HUMIDITY))
    }

    @Test
    fun showOnlyIsolatesAndThenRestores() {
        val only = GraphLayerSelection.showOnly(all, GraphLayer.WIND, all)
        assertEquals(setOf(GraphLayer.WIND), only)
        assertEquals(all, GraphLayerSelection.showOnly(only, GraphLayer.WIND, all))
    }

    @Test
    fun waveIsOnlyAvailableWithWaveData() {
        assertFalse(GraphLayer.WAVE in GraphLayerSelection.available(listOf(point(0))))
        assertTrue(GraphLayer.WAVE in GraphLayerSelection.available(listOf(point(0, wave = 1.2))))
    }

    @Test
    fun nearestIndexPicksTheClosestSample() {
        val samples = listOf(point(0), point(3), point(6))
        assertEquals(1, GraphLayerSelection.nearestIndex(samples, Date(4 * 3_600_000L)))
        assertEquals(2, GraphLayerSelection.nearestIndex(samples, Date(20 * 3_600_000L)))
        assertNull(GraphLayerSelection.nearestIndex(emptyList(), Date(0)))
    }

    private fun point(hour: Int, wave: Double? = null) = ForecastGraphPoint(
        id = "$hour", date = Date(hour * 3_600_000L), wind = 10.0, gust = 15.0, direction = 90.0,
        cloudCover = 20.0, humidity = 70.0, pressure = 1015.0, temperature = 18.0, precipitation = 0.0, wave = wave
    )
}
