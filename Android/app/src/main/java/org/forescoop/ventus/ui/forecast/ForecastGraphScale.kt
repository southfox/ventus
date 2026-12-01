
package org.forescoop.ventus.ui.forecast

import androidx.compose.ui.graphics.Color
import org.forescoop.ventus.data.model.CustomColor

data class ForecastGraphColorStop(val value: Double, val red: Float, val green: Float, val blue: Float) {
    val color: Color get() = Color(red, green, blue)
}

object ForecastGraphScale {
    val windKnots = listOf(
        ForecastGraphColorStop(0.0, 0.86f, 0.97f, 1.00f),
        ForecastGraphColorStop(5.0, 0.55f, 0.92f, 1.00f),
        ForecastGraphColorStop(9.0, 0.42f, 0.93f, 0.78f),
        ForecastGraphColorStop(13.0, 0.55f, 0.90f, 0.35f),
        ForecastGraphColorStop(17.0, 1.00f, 0.91f, 0.35f),
        ForecastGraphColorStop(21.0, 1.00f, 0.66f, 0.26f),
        ForecastGraphColorStop(25.0, 0.95f, 0.38f, 0.36f),
        ForecastGraphColorStop(30.0, 0.86f, 0.30f, 0.74f),
        ForecastGraphColorStop(40.0, 0.56f, 0.30f, 0.86f)
    )

    val temperatureCelsius = listOf(
        ForecastGraphColorStop(-10.0, 0.62f, 0.55f, 0.95f),
        ForecastGraphColorStop(0.0, 0.62f, 0.82f, 1.00f),
        ForecastGraphColorStop(5.0, 0.55f, 0.92f, 0.95f),
        ForecastGraphColorStop(10.0, 0.70f, 0.93f, 0.55f),
        ForecastGraphColorStop(15.0, 1.00f, 0.93f, 0.40f),
        ForecastGraphColorStop(20.0, 1.00f, 0.80f, 0.30f),
        ForecastGraphColorStop(25.0, 1.00f, 0.60f, 0.25f),
        ForecastGraphColorStop(30.0, 0.93f, 0.33f, 0.25f),
        ForecastGraphColorStop(35.0, 0.75f, 0.15f, 0.20f)
    )

    fun stopsFrom(colors: List<CustomColor>, thresholdScale: Double): List<ForecastGraphColorStop> =
        colors.mapNotNull { color ->
            val threshold = color.info?.toDoubleOrNull() ?: return@mapNotNull null
            ForecastGraphColorStop(threshold * thresholdScale, color.red / 255f, color.green / 255f, color.blue / 255f)
        }.sortedBy { it.value }

    fun color(value: Double, stops: List<ForecastGraphColorStop>): Color {
        val first = stops.firstOrNull() ?: return Color.Transparent
        val last = stops.last()
        if (value <= first.value) return first.color
        if (value >= last.value) return last.color
        val upperIndex = stops.indexOfFirst { it.value >= value }
        if (upperIndex <= 0) return last.color
        val lower = stops[upperIndex - 1]
        val upper = stops[upperIndex]
        val fraction = ((value - lower.value) / (upper.value - lower.value)).toFloat()
        return Color(
            lower.red + (upper.red - lower.red) * fraction,
            lower.green + (upper.green - lower.green) * fraction,
            lower.blue + (upper.blue - lower.blue) * fraction
        )
    }

    fun gradientStops(
        stops: List<ForecastGraphColorStop>,
        from: Double,
        to: Double,
        alpha: Float = 1f,
        dimsBrightColors: Boolean = false
    ): Array<Pair<Float, Color>> {
        val span = (to - from).coerceAtLeast(1e-6)
        fun adjusted(color: Color): Color {
            val luminance = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
            return color.copy(alpha = if (dimsBrightColors && luminance > 0.8f) minOf(alpha, 0.3f) else alpha)
        }
        val result = mutableListOf(0f to adjusted(color(from, stops)))
        stops.filter { it.value > from && it.value < to }.forEach {
            result.add(((it.value - from) / span).toFloat() to adjusted(it.color))
        }
        result.add(1f to adjusted(color(to, stops)))
        return result.toTypedArray()
    }
}
