package org.forescoop.ventus.data.provider

import org.forescoop.ventus.data.location.ForecastLocations
import org.forescoop.ventus.data.model.SpotForecast
import java.io.IOException

data class ForecastLocation(
    val latitude: Double,
    val longitude: Double,
    val name: String? = null,
    val region: String? = null,
    val country: String? = null,
    val timeZone: String? = null,
    val spotId: String? = null
) {
    val id: String get() = ForecastLocations.coordinateId(latitude, longitude)

    val subtitle: String get() = listOfNotNull(region, country).filter { it.isNotBlank() }.joinToString(", ")
}

data class ForecastModelInfo(val id: String, val name: String, val provider: String)

class ForecastUnavailableException(message: String) : IOException(message)

interface ForecastProvider {
    val id: String
    val name: String
    val models: List<ForecastModelInfo>
    val defaultModelIds: List<String>

    suspend fun forecast(location: ForecastLocation, modelIds: List<String> = models.map { it.id }): SpotForecast

    suspend fun searchPlaces(query: String, languageCode: String): List<ForecastLocation>

    fun model(id: String): ForecastModelInfo? = models.firstOrNull { it.id == id }
}
