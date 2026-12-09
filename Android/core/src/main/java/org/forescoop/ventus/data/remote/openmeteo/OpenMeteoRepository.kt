package org.forescoop.ventus.data.remote.openmeteo

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastDeserializer
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.SpotForecastDeserializer
import org.forescoop.ventus.data.model.TimeWeather
import org.forescoop.ventus.data.model.TimeWeatherDeserializer

data class ForecastPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val region: String? = null,
    val country: String? = null,
    val timeZone: String? = null
)

class OpenMeteoRepository(private val client: OpenMeteoClient = OpenMeteoClient()) {

    suspend fun forecast(
        latitude: Double,
        longitude: Double,
        name: String? = null,
        country: String? = null,
        spotId: String? = null,
        modelIds: List<String> = OpenMeteoModel.catalog.map { it.id }
    ): SpotForecast = coroutineScope {
        val marine = async {
            try {
                client.get(OpenMeteoTranslator.marineUrl(latitude, longitude))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        val forecast = client.get(OpenMeteoTranslator.forecastUrl(latitude, longitude, modelIds))
        val json = OpenMeteoTranslator.spotForecastJson(
            forecast, marine.await(), modelIds, spotId ?: ForecastLocations.coordinateId(latitude, longitude), name, country, latitude, longitude
        ) ?: throw OpenMeteoException(null, "No forecast data for this location")
        spotForecast(json)
    }

    suspend fun searchPlaces(query: String, languageCode: String): List<ForecastPlace> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        val json = client.get(OpenMeteoTranslator.searchUrl(trimmed, languageCode))
        return places(json)
    }

    companion object {
        val gson: Gson = GsonBuilder()
            .registerTypeAdapter(TimeWeather::class.java, TimeWeatherDeserializer())
            .registerTypeAdapter(Forecast::class.java, ForecastDeserializer())
            .registerTypeAdapter(SpotForecast::class.java, SpotForecastDeserializer())
            .create()

        fun spotForecast(json: JsonObject): SpotForecast = gson.fromJson(json, SpotForecast::class.java)

        fun places(json: JsonObject): List<ForecastPlace> {
            val results = json.get("results")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
            return results.mapNotNull { element ->
                val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                fun text(key: String) = item.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
                val name = text("name") ?: return@mapNotNull null
                val latitude = OpenMeteoTranslator.number(item.get("latitude")) ?: return@mapNotNull null
                val longitude = OpenMeteoTranslator.number(item.get("longitude")) ?: return@mapNotNull null
                ForecastPlace(name, latitude, longitude, text("admin1"), text("country"), text("timezone"))
            }
        }
    }
}
