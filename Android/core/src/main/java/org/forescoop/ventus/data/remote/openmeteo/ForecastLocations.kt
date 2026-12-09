package org.forescoop.ventus.data.remote.openmeteo

data class VentusCity(val spotId: String, val name: String, val region: String, val latitude: Double, val longitude: Double)

object ForecastLocations {
    val cities = listOf(
        VentusCity("bariloche", "Bariloche", "Argentina", -41.1281, -71.3480),
        VentusCity("buenos-aires", "Buenos Aires", "Argentina", -34.6132, -58.3772),
        VentusCity("new-york", "New York", "United States", 40.7128, -74.0060),
        VentusCity("san-francisco", "San Francisco", "United States", 37.7749, -122.4194),
        VentusCity("miami-beach", "Miami Beach", "United States", 25.7907, -80.1301),
        VentusCity("berlin", "Berlin", "Germany", 52.5244, 13.4105),
        VentusCity("hamburg", "Hamburg", "Germany", 53.5507, 9.9930),
        VentusCity("madrid", "Madrid", "Spain", 40.4168, -3.7038),
        VentusCity("barcelona", "Barcelona", "Spain", 41.3888, 2.1590),
        VentusCity("tarifa", "Tarifa", "Spain", 36.0139, -5.6070),
        VentusCity("rio-de-janeiro", "Rio de Janeiro", "Brazil", -22.9064, -43.1822),
        VentusCity("sao-paulo", "São Paulo", "Brazil", -23.5505, -46.6333),
        VentusCity("paris", "Paris", "France", 48.8566, 2.3522),
        VentusCity("marseille", "Marseille", "France", 43.2970, 5.3811),
        VentusCity("lisbon", "Lisbon", "Portugal", 38.7223, -9.1393),
        VentusCity("porto", "Porto", "Portugal", 41.1579, -8.6291),
        VentusCity("tokyo", "Tokyo", "Asia", 35.6895, 139.6917),
        VentusCity("hong-kong", "Hong Kong", "Asia", 22.2783, 114.1747),
        VentusCity("singapore", "Singapore", "Asia", 1.2897, 103.8501),
        VentusCity("cape-town", "Cape Town", "Africa", -33.9258, 18.4232),
        VentusCity("hurghada", "Hurghada", "Africa", 27.2574, 33.8129),
        VentusCity("sydney", "Sydney", "Oceania", -33.8679, 151.2073),
        VentusCity("auckland", "Auckland", "Oceania", -36.8485, 174.7635),
    )

    fun city(spotId: String): VentusCity? = cities.firstOrNull { it.spotId == spotId }

    fun coordinateId(latitude: Double, longitude: Double): String =
        String.format(java.util.Locale.US, "%.4f, %.4f", latitude, longitude)

    fun isMapPoint(identifier: String?): Boolean =
        identifier.isNullOrBlank() || identifier == "0" || coordinate(identifier) != null

    fun coordinate(identifier: String): Pair<Double, Double>? {
        val parts = identifier.split(",").map { it.trim().toDoubleOrNull() }
        if (parts.size != 2) return null
        val latitude = parts[0] ?: return null
        val longitude = parts[1] ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return latitude to longitude
    }
}
