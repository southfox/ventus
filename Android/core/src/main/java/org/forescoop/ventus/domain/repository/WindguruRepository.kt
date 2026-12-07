package org.forescoop.ventus.domain.repository

import org.forescoop.ventus.data.remote.RemoteSettings
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.SpotInfo
import org.forescoop.ventus.data.model.SpotResult
import org.forescoop.ventus.data.model.User
import org.forescoop.ventus.data.remote.WindguruService

class WindguruRepository(private val service: WindguruService) {

    suspend fun getForecast(spotId: String, modelId: String? = RemoteSettings.current.defaultModelId): SpotForecast {
        return service.getForecast(spotId = spotId, modelId = modelId)
    }

    suspend fun getForecastAllModels(
        spotId: String,
        username: String? = null,
        password: String? = null
    ): SpotForecast = coroutineScope {
        val first = getForecast(spotId)
        val signedIn = !username.isNullOrEmpty() && password != null
        val loaded = first.forecasts.mapNotNull { it.model }.toSet()
        val modelIds = (first.forecasts.mapNotNull { it.model } + first.models.map { it.toString() })
            .distinct()
            .filter { it !in RemoteSettings.current.skippedModelIds }
        val toLoad = if (signedIn) modelIds else modelIds.filter { it !in loaded }
        if (toLoad.isEmpty()) return@coroutineScope first
        val others = toLoad.map { modelId ->
            async {
                try {
                    val pro = if (signedIn) {
                        proForecasts(spotId, modelId, username!!, password!!).filter { it.model == modelId }
                    } else {
                        emptyList()
                    }
                    if (pro.isNotEmpty() && pro.all { model -> model.info?.let(::isDetailedEnough) == true }) {
                        return@async pro
                    }
                    val public = if (modelId in loaded) {
                        first.forecasts.filter { it.model == modelId }
                    } else {
                        publicForecasts(spotId, modelId)
                    }
                    val proHours = pro.maxOfOrNull { it.info?.availableHours?.size ?: 0 } ?: 0
                    val publicHours = public.maxOfOrNull { it.info?.availableHours?.size ?: 0 } ?: 0
                    when {
                        pro.isNotEmpty() && proHours >= publicHours -> pro
                        modelId in loaded -> emptyList()
                        else -> public
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            }
        }.awaitAll().flatten()
        val byModel = LinkedHashMap<String?, ForecastModel>()
        first.forecasts.forEach { byModel[it.model] = it }
        others.forEach { byModel[it.model] = it }
        SpotForecast(
            idSpot = first.idSpot, spotName = first.spotName, country = first.country, nickname = first.nickname,
            idCountry = first.idCountry, latitude = first.latitude, longitude = first.longitude, altitude = first.altitude,
            gmtHourOffset = first.gmtHourOffset, sunrise = first.sunrise, sunset = first.sunset, models = first.models,
            tides = first.tides, tz = first.tz, currentModel = first.currentModel,
            forecasts = byModel.values.toList()
        )
    }

    private suspend fun proForecasts(spotId: String, modelId: String, username: String, password: String): List<ForecastModel> =
        try {
            service.getWForecast(spotId = spotId, modelId = modelId, username = username, password = password)
                .forecasts.filter { it.info != null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }

    private suspend fun publicForecasts(spotId: String, modelId: String): List<ForecastModel> =
        try {
            getForecast(spotId, modelId).forecasts.filter { it.model == modelId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }

    private fun isDetailedEnough(forecast: Forecast): Boolean =
        forecast.stepIntervalHours <= 1 || forecast.availableHours.any { forecast.temperatureReal(it) != null }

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
