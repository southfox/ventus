package org.forescoop.ventus.data.remote.openmeteo

data class VentusCity(val spotId: String, val name: String, val region: String, val latitude: Double, val longitude: Double)

object ForecastLocations {
    val cities = listOf(
        VentusCity("64141", "Bariloche", "Argentina", -41.1281, -71.3480),
        VentusCity("261", "Buenos Aires", "Argentina", -34.6132, -58.3772),
        VentusCity("98698", "New York (Gilgo Beach)", "United States", 40.6184, -73.3976),
        VentusCity("75401", "San Francisco", "United States", 37.7749, -122.4194),
        VentusCity("229", "Miami Beach", "United States", 25.7907, -80.1301),
        VentusCity("130534", "Berlin", "Germany", 52.5244, 13.4105),
        VentusCity("171348", "Hamburg", "Germany", 53.5507, 9.9930),
        VentusCity("3619", "Madrid (Valmayor)", "Spain", 40.5450, -4.0350),
        VentusCity("48887", "Barcelona", "Spain", 41.3888, 2.1590),
        VentusCity("43", "Tarifa", "Spain", 36.0139, -5.6070),
        VentusCity("263", "Rio de Janeiro", "Brazil", -22.9064, -43.1822),
        VentusCity("434", "São Paulo (Guarapiranga)", "Brazil", -23.7300, -46.7300),
        VentusCity("519", "Paris (Île-de-France)", "France", 48.8534, 2.3488),
        VentusCity("9355", "Marseille", "France", 43.2970, 5.3811),
        VentusCity("181561", "Lisbon (Belém)", "Portugal", 38.6988, -9.1929),
        VentusCity("4167", "Porto (Matosinhos)", "Portugal", 41.1821, -8.6891),
        VentusCity("298527", "Tokyo", "Asia", 35.6895, 139.6917),
        VentusCity("4900", "Hong Kong", "Asia", 22.2783, 114.1747),
        VentusCity("312", "Singapore", "Asia", 1.2897, 103.8501),
        VentusCity("91", "Cape Town", "Africa", -33.9258, 18.4232),
        VentusCity("13", "Hurghada", "Africa", 27.2574, 33.8129),
        VentusCity("221", "Sydney", "Oceania", -33.8679, 151.2073),
        VentusCity("25747", "Auckland", "Oceania", -36.8485, 174.7635),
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

fun ForecastLocations.coordinateId(latitude: Double, longitude: Double): String =
    String.format(java.util.Locale.US, "%.4f, %.4f", latitude, longitude)
