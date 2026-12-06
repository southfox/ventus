package org.forescoop.ventus.domain.link

import java.net.URI

data class VentusForecastLink(val spotId: String) {
    fun url(host: String = "ventus.ar"): String = "https://$host/forecast/$spotId"

    companion object {
        val HOSTS = setOf("ventus.ar", "www.ventus.ar", "ventus-52c5b.web.app", "ventus-52c5b.firebaseapp.com")
        const val DEFAULT_SPOT_ID = "64141"
        private val LEGACY_SLUGS = mapOf("bariloche-dina-huapi" to "64141")
        private val SPOT = Regex("^(\\d{1,9})(?:-.*)?$")

        fun parse(url: String?): VentusForecastLink? {
            val uri = runCatching { URI(url ?: return null) }.getOrNull() ?: return null
            if (uri.scheme?.lowercase() != "https") return null
            if (uri.host?.lowercase() !in HOSTS) return null
            val parts = uri.path.orEmpty().split("/").filter { it.isNotEmpty() }
            if (parts.firstOrNull() != "forecast") return null
            val segment = parts.getOrNull(1)?.lowercase() ?: return VentusForecastLink(DEFAULT_SPOT_ID)
            LEGACY_SLUGS[segment]?.let { return VentusForecastLink(it) }
            val match = SPOT.matchEntire(segment) ?: return null
            return VentusForecastLink(match.groupValues[1])
        }
    }
}
