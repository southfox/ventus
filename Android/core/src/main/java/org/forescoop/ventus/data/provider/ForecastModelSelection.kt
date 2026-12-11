package org.forescoop.ventus.data.provider

object ForecastModelSelection {
    fun selection(raw: String?, provider: ForecastProvider = ForecastProviderRegistry.current): Set<String> =
        raw.orEmpty().split(",").map { it.trim() }.filter { provider.model(it) != null }.toSet()
            .ifEmpty { provider.defaultModelIds.toSet() }

    fun defaults(available: Collection<String>, provider: ForecastProvider = ForecastProviderRegistry.current): Set<String> =
        provider.defaultModelIds.toSet().intersect(available.toSet()).ifEmpty { available.toSet() }

    fun stored(ids: Set<String>, provider: ForecastProvider = ForecastProviderRegistry.current): String {
        val known = ids.filter { provider.model(it) != null }.toSet()
        return if (known.isEmpty() || known == provider.defaultModelIds.toSet()) "" else known.sorted().joinToString(",")
    }
}
