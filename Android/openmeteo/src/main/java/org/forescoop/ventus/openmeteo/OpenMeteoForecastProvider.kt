package org.forescoop.ventus.openmeteo

import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelInfo
import org.forescoop.ventus.data.provider.ForecastProvider

class OpenMeteoForecastProvider(private val repository: OpenMeteoRepository = OpenMeteoRepository()) : ForecastProvider {
    override val id = ID
    override val name = "Open-Meteo"
    override val models = OpenMeteoModel.catalog.map { ForecastModelInfo(it.id, it.name, it.provider) }
    override val defaultModelIds = OpenMeteoModel.defaultModels

    override suspend fun forecast(location: ForecastLocation, modelIds: List<String>): SpotForecast =
        repository.forecast(location.latitude, location.longitude, location.name, location.country, location.spotId, modelIds)

    override suspend fun searchPlaces(query: String, languageCode: String): List<ForecastLocation> =
        repository.searchPlaces(query, languageCode)

    companion object {
        const val ID = "open-meteo"
    }
}
