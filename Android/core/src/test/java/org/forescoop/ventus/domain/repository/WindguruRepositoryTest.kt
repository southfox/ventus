package org.forescoop.ventus.domain.repository

import kotlinx.coroutines.runBlocking
import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.SpotInfo
import org.forescoop.ventus.data.model.SpotResult
import org.forescoop.ventus.data.model.TimeWeather
import org.forescoop.ventus.data.model.User
import org.forescoop.ventus.data.remote.WindguruService
import org.junit.Assert.assertEquals
import org.junit.Test

class WindguruRepositoryTest {
    private class FakeService(
        private val proFails: Set<String> = emptySet(),
        private val sparsePro: Set<String> = emptySet(),
        private val publicFails: Set<String> = emptySet()
    ) : WindguruService {
        val calls = mutableListOf<String>()

        override suspend fun getForecast(query: String, spotId: String, modelId: String?): SpotForecast {
            calls += "forecast:$modelId"
            if (modelId in publicFails) throw RuntimeException("offline")
            return spot(listOf(hourlyModel(modelId ?: "3", "public")))
        }

        override suspend fun getWForecast(
            query: String, spotId: String, modelId: String?, username: String?, password: String?, noWave: Int?
        ): SpotForecast {
            calls += "wforecast:$modelId"
            if (modelId in proFails) throw RuntimeException("not PRO")
            if (modelId in sparsePro) return SpotForecast(idSpot = spotId, forecasts = listOf(sparseModel(modelId!!)))
            return SpotForecast(idSpot = spotId, forecasts = listOf(model(modelId ?: "3", "pro")))
        }

        override suspend fun getSpotInfo(query: String, spotId: String): SpotInfo = throw UnsupportedOperationException()
        override suspend fun searchSpots(query: String, search: String): SpotResult = throw UnsupportedOperationException()
        override suspend fun login(query: String, username: String?, password: String?): User = throw UnsupportedOperationException()
        override suspend fun getWForecastLatLon(
            query: String, latitude: Double, longitude: Double, modelId: String?, username: String?, password: String?, noWave: Int?
        ): SpotForecast = throw UnsupportedOperationException()

        private fun spot(forecasts: List<ForecastModel>) = SpotForecast(
            idSpot = "43", spotName = "Tarifa", country = "Spain", models = listOf(100, 3, 45, 117),
            currentModel = "3", forecasts = forecasts
        )

        private fun model(id: String, source: String) = ForecastModel(id, Forecast(modelName = "$source $id"))

        private fun hourlyModel(id: String, source: String) = ForecastModel(
            id,
            Forecast(
                modelName = "$source $id",
                weathers = mapOf("WINDSPD" to TimeWeather((0..12).associate { it.toString() to 5.0 }))
            )
        )

        private fun sparseModel(id: String) = ForecastModel(
            id,
            Forecast(
                modelName = "pro $id",
                weathers = mapOf("WINDSPD" to TimeWeather(mapOf("0" to 5.0, "6" to 6.0, "12" to 7.0)))
            )
        )
    }

    @Test
    fun signedOutLoadsTheMissingPublicModels() = runBlocking {
        val service = FakeService()
        val forecast = WindguruRepository(service).getForecastAllModels("43")
        assertEquals("Tarifa", forecast.spotName)
        assertEquals(listOf("3", "45", "117"), forecast.forecasts.map { it.model })
        assertEquals(listOf("public 3", "public 45", "public 117"), forecast.forecasts.map { it.info?.modelName })
        assertEquals(0, service.calls.count { it.startsWith("wforecast") })
    }

    @Test
    fun signedInKeepsSpotNameAndAllModelsWithProData() = runBlocking {
        val service = FakeService()
        val forecast = WindguruRepository(service).getForecastAllModels("43", "user", "secret")
        assertEquals("Tarifa", forecast.spotName)
        assertEquals("Spain", forecast.country)
        assertEquals(listOf("3", "45", "117"), forecast.forecasts.map { it.model })
        assertEquals(listOf("pro 3", "pro 45", "pro 117"), forecast.forecasts.map { it.info?.modelName })
        assertEquals(false, "wforecast:100" in service.calls)
    }

    @Test
    fun signedInFallsBackToPublicModelsWhenProFails() = runBlocking {
        val service = FakeService(proFails = setOf("3", "45"))
        val forecast = WindguruRepository(service).getForecastAllModels("43", "user", "secret")
        assertEquals(listOf("public 3", "public 45", "pro 117"), forecast.forecasts.map { it.info?.modelName })
    }

    @Test
    fun signedInKeepsHourlyPublicModelsWhenProDataIsSparse() = runBlocking {
        val service = FakeService(sparsePro = setOf("3", "117"))
        val forecast = WindguruRepository(service).getForecastAllModels("43", "user", "secret")
        assertEquals(listOf("public 3", "pro 45", "public 117"), forecast.forecasts.map { it.info?.modelName })
    }

    @Test
    fun signedInKeepsSparseProDataWhenThePublicForecastFails() = runBlocking {
        val service = FakeService(sparsePro = setOf("45"), publicFails = setOf("45"))
        val forecast = WindguruRepository(service).getForecastAllModels("43", "user", "secret")
        assertEquals(listOf("pro 3", "pro 45", "pro 117"), forecast.forecasts.map { it.info?.modelName })
    }
}
