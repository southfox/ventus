package org.forescoop.ventus.data.provider

import kotlinx.coroutines.runBlocking
import org.forescoop.ventus.data.model.SpotForecast
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ForecastProviderRegistryTest {
    private class FakeProvider(override val id: String, override val name: String = id) : ForecastProvider {
        override val models = listOf(ForecastModelInfo("$id-1", "One", "Lab"), ForecastModelInfo("$id-2", "Two", "Lab"), ForecastModelInfo("$id-3", "Three", "Lab"))
        override val defaultModelIds = listOf("$id-1", "$id-2")
        override suspend fun forecast(location: ForecastLocation, modelIds: List<String>): SpotForecast = throw UnsupportedOperationException()
        override suspend fun searchPlaces(query: String, languageCode: String) = listOf(ForecastLocation(1.0, 2.0, query))
    }

    @After
    fun tearDown() = ForecastProviderRegistry.removeAll()

    @Test
    fun withoutProvidersTheCurrentOneIsUnavailable() {
        assertSame(UnavailableForecastProvider, ForecastProviderRegistry.current)
    }

    @Test(expected = ForecastUnavailableException::class)
    fun unavailableProviderThrows() {
        runBlocking { UnavailableForecastProvider.searchPlaces("Bariloche", "en") }
    }

    @Test
    fun registeringTheSameIdReplacesIt() {
        ForecastProviderRegistry.register(FakeProvider("a", "First"))
        ForecastProviderRegistry.register(FakeProvider("b"))
        ForecastProviderRegistry.register(FakeProvider("a", "Second"))
        assertEquals(listOf("b", "a"), ForecastProviderRegistry.providers.map { it.id })
        assertEquals("Second", ForecastProviderRegistry.providers.last().name)
        assertEquals("b", ForecastProviderRegistry.current.id)
    }

    @Test
    fun modelSelectionKeepsKnownIdsAndFallsBackToDefaults() {
        val provider = FakeProvider("p")
        assertEquals(setOf("p-1", "p-2"), ForecastModelSelection.selection("x,y", provider))
        assertEquals(setOf("p-3"), ForecastModelSelection.selection(" p-3 ,x", provider))
        assertEquals("", ForecastModelSelection.stored(setOf("p-1", "p-2"), provider))
        assertEquals("p-1,p-3", ForecastModelSelection.stored(setOf("p-3", "p-1", "x"), provider))
        assertEquals(setOf("p-3"), ForecastModelSelection.defaults(listOf("p-3"), provider))
    }

    @Test
    fun locationIdAndSubtitle() {
        val location = ForecastLocation(-41.12812, -71.34801, "Bariloche", "Río Negro", "Argentina")
        assertEquals("-41.1281, -71.3480", location.id)
        assertEquals("Río Negro, Argentina", location.subtitle)
        assertEquals("", ForecastLocation(0.0, 0.0).subtitle)
    }
}
