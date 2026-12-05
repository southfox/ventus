package org.forescoop.ventus.domain.repository

import org.forescoop.ventus.data.remote.RemoteSettings
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.SpotInfo
import org.forescoop.ventus.data.model.SpotResult
import org.forescoop.ventus.data.model.User
import org.forescoop.ventus.data.remote.WindguruService

class WindguruRepository(private val service: WindguruService) {

    suspend fun getForecast(spotId: String, modelId: String? = RemoteSettings.current.defaultModelId): SpotForecast {
        return service.getForecast(spotId = spotId, modelId = modelId)
    }

    suspend fun getForecastAllModels(spotId: String): SpotForecast = coroutineScope {
        val first = getForecast(spotId)
        val loaded = first.forecasts.mapNotNull { it.model }.toSet()
        val missing = first.models.map { it.toString() }.filter { it !in loaded && it !in RemoteSettings.current.skippedModelIds }
        if (missing.isEmpty()) return@coroutineScope first
        val others = missing.map { modelId ->
            async {
                try {
                    getForecast(spotId, modelId).forecasts
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }
        }.awaitAll().flatten().filter { it.model !in loaded }
        SpotForecast(
            idSpot = first.idSpot, spotName = first.spotName, country = first.country, nickname = first.nickname,
            idCountry = first.idCountry, latitude = first.latitude, longitude = first.longitude, altitude = first.altitude,
            gmtHourOffset = first.gmtHourOffset, sunrise = first.sunrise, sunset = first.sunset, models = first.models,
            tides = first.tides, tz = first.tz, currentModel = first.currentModel,
            forecasts = first.forecasts + others.distinctBy { it.model }
        )
    }

    suspend fun getSpotInfo(spotId: String): SpotInfo {
        return service.getSpotInfo(spotId = spotId)
    }

    suspend fun searchSpots(query: String): SpotResult {
        return service.searchSpots(search = query)
    }

    suspend fun login(username: String, password: String): User {
        return service.login(username = username, password = password)
    }

    suspend fun getWForecast(
        spotId: String,
        modelId: String? = RemoteSettings.current.defaultModelId,
        username: String?,
        password: String?
    ): SpotForecast {
        return service.getWForecast(
            spotId = spotId,
            modelId = modelId,
            username = username,
            password = password
        )
    }

    suspend fun getWForecastLatLon(
        latitude: Double,
        longitude: Double,
        modelId: String? = RemoteSettings.current.defaultModelId,
        username: String?,
        password: String?
    ): SpotForecast {
        return service.getWForecastLatLon(
            latitude = latitude,
            longitude = longitude,
            modelId = modelId,
            username = username,
            password = password
        )
    }
}
