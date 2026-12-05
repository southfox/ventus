package org.forescoop.ventus.ui.forecast

import java.util.Date
import org.forescoop.ventus.ui.R
import org.forescoop.ventus.data.model.ForecastGraphPoint

enum class GraphLayer(val labelRes: Int) {
    WIND(R.string.graph_layer_wind),
    GUSTS(R.string.graph_layer_gusts),
    CLOUDS(R.string.graph_layer_clouds),
    HUMIDITY(R.string.humidity),
    PRESSURE(R.string.pressure),
    TEMPERATURE(R.string.temperature),
    RAIN(R.string.graph_layer_rain),
    WAVE(R.string.graph_layer_wave)
}

object GraphLayerSelection {
    fun toggle(visible: Set<GraphLayer>, layer: GraphLayer): Set<GraphLayer> =
        if (layer in visible) visible - layer else visible + layer

    fun showOnly(visible: Set<GraphLayer>, layer: GraphLayer, all: Set<GraphLayer>): Set<GraphLayer> =
        if (visible == setOf(layer)) all else setOf(layer)

    fun available(points: List<ForecastGraphPoint>): Set<GraphLayer> =
        if (points.any { it.wave != null }) GraphLayer.entries.toSet() else GraphLayer.entries.toSet() - GraphLayer.WAVE

    fun nearestIndex(samples: List<ForecastGraphPoint>, date: Date): Int? =
        samples.indices.minByOrNull { kotlin.math.abs(samples[it].date.time - date.time) }
}
