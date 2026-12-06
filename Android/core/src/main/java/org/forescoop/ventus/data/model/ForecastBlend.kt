package org.forescoop.ventus.data.model

import org.forescoop.ventus.data.remote.RemoteSettings
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

const val MIX_MODEL_ID = "mix"

private val directionKeys = setOf(TypeOfWeather.WINDDIR.name, TypeOfWeather.WVDIR.name, TypeOfWeather.DIRPW.name)
private val precipitationKeys = setOf(TypeOfWeather.APCP.name, TypeOfWeather.APCP1.name)
private val integerKeys = setOf(
    TypeOfWeather.TCDC.name, TypeOfWeather.HCDC.name, TypeOfWeather.MCDC.name,
    TypeOfWeather.LCDC.name, TypeOfWeather.RH.name
)
private val compassNames = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")

fun fineTuneWeights(sources: List<ForecastModel>, fineTune: WindguruFineTune): List<Double> {
    val stamps = sources.map { it.info?.initStamp ?: 0L }
    val newest = stamps.maxOrNull() ?: 0L
    val weights = sources.zip(stamps).map { (source, stamp) ->
        val age = if (stamp > 0 && newest > 0) (newest - stamp) / 3_600.0 else 0.0
        fineTune.weight(source.model, source.info?.modelName, age)
    }
    return if (weights.any { it > 0 }) weights else List(sources.size) { 1.0 }
}

fun blendForecasts(
    sources: List<ForecastModel>,
    fineTune: WindguruFineTune,
    precipitationMode: PrecipitationMixMode = ForecastPrecipitationSettings.mixMode.value
): Forecast? {
    val usable = sources.filter { it.model != MIX_MODEL_ID && it.info != null && it.info.initStamp > 0 }
    if (usable.size < 2) return null
    val base = usable.first().info ?: return null
    val weights = fineTuneWeights(usable, fineTune)
    val hourMaps = usable.map { source ->
        val info = source.info ?: return@map emptyMap<String, String>()
        val delta = info.initStamp - base.initStamp
        info.availableHours.mapNotNull { native ->
            val offset = native.toIntOrNull() ?: return@mapNotNull null
            val canonical = ((delta + offset * 3_600L) / 3_600.0).roundToInt()
            canonical.toString() to native
        }.toMap()
    }
    val hours = hourMaps.flatMap { it.keys }.toSet()
    if (hours.isEmpty()) return null
    val keys = usable.flatMap { it.info?.weathers?.keys.orEmpty() }.toSet() - TypeOfWeather.WINDIRNAME.name
    val weathers = mutableMapOf<String, TimeWeather>()
    for (key in keys) {
        val values = mutableMapOf<String, Any>()
        val ceilings = mutableMapOf<String, Any>()
        for (hour in hours) {
            val samples = usable.indices.mapNotNull { index ->
                val native = hourMaps[index][hour] ?: return@mapNotNull null
                val value = usable[index].info?.weathers?.get(key)?.value<Any>(native)?.let(::numeric) ?: return@mapNotNull null
                value to weights[index]
            }
            if (samples.isEmpty()) continue
            val total = samples.sumOf { it.second }
            val average = when (key) {
                in directionKeys -> circularMean(samples)
                in precipitationKeys -> (
                    if (precipitationMode == PrecipitationMixMode.FINE_TUNE && total > 0) samples.sumOf { it.first * it.second } / total
                    else median(samples.map { it.first })
                ).also { ceilings[hour] = samples.maxOf { it.first } }
                else -> if (total > 0) samples.sumOf { it.first * it.second } / total else samples.map { it.first }.average()
            }
            values[hour] = if (key in integerKeys) average.roundToInt().toDouble() else average
        }
        if (values.isNotEmpty()) weathers[key] = TimeWeather(values)
        if (ceilings.isNotEmpty()) weathers["${key}_MAX"] = TimeWeather(ceilings)
    }
    weathers[TypeOfWeather.WINDDIR.name]?.let { directions ->
        weathers[TypeOfWeather.WINDIRNAME.name] = TimeWeather(directions.info.mapValues { (_, value) -> compassName(value as Double) })
    }
    return Forecast(
        initStamp = base.initStamp,
        initDate = base.initDate,
        modelName = "Forecast models (${usable.size})",
        weathers = weathers
    ).also { it.gmtHourOffset = base.gmtHourOffset }
}

fun SpotForecast.withMix(
    fineTune: WindguruFineTune,
    precipitationMode: PrecipitationMixMode = ForecastPrecipitationSettings.mixMode.value
): SpotForecast {
    if (!RemoteSettings.current.ventusMixEnabled) return this
    val sources = forecasts.filter { it.model != MIX_MODEL_ID }
    val mix = blendForecasts(sources, fineTune, precipitationMode) ?: return this
    val selected = if (currentModel == null || currentModel == MIX_MODEL_ID || forecasts.none { it.model == MIX_MODEL_ID }) MIX_MODEL_ID else currentModel
    return SpotForecast(
        idSpot = idSpot, spotName = spotName, country = country, nickname = nickname,
        idCountry = idCountry, latitude = latitude, longitude = longitude, altitude = altitude,
        gmtHourOffset = gmtHourOffset, sunrise = sunrise, sunset = sunset, models = models,
        tides = tides, tz = tz, currentModel = selected,
        forecasts = listOf(ForecastModel(MIX_MODEL_ID, mix)) + sources
    )
}

private fun numeric(value: Any): Double? = when (value) {
    is Number -> value.toDouble()
    is String -> value.toDoubleOrNull()
    else -> null
}?.takeIf { it.isFinite() }

private fun median(values: List<Double>): Double {
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2 else sorted[mid]
}

private fun circularMean(samples: List<Pair<Double, Double>>): Double {
    val weighted = samples.any { it.second > 0 }
    val sinSum = samples.sumOf { sin(Math.toRadians(it.first)) * if (weighted) it.second else 1.0 }
    val cosSum = samples.sumOf { cos(Math.toRadians(it.first)) * if (weighted) it.second else 1.0 }
    val angle = Math.toDegrees(atan2(sinSum, cosSum))
    return if (angle >= 0) angle else angle + 360
}

private fun compassName(degrees: Double): String =
    compassNames[(((degrees % 360) + 360) % 360 / 22.5).roundToInt() % 16]

fun SpotForecast.restrictedTo(modelIds: Set<String>, fineTune: WindguruFineTune): SpotForecast {
    val sources = forecasts.filter { it.model != MIX_MODEL_ID }
    val chosen = sources.filter { it.model in modelIds }
    if (chosen.isEmpty() || chosen.size == sources.size) return this
    val current = when {
        chosen.size == 1 -> chosen.first().model
        chosen.any { it.model == currentModel } -> currentModel
        else -> MIX_MODEL_ID
    }
    val restricted = SpotForecast(
        idSpot = idSpot, spotName = spotName, country = country, nickname = nickname,
        idCountry = idCountry, latitude = latitude, longitude = longitude, altitude = altitude,
        gmtHourOffset = gmtHourOffset, sunrise = sunrise, sunset = sunset, models = models,
        tides = tides, tz = tz, currentModel = current, forecasts = chosen
    )
    if (chosen.size == 1) return restricted
    val mixed = restricted.withMix(fineTune)
    return if (current != null && current != MIX_MODEL_ID) mixed.selectingModel(current) ?: mixed else mixed
}

fun SpotForecast.modelShares(fineTune: WindguruFineTune): Map<String, Double> {
    val sources = forecasts.filter { it.model != MIX_MODEL_ID && it.info != null }
    if (sources.size < 2) return emptyMap()
    val weights = fineTuneWeights(sources, fineTune)
    val total = weights.sum()
    if (total <= 0) return emptyMap()
    return sources.zip(weights).mapNotNull { (source, weight) -> source.model?.let { it to weight / total } }.toMap()
}

fun ForecastModel.alignedHour(hour: String?, baseInitStamp: Long): String? {
    val canonical = hour?.toIntOrNull() ?: return hour
    val stamp = info?.initStamp ?: return hour
    if (stamp <= 0 || baseInitStamp <= 0) return hour
    return ((canonical * 3_600L - (stamp - baseInitStamp)) / 3_600.0).roundToInt().toString()
}
