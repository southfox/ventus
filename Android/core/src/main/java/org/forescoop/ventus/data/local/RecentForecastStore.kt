package org.forescoop.ventus.data.local

import com.google.gson.Gson
import org.forescoop.ventus.data.model.MIX_MODEL_ID
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.io.File
import org.forescoop.ventus.data.model.RecentForecastCache
import org.forescoop.ventus.data.model.SpotForecast

class RecentForecastStore(private val directory: File) {
    private val gson = Gson()

    companion object {
        const val SOURCE = "open-meteo"
    }

    fun save(key: String, forecast: SpotForecast, fetchedAtMillis: Long = System.currentTimeMillis()) {
        val root = JsonObject().apply {
            addProperty("key", key)
            addProperty("source", SOURCE)
            addProperty("fetchedAt", fetchedAtMillis)
            forecast.currentModel?.let { addProperty("currentModel", it) }
            add("forecast", encode(forecast))
        }
        directory.mkdirs()
        runCatching { fileFor(key).writeText(root.toString()) }
    }

    fun load(key: String): RecentForecastCache.Entry<SpotForecast>? = runCatching {
        val file = fileFor(key)
        if (!file.exists()) return null
        val root = JsonParser.parseString(file.readText()).asJsonObject
        if (root.get("key")?.asString != key) return null
        if (root.get("source")?.asString != SOURCE) return null
        val forecast = gson.fromJson(root.get("forecast"), SpotForecast::class.java)
        root.get("currentModel")?.asString?.let { model ->
            if (forecast.forecasts.any { it.model == model }) forecast.currentModel = model
        }
        RecentForecastCache.Entry(forecast, root.get("fetchedAt").asLong)
    }.getOrNull()

    fun prune(limit: Int, maxAgeMillis: Long, nowMillis: Long = System.currentTimeMillis()) {
        val entries = storedFiles().mapNotNull { file ->
            val fetchedAt = runCatching { JsonParser.parseString(file.readText()).asJsonObject.get("fetchedAt").asLong }.getOrNull()
            if (fetchedAt == null) {
                file.delete()
                null
            } else {
                file to fetchedAt
            }
        }.sortedByDescending { it.second }
        entries.forEachIndexed { index, (file, fetchedAt) ->
            if (index >= limit || nowMillis - fetchedAt >= maxAgeMillis) file.delete()
        }
    }

    fun clear() {
        storedFiles().forEach { it.delete() }
    }

    private fun storedFiles(): List<File> =
        directory.listFiles { file -> file.isFile && file.name.endsWith(".json") }?.toList() ?: emptyList()

    private fun fileFor(key: String) = File(directory, key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")

    private fun encode(forecast: SpotForecast): JsonObject = JsonObject().apply {
        forecast.idSpot?.let { addProperty("id_spot", it) }
        forecast.spotName?.let { addProperty("spotname", it) }
        forecast.country?.let { addProperty("country", it) }
        forecast.nickname?.let { addProperty("nickname", it) }
        addProperty("id_country", forecast.idCountry)
        addProperty("lat", forecast.latitude)
        addProperty("lon", forecast.longitude)
        addProperty("alt", forecast.altitude)
        addProperty("gmt_hour_offset", forecast.gmtHourOffset)
        forecast.sunrise?.let { addProperty("sunrise", it) }
        forecast.sunset?.let { addProperty("sunset", it) }
        add("models", JsonArray().apply { forecast.models.forEach { add(it) } })
        forecast.tides?.let { addProperty("tides", it) }
        forecast.tz?.let { addProperty("tz", it) }
        add("forecast", JsonObject().apply {
            forecast.forecasts.forEach { model ->
                val id = model.model ?: return@forEach
                if (id == MIX_MODEL_ID) return@forEach
                val info = model.info ?: return@forEach
                add(id, JsonObject().apply {
                    addProperty("initstamp", info.initStamp)
                    info.initDate?.let { addProperty("initdate", it) }
                    info.modelName?.let { addProperty("model_name", it) }
                    info.weathers.forEach { (name, weather) ->
                        add(name, JsonObject().apply {
                            weather.info.forEach { (hour, value) ->
                                when (value) {
                                    is Number -> add(hour, JsonPrimitive(value))
                                    is Boolean -> add(hour, JsonPrimitive(value))
                                    else -> add(hour, JsonPrimitive(value.toString()))
                                }
                            }
                        })
                    }
                })
            }
        })
    }
}
