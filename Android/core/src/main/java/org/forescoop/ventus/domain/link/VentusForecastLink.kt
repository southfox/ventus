package org.forescoop.ventus.domain.link

import java.net.URI
import java.net.URLDecoder
import org.forescoop.ventus.data.remote.openmeteo.ForecastLocations

data class VentusForecastLink(val spotId: String) {
    fun url(host: String = "ventus.ar"): String {
        val point = ForecastLocations.coordinate(spotId)
        return if (point != null) {
            "https://$host/forecast/?lat=${"%.4f".format(java.util.Locale.US, point.first)}&lon=${"%.4f".format(java.util.Locale.US, point.second)}"
        } else {
            "https://$host/forecast/$spotId/"
        }
    }

    companion object {
        val HOSTS = setOf("ventus.ar", "www.ventus.ar", "ventus-52c5b.web.app", "ventus-52c5b.firebaseapp.com")
        const val DEFAULT_SPOT_ID = "bariloche"

        fun parse(url: String?): VentusForecastLink? {
            val uri = runCatching { URI(url ?: return null) }.getOrNull() ?: return null
            if (uri.scheme?.lowercase() != "https") return null
            if (uri.host?.lowercase() !in HOSTS) return null
            val parts = uri.path.orEmpty().split("/").filter { it.isNotEmpty() }
            if (parts.firstOrNull() != "forecast") return null
            val query = uri.rawQuery.orEmpty().split("&").mapNotNull { pair ->
                val index = pair.indexOf('=')
                if (index <= 0) null else pair.substring(0, index) to URLDecoder.decode(pair.substring(index + 1), "UTF-8")
            }.toMap()
            if (parts.size == 1) {
                val latitude = query["lat"]?.toDoubleOrNull()
                val longitude = query["lon"]?.toDoubleOrNull()
                if (latitude != null && longitude != null) {
                    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
                    return VentusForecastLink(ForecastLocations.coordinateId(latitude, longitude))
                }
            }
            val city = (parts.getOrNull(1) ?: query["city"] ?: DEFAULT_SPOT_ID).lowercase()
            return ForecastLocations.city(city)?.let { VentusForecastLink(it.spotId) }
        }
    }
}
