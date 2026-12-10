package org.forescoop.ventus.data.remote.openmeteo

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.forescoop.ventus.data.model.TypeOfWeather
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

object OpenMeteoTranslator {
    val hourlyVariables = listOf(
        "temperature_2m", "relative_humidity_2m", "precipitation", "weather_code",
        "pressure_msl", "cloud_cover", "cloud_cover_low", "cloud_cover_mid", "cloud_cover_high",
        "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m", "freezing_level_height",
    )

    val marineVariables = listOf("wave_height", "wave_period", "wave_direction", "wind_wave_height", "wind_wave_period", "wind_wave_direction")

    private val doubleFields = listOf(
        "wind_speed_10m" to TypeOfWeather.WINDSPD, "wind_gusts_10m" to TypeOfWeather.GUST,
        "wind_direction_10m" to TypeOfWeather.WINDDIR, "temperature_2m" to TypeOfWeather.TMP,
        "temperature_2m" to TypeOfWeather.TMPE, "precipitation" to TypeOfWeather.APCP1,
        "pressure_msl" to TypeOfWeather.SLP, "freezing_level_height" to TypeOfWeather.FLHGT,
    )

    private val integerFields = listOf(
        "cloud_cover" to TypeOfWeather.TCDC, "cloud_cover_low" to TypeOfWeather.LCDC,
        "cloud_cover_mid" to TypeOfWeather.MCDC, "cloud_cover_high" to TypeOfWeather.HCDC,
        "relative_humidity_2m" to TypeOfWeather.RH,
    )

    private val marineFields = listOf(
        "wave_height" to TypeOfWeather.HTSGW, "wave_period" to TypeOfWeather.PERPW,
        "wave_direction" to TypeOfWeather.DIRPW, "wind_wave_height" to TypeOfWeather.WVHGT,
        "wind_wave_period" to TypeOfWeather.WVPER, "wind_wave_direction" to TypeOfWeather.WVDIR,
    )

    private val compass = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")

    private fun coordinate(value: Double) = String.format(Locale.US, "%.4f", value)

    fun forecastUrl(latitude: Double, longitude: Double, modelIds: List<String>, days: Int = 10): HttpUrl =
        "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", coordinate(latitude))
            .addQueryParameter("longitude", coordinate(longitude))
            .addQueryParameter("hourly", hourlyVariables.joinToString(","))
            .addQueryParameter("daily", "sunrise,sunset")
            .addQueryParameter("models", identifiers(modelIds).joinToString(","))
            .addQueryParameter("wind_speed_unit", "kn")
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("timeformat", "unixtime")
            .addQueryParameter("forecast_days", days.coerceIn(1, 16).toString())
            .build()

    fun marineUrl(latitude: Double, longitude: Double, days: Int = 8): HttpUrl =
        "https://marine-api.open-meteo.com/v1/marine".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", coordinate(latitude))
            .addQueryParameter("longitude", coordinate(longitude))
            .addQueryParameter("hourly", marineVariables.joinToString(","))
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("timeformat", "unixtime")
            .addQueryParameter("forecast_days", days.coerceIn(1, 8).toString())
            .build()

    fun searchUrl(query: String, languageCode: String): HttpUrl =
        "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", query)
            .addQueryParameter("count", "10")
            .addQueryParameter("language", languageCode)
            .addQueryParameter("format", "json")
            .build()

    fun identifiers(modelIds: List<String>): List<String> {
        val known = modelIds.mapNotNull { OpenMeteoModel.model(it)?.identifier }
        return known.ifEmpty { OpenMeteoModel.defaultModels.mapNotNull { OpenMeteoModel.model(it)?.identifier } }
    }

    fun spotForecastJson(
        forecast: JsonObject,
        marine: JsonObject? = null,
        modelIds: List<String>,
        spotId: String = "0",
        name: String? = null,
        country: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
    ): JsonObject? {
        val hourly = forecast.obj("hourly") ?: return null
        val times = hourly.arr("time")?.mapNotNull { number(it) } ?: return null
        val start = times.firstOrNull()?.toLong() ?: return null
        val offsetSeconds = number(forecast.get("utc_offset_seconds"))?.toInt() ?: 0
        val marineHourly = marine?.obj("hourly")
        val marineTimes = marineHourly?.arr("time")?.mapNotNull { number(it) }
        val requested = identifiers(modelIds)
        val single = requested.size == 1
        val models = JsonObject()
        for (identifier in requested) {
            val model = OpenMeteoModel.byIdentifier(identifier) ?: continue
            fun series(variable: String): JsonArray? = hourly.arr("${variable}_$identifier") ?: if (single) hourly.arr(variable) else null
            val info = JsonObject().apply {
                addProperty("initstamp", start)
                addProperty("model_name", model.name)
            }
            doubleFields.forEach { (variable, type) -> series(variable)?.let { info.add(type.name, hourValues(it, times, start)) } }
            series("wind_direction_10m")?.let { info.add(TypeOfWeather.WINDIRNAME.name, directionNames(it, times, start)) }
            integerFields.forEach { (variable, type) -> series(variable)?.let { info.add(type.name, hourValues(it, times, start, rounded = true)) } }
            if (marineHourly != null && marineTimes != null) {
                marineFields.forEach { (variable, type) -> marineHourly.arr(variable)?.let { info.add(type.name, hourValues(it, marineTimes, start)) } }
            }
            val wind = info.obj(TypeOfWeather.WINDSPD.name)
            if (wind == null || wind.size() == 0) continue
            models.add(model.id, info)
        }
        if (models.size() == 0) return null
        val zone = forecast.get("timezone")?.takeIf { it.isJsonPrimitive }?.asString
        val timeZone = zone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneOffset.ofTotalSeconds(offsetSeconds)
        return JsonObject().apply {
            addProperty("id_spot", spotId)
            addProperty("spotname", name.orEmpty())
            addProperty("country", country.orEmpty())
            addProperty("lat", latitude ?: number(forecast.get("latitude")) ?: 0.0)
            addProperty("lon", longitude ?: number(forecast.get("longitude")) ?: 0.0)
            addProperty("alt", (number(forecast.get("elevation")) ?: 0.0).toInt())
            addProperty("gmt_hour_offset", offsetSeconds / 3600)
            add("models", JsonArray().apply { models.keySet().mapNotNull { it.toIntOrNull() }.sorted().forEach { add(it) } })
            add("forecast", models)
            zone?.let { addProperty("tz", it) }
            firstDaily("sunrise", forecast, timeZone)?.let { addProperty("sunrise", it) }
            firstDaily("sunset", forecast, timeZone)?.let { addProperty("sunset", it) }
        }
    }

    internal fun hourValues(values: JsonArray, times: List<Double>, start: Long, rounded: Boolean = false): JsonObject {
        val result = JsonObject()
        times.zip(values).forEach { (time, value) ->
            val number = number(value) ?: return@forEach
            val hour = (time.toLong() - start) / 3600
            if (time.toLong() < start) return@forEach
            result.add(hour.toString(), if (rounded) JsonPrimitive(number.roundToInt()) else JsonPrimitive(number))
        }
        return result
    }

    internal fun directionNames(values: JsonArray, times: List<Double>, start: Long): JsonObject {
        val result = JsonObject()
        times.zip(values).forEach { (time, value) ->
            val degrees = number(value) ?: return@forEach
            if (time.toLong() < start) return@forEach
            result.addProperty(((time.toLong() - start) / 3600).toString(), directionName(degrees))
        }
        return result
    }

    fun directionName(degrees: Double): String {
        val normalized = ((degrees % 360) + 360) % 360
        return compass[(normalized / 22.5).roundToInt() % compass.size]
    }

    internal fun firstDaily(variable: String, forecast: JsonObject, zone: ZoneId): String? {
        val daily = forecast.obj("daily") ?: return null
        val stamp = daily.keySet().filter { it == variable || it.startsWith("${variable}_") }.sorted()
            .firstNotNullOfOrNull { key -> daily.arr(key)?.firstOrNull()?.let(::number) } ?: return null
        val time = Instant.ofEpochSecond(stamp.toLong()).atZone(zone)
        return String.format(Locale.US, "%02d:%02d", time.hour, time.minute)
    }

    fun number(value: JsonElement?): Double? {
        if (value == null || !value.isJsonPrimitive || !value.asJsonPrimitive.isNumber) return null
        return value.asDouble.takeIf { it.isFinite() }
    }

    private fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject
    private fun JsonObject.arr(key: String): JsonArray? = get(key)?.takeIf { it.isJsonArray }?.asJsonArray
}
