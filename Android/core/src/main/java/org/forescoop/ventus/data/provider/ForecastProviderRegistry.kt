package org.forescoop.ventus.data.provider

import org.forescoop.ventus.data.model.SpotForecast

object ForecastProviderRegistry {
    private val registered = mutableListOf<ForecastProvider>()

    val providers: List<ForecastProvider>
        get() = synchronized(registered) { registered.toList() }

    fun register(provider: ForecastProvider) {
        synchronized(registered) {
            registered.removeAll { it.id == provider.id }
            registered.add(provider)
        }
    }

    fun removeAll() {
        synchronized(registered) { registered.clear() }
    }

    val current: ForecastProvider
        get() = providers.firstOrNull() ?: UnavailableForecastProvider
}

object UnavailableForecastProvider : ForecastProvider {
    override val id = "unavailable"
    override val name = "No provider"
    override val models = emptyList<ForecastModelInfo>()
    override val defaultModelIds = emptyList<String>()

    override suspend fun forecast(location: ForecastLocation, modelIds: List<String>): SpotForecast =
        throw ForecastUnavailableException("No forecast provider is registered")

    override suspend fun searchPlaces(query: String, languageCode: String): List<ForecastLocation> =
        throw ForecastUnavailableException("No forecast provider is registered")
}
