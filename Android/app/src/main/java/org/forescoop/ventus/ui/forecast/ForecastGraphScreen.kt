//
//  ForecastGraphScreen.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.forecast

import androidx.compose.foundation.layout.fillMaxWidth
import org.forescoop.ventus.ui.common.ForecastDateFormatter
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.CustomColor
import org.forescoop.ventus.data.model.ForecastGraphPoint
import org.forescoop.ventus.data.model.ForecastMoonCalendar
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.Knots
import org.forescoop.ventus.ui.common.Temperature
import org.forescoop.ventus.ui.common.WindSpeedUnit
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

import org.forescoop.ventus.ui.common.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalPermissionsApi::class)
@Composable
fun ForecastGraphScreen(
    spotForecast: SpotForecast,
    tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    windColors: List<CustomColor> = emptyList(),
    temperatureColors: List<CustomColor> = emptyList(),
    hourStep: Int = 1,
    onNavigateToDashboard: () -> Unit,
    onNavigateToGrid: () -> Unit,
    onNavigateToGraph: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCurrentLocationClick: () -> Unit,
    isFavorite: Boolean,
    isAuthenticated: Boolean,
    onNavigateBack: () -> Unit,
    lastUpdatedAt: Long? = null,
    onRefresh: () -> Unit = {}
) {
    val points = remember(spotForecast, tempUnit, hourStep) { createPoints(spotForecast, tempUnit, hourStep) }
    val windStops = remember(windColors) { ForecastGraphScale.stopsFrom(windColors, thresholdScale = 1 / 1.852) }
    val temperatureStops = remember(temperatureColors) { ForecastGraphScale.stopsFrom(temperatureColors, thresholdScale = 1.0) }
    val locationPermissionState = rememberPermissionState(
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    )
    
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .forecastAccessibilityContainer(
                label = ForecastAccessibility.summary(LocalContext.current, spotForecast, null),
                hint = "",
                identifier = "forecast_graph_root"
            ),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            VentusTopBar(
                currentRoute = "graph",
                onNavigateToDashboard = onNavigateToDashboard,
                onNavigateToGrid = onNavigateToGrid,
                onNavigateToGraph = onNavigateToGraph,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToSearch = onNavigateToSearch,
                onNavigateToLogin = onNavigateToLogin,
                onNavigateToProfile = onNavigateToProfile,
                onLogout = onLogout,
                onToggleFavorite = onToggleFavorite,
                onCurrentLocationClick = {
                    if (locationPermissionState.status.isGranted) {
                        onCurrentLocationClick()
                    } else {
                        locationPermissionState.launchPermissionRequest()
                    }
                },
                isFavorite = isFavorite,
                isAuthenticated = isAuthenticated
            )
            
            org.forescoop.ventus.ui.dashboard.ForecastContextHeader(
                spotForecast = spotForecast,
                lastUpdatedAt = lastUpdatedAt,
                onSelectLocation = onNavigateToSearch,
                onRefresh = onRefresh
            )

            if (points.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.graph_unavailable))
                }
            } else {
                ForecastGraphContent(points, tempUnit, windStops, temperatureStops, timeZone = spotForecast.tz)
            }
        }
    }
}

private val GraphHourWidth = 16.dp
private val GraphHorizontalInset = 14.dp

@Composable
fun ForecastGraphContent(
    points: List<ForecastGraphPoint>,
    tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    windStops: List<ForecastGraphColorStop> = ForecastGraphScale.windKnots,
    temperatureStops: List<ForecastGraphColorStop> = ForecastGraphScale.temperatureCelsius,
    timeZone: String? = null
) {
    val textMeasurer = rememberTextMeasurer()
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val samples = remember(points) { points.filterNot { it.isAstronomyEvent } }
    val events = remember(points) { points.filter { it.isAstronomyEvent } }
    val hourSpan = remember(samples) {
        if (samples.size < 2) 1.0 else ((samples.last().date.time - samples.first().date.time) / 3_600_000.0).coerceAtLeast(1.0)
    }
    val graphWidth = GraphHorizontalInset * 2 + GraphHourWidth * hourSpan.toFloat()
    val hasWave = samples.any { it.wave != null }
    val colors = ForecastGraphColors(
        text = MaterialTheme.colorScheme.onSurface,
        secondaryText = MaterialTheme.colorScheme.onSurfaceVariant,
        background = MaterialTheme.colorScheme.background,
        isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
        windStops = windStops.takeIf { it.size > 1 } ?: ForecastGraphScale.windKnots,
        temperatureStops = temperatureStops.takeIf { it.size > 1 } ?: ForecastGraphScale.temperatureCelsius,
        tempUnit = tempUnit
    )

    LaunchedEffect(samples) {
        val first = samples.firstOrNull() ?: return@LaunchedEffect
        val hoursAhead = ((Date().time - first.date.time) / 3_600_000.0).coerceAtLeast(0.0)
        val target = with(density) { (GraphHourWidth * hoursAhead.toFloat()).toPx() } - 40f
        scrollState.scrollTo(target.toInt().coerceIn(0, scrollState.maxValue.coerceAtLeast(0)))
    }

    val allLayers = remember(samples) { GraphLayerSelection.available(samples) }
    var visibleLayers by rememberSaveable(stateSaver = GraphLayerSaver) { mutableStateOf(GraphLayer.entries.toSet()) }
    var selectedIndex by rememberSaveable(samples.size) { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    val seriesSummary = remember(samples, visibleLayers, tempUnit) { graphSeriesSummary(context, samples, visibleLayers, tempUnit) }

    Column(modifier = Modifier.fillMaxSize()) {
        ForecastGraphLegend(
            hasWave = hasWave,
            colors = colors,
            visibleLayers = visibleLayers,
            onToggle = { visibleLayers = GraphLayerSelection.toggle(visibleLayers, it) },
            onShowOnly = { visibleLayers = GraphLayerSelection.showOnly(visibleLayers, it, allLayers) }
        )
        selectedIndex?.let { samples.getOrNull(it) }?.let { sample ->
            GraphValuesCard(sample, tempUnit, timeZone, visibleLayers, onClose = { selectedIndex = null })
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .horizontalScroll(scrollState)
                .padding(vertical = 8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(graphWidth)
                    .fillMaxHeight()
                    .heightIn(min = if (hasWave) 340.dp else 260.dp)
                    .semantics { contentDescription = seriesSummary }
                    .pointerInput(samples) {
                        detectTapGestures { offset ->
                            val first = samples.firstOrNull() ?: return@detectTapGestures
                            val hours = (offset.x - GraphHorizontalInset.toPx()) / GraphHourWidth.toPx()
                            val date = Date(first.date.time + (hours * 3_600_000f).toLong())
                            val index = GraphLayerSelection.nearestIndex(samples, date)
                            selectedIndex = if (index == selectedIndex) null else index
                        }
                    }
            ) {
                drawForecastGraph(samples, events, textMeasurer, colors, visibleLayers, selectedIndex)
            }
        }
    }
}

data class ForecastGraphColors(
    val text: Color,
    val secondaryText: Color,
    val background: Color,
    val isDark: Boolean,
    val windStops: List<ForecastGraphColorStop> = ForecastGraphScale.windKnots,
    val temperatureStops: List<ForecastGraphColorStop> = ForecastGraphScale.temperatureCelsius,
    val tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS
) {
    fun celsius(value: Double): Double =
        if (tempUnit == TemperatureUnit.FAHRENHEIT) (value - 32) * 5 / 9 else value
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForecastGraphLegend(
    hasWave: Boolean = false,
    colors: ForecastGraphColors? = null,
    visibleLayers: Set<GraphLayer> = GraphLayer.entries.toSet(),
    onToggle: (GraphLayer) -> Unit = {},
    onShowOnly: (GraphLayer) -> Unit = {}
) {
    val windStops = colors?.windStops ?: ForecastGraphScale.windKnots
    val temperatureStops = colors?.temperatureStops ?: ForecastGraphScale.temperatureCelsius
    val tempLabel = (colors?.tempUnit ?: TemperatureUnit.CELSIUS).label
    val layers = GraphLayer.entries.filter { hasWave || it != GraphLayer.WAVE }
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        layers.forEach { layer ->
            val brush = when (layer) {
                GraphLayer.WIND -> SolidColor(MaterialTheme.colorScheme.onSurface)
                GraphLayer.GUSTS -> Brush.horizontalGradient(*ForecastGraphScale.gradientStops(windStops, 0.0, 35.0))
                GraphLayer.CLOUDS -> SolidColor(Color.Gray.copy(alpha = 0.55f))
                GraphLayer.HUMIDITY -> SolidColor(GraphHumidityColor)
                GraphLayer.PRESSURE -> SolidColor(GraphPressureColor)
                GraphLayer.TEMPERATURE -> Brush.horizontalGradient(*ForecastGraphScale.gradientStops(temperatureStops, 5.0, 30.0))
                GraphLayer.RAIN -> SolidColor(GraphPressureColor.copy(alpha = 0.6f))
                GraphLayer.WAVE -> SolidColor(GraphWaveColor)
            }
            val name = stringResource(layer.labelRes)
            val label = when (layer) {
                GraphLayer.WIND -> "$name (kt)"
                GraphLayer.TEMPERATURE -> "$name ($tempLabel)"
                else -> name
            }
            LegendItem(label, brush, layer in visibleLayers, onClick = { onToggle(layer) }, onLongClick = { onShowOnly(layer) })
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LegendItem(
    label: String,
    brush: Brush,
    isVisible: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val state = stringResource(if (isVisible) R.string.graph_layer_shown else R.string.graph_layer_hidden)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClickLabel = stringResource(R.string.graph_layer_toggle),
                onLongClickLabel = stringResource(R.string.graph_layer_show_only),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { stateDescription = state; selected = isVisible }
            .alpha(if (isVisible) 1f else 0.4f)
            .padding(horizontal = 6.dp)
    ) {
        Box(modifier = Modifier.size(width = 18.dp, height = 10.dp).background(brush, RoundedCornerShape(2.dp)))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textDecoration = if (isVisible) null else androidx.compose.ui.text.style.TextDecoration.LineThrough
        )
    }
}

private val GraphHumidityColor = Color(0xFF4CAF50)
private val GraphPressureColor = Color(0xFF2F6FE0)
private val GraphWaveColor = Color(0xFF3F51B5)

private val GraphLayerSaver = androidx.compose.runtime.saveable.Saver<Set<GraphLayer>, String>(
    save = { set -> set.joinToString(",") { it.name } },
    restore = { value -> value.split(",").mapNotNull { name -> GraphLayer.entries.firstOrNull { it.name == name } }.toSet() }
)

@Composable
private fun GraphValuesCard(
    sample: ForecastGraphPoint,
    tempUnit: TemperatureUnit,
    timeZone: String?,
    visibleLayers: Set<GraphLayer>,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val values = graphSampleValues(context, sample, tempUnit).filter { it.first in visibleLayers }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .semantics(mergeDescendants = true) { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                ForecastDateFormatter.formatDay(sample.date, timeZone) + " · " + ForecastDateFormatter.formatHour(context, sample.date, timeZone),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                values.joinToString("  ·  ") { "${context.getString(it.first.labelRes)} ${it.second}" },
                style = MaterialTheme.typography.bodySmall
            )
        }
        androidx.compose.material3.IconButton(onClick = onClose) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Default.Close,
                contentDescription = stringResource(R.string.graph_close_values)
            )
        }
    }
}

internal fun graphSampleValues(context: android.content.Context, sample: ForecastGraphPoint, tempUnit: TemperatureUnit): List<Pair<GraphLayer, String>> =
    listOfNotNull(
        GraphLayer.WIND to "${sample.wind.roundToInt()} kt",
        GraphLayer.GUSTS to "${sample.gust.roundToInt()} kt",
        GraphLayer.TEMPERATURE to "${sample.temperature.roundToInt()}${tempUnit.label}",
        GraphLayer.CLOUDS to "${sample.cloudCover.roundToInt()}%",
        GraphLayer.HUMIDITY to "${sample.humidity.roundToInt()}%",
        sample.pressure.takeIf { it > 0 }?.let { GraphLayer.PRESSURE to "${it.roundToInt()} hPa" },
        GraphLayer.RAIN to String.format(Locale.getDefault(), "%.1f mm", sample.precipitation),
        sample.wave?.let { GraphLayer.WAVE to String.format(Locale.getDefault(), "%.1f m", it) }
    )

internal fun graphSeriesSummary(
    context: android.content.Context,
    samples: List<ForecastGraphPoint>,
    visible: Set<GraphLayer>,
    tempUnit: TemperatureUnit
): String {
    if (samples.isEmpty()) return ""
    fun line(layer: GraphLayer, values: List<Double>, format: (Double) -> String): String? {
        if (layer !in visible || values.isEmpty()) return null
        return context.getString(R.string.graph_series_summary, context.getString(layer.labelRes), format(values.min()), format(values.max()))
    }
    return listOfNotNull(
        line(GraphLayer.WIND, samples.map { it.wind }) { "${it.roundToInt()} kt" },
        line(GraphLayer.GUSTS, samples.map { it.gust }) { "${it.roundToInt()} kt" },
        line(GraphLayer.TEMPERATURE, samples.map { it.temperature }) { "${it.roundToInt()}${tempUnit.label}" },
        line(GraphLayer.CLOUDS, samples.map { it.cloudCover }) { "${it.roundToInt()}%" },
        line(GraphLayer.HUMIDITY, samples.map { it.humidity }) { "${it.roundToInt()}%" },
        line(GraphLayer.PRESSURE, samples.map { it.pressure }.filter { it > 0 }) { "${it.roundToInt()} hPa" },
        line(GraphLayer.RAIN, samples.map { it.precipitation }) { String.format(Locale.getDefault(), "%.1f mm", it) },
        line(GraphLayer.WAVE, samples.mapNotNull { it.wave }) { String.format(Locale.getDefault(), "%.1f m", it) }
    ).joinToString(". ")
}

private fun DrawScope.drawForecastGraph(
    samples: List<ForecastGraphPoint>,
    events: List<ForecastGraphPoint>,
    textMeasurer: TextMeasurer,
    colors: ForecastGraphColors,
    visible: Set<GraphLayer> = GraphLayer.entries.toSet(),
    selectedIndex: Int? = null
) {
    if (samples.isEmpty()) return
    val inset = GraphHorizontalInset.toPx()
    val hourWidth = GraphHourWidth.toPx()
    val start = samples.first().date.time
    val end = samples.last().date.time
    fun x(date: Date): Float = inset + ((date.time - start) / 3_600_000f) * hourWidth
    fun xAt(millis: Long): Float = inset + ((millis - start) / 3_600_000f) * hourWidth
    val xs = samples.map { x(it.date) }
    val hasWave = samples.any { it.wave != null }

    val axisHeight = 36.dp.toPx()
    val waveHeight = if (hasWave) 90.dp.toPx() else 0f
    val available = (size.height - axisHeight - waveHeight - (if (hasWave) 24.dp.toPx() else 0f) - 8.dp.toPx()).coerceAtLeast(180.dp.toPx())
    val gap = 26.dp.toPx()
    val windHeight = (available - gap) * 0.5f
    val windTop = axisHeight + 6.dp.toPx()
    val windBottom = windTop + windHeight
    val weatherTop = windBottom + gap
    val weatherBottom = weatherTop + (available - gap - windHeight)
    val waveTop = weatherBottom + 24.dp.toPx()
    val bottom = if (hasWave) waveTop + waveHeight else weatherBottom

    val steps = samples.zipWithNext { a, b -> (b.date.time - a.date.time) / 3_600_000.0 }.sorted()
    val typicalStep = if (steps.isEmpty()) 1.0 else steps[steps.size / 2].coerceAtLeast(0.25)
    val labelStride = (3 / typicalStep).roundToInt().coerceAtLeast(1)
    val calendar = Calendar.getInstance()
    fun hourOf(date: Date): Int { calendar.time = date; return calendar.get(Calendar.HOUR_OF_DAY) }
    val anchor = samples.indexOfFirst { hourOf(it.date) % 3 == 0 }.coerceAtLeast(0)
    fun labelIndices(offset: Int = 0, every: Int = 1): List<Int> {
        val stride = labelStride * every
        return samples.indices.filter { index ->
            val distance = index - anchor - offset * labelStride
            distance >= 0 && distance % stride == 0
        }
    }

    fun drawCentered(text: String, center: Offset, style: TextStyle) {
        val layout = textMeasurer.measure(text, style)
        drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
    }

    fun smoothPath(values: List<Double>, y: (Double) -> Float, path: Path = Path(), continuing: Boolean = false, xsIn: List<Float> = xs): Path {
        if (values.isEmpty()) return path
        fun point(i: Int) = Offset(xsIn[i], y(values[i]))
        if (continuing) path.lineTo(point(0).x, point(0).y) else path.moveTo(point(0).x, point(0).y)
        for (i in 0 until values.size - 1) {
            val p0 = point(maxOf(i - 1, 0))
            val p1 = point(i)
            val p2 = point(i + 1)
            val p3 = point(minOf(i + 2, values.size - 1))
            path.cubicTo(
                p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6,
                p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6,
                p2.x, p2.y
            )
        }
        return path
    }

    val nightShade = colors.secondaryText.copy(alpha = 0.09f)
    var nightStart: Long? = null
    var nightEnd: Long? = null
    fun flushNight() {
        val s = nightStart ?: return
        val e = nightEnd ?: return
        val minX = xAt(s - 1_800_000).coerceAtLeast(inset)
        val maxX = xAt(e + 1_800_000).coerceAtMost(xAt(end))
        drawRect(nightShade, topLeft = Offset(minX, 0f), size = Size((maxX - minX).coerceAtLeast(0f), bottom))
        nightStart = null
        nightEnd = null
    }
    samples.forEach { sample ->
        if (!sample.isNight) return@forEach
        val last = nightEnd
        if (last != null && sample.date.time - last <= 3 * 3_600_000L) {
            nightEnd = sample.date.time
        } else {
            flushNight()
            nightStart = sample.date.time
            nightEnd = sample.date.time
        }
    }
    flushNight()

    val dayFormat = SimpleDateFormat("EEE d/M", Locale.getDefault())
    val dayCalendar = Calendar.getInstance().apply {
        timeInMillis = start
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    while (dayCalendar.timeInMillis <= end) {
        val dayX = xAt(dayCalendar.timeInMillis)
        if (dayCalendar.timeInMillis > start) {
            drawLine(
                color = colors.secondaryText.copy(alpha = 0.45f),
                start = Offset(dayX, 0f),
                end = Offset(dayX, bottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        }
        val labelX = maxOf(dayX, inset) + 4.dp.toPx()
        if (labelX < xAt(end) - 30.dp.toPx()) {
            drawText(
                textMeasurer.measure(dayFormat.format(dayCalendar.time), TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.text)),
                topLeft = Offset(labelX, 1.dp.toPx())
            )
        }
        dayCalendar.add(Calendar.DAY_OF_MONTH, 1)
    }
    val hourCalendar = Calendar.getInstance().apply {
        timeInMillis = start
        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    while (hourCalendar.timeInMillis <= end) {
        val hour = hourCalendar.get(Calendar.HOUR_OF_DAY)
        if (hourCalendar.timeInMillis >= start && hour % 3 == 0) {
            drawCentered("${hour}h", Offset(xAt(hourCalendar.timeInMillis), 27.dp.toPx()), TextStyle(fontSize = 10.sp, color = colors.secondaryText))
        }
        hourCalendar.add(Calendar.HOUR_OF_DAY, 1)
    }

    events.forEach { event ->
        val eventX = x(event.date)
        if (eventX < inset || eventX > xAt(end)) return@forEach
        val isMoon = event.id.startsWith("moon:")
        val symbol = when {
            event.id.contains("sunrise") -> "☀︎↑"
            event.id.contains("sunset") -> "☀︎↓"
            isMoon && event.id.contains("rise") -> "☾↑"
            isMoon -> "☾↓"
            else -> return@forEach
        }
        drawCentered(symbol, Offset(eventX, windTop + 6.dp.toPx()), TextStyle(fontSize = 10.sp, color = if (isMoon) Color(0xFF5C6BC0) else Color(0xFFFF9800)))
    }

    val maxGust = ((samples.maxOfOrNull { it.gust } ?: 1.0) * 1.18).coerceAtLeast(10.0)
    val plotTop = windTop + 18.dp.toPx()
    val windY: (Double) -> Float = { windBottom - (it.coerceAtLeast(0.0) / maxGust).toFloat() * (windBottom - plotTop) }
    val gustArea = smoothPath(samples.map { it.gust }, windY)
    gustArea.lineTo(xs.last(), windBottom)
    gustArea.lineTo(xs.first(), windBottom)
    gustArea.close()
    if (GraphLayer.GUSTS in visible) drawPath(
        gustArea,
        brush = Brush.verticalGradient(
            *ForecastGraphScale.gradientStops(colors.windStops, 0.0, maxGust, if (colors.isDark) 0.72f else 0.85f, dimsBrightColors = colors.isDark),
            startY = windBottom,
            endY = plotTop
        )
    )
    drawLine(colors.secondaryText.copy(alpha = 0.35f), Offset(xs.first(), windBottom), Offset(xs.last(), windBottom), 1.dp.toPx())
    if (GraphLayer.WIND in visible) drawPath(smoothPath(samples.map { it.wind }, windY), colors.text, style = Stroke(width = 2.dp.toPx()))

    val halo = Shadow(color = if (colors.isDark) Color.Black.copy(alpha = 0.9f) else Color.White, blurRadius = 4f)
    labelIndices().forEach { index ->
        val sample = samples[index]
        val gustY = windY(sample.gust)
        val windPointY = windY(sample.wind)
        if (GraphLayer.GUSTS in visible && (GraphLayer.WIND !in visible || windPointY - gustY >= 14.dp.toPx())) {
            drawCentered(sample.gust.roundToInt().toString(), Offset(xs[index], gustY - 8.dp.toPx()), TextStyle(fontSize = 10.sp, color = colors.secondaryText))
        }
        if (GraphLayer.WIND !in visible) return@forEach
        drawCentered(
            sample.wind.roundToInt().toString(),
            Offset(xs[index], windPointY - 9.dp.toPx()),
            TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.text, shadow = halo)
        )
        sample.direction?.let { direction ->
            val center = Offset(xs[index], minOf(windPointY + 14.dp.toPx(), windBottom + 14.dp.toPx()))
            rotate(direction.toFloat(), pivot = center) {
                drawCentered("↓", center, TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.text, shadow = halo))
            }
        }
    }

    val weatherHeight = weatherBottom - weatherTop
    val layerHeight = weatherHeight * 0.32f
    fun fraction(value: Double?) = ((value ?: 0.0).coerceIn(0.0, 100.0) / 100.0)
    val hasLayers = samples.any { it.cloudCoverLow != null || it.cloudCoverMid != null || it.cloudCoverHigh != null }
    if (GraphLayer.CLOUDS !in visible) Unit else if (hasLayers) {
        val high = Path().apply { moveTo(xs.first(), weatherTop) }
        smoothPath(samples.map { fraction(it.cloudCoverHigh) }, { weatherTop + it.toFloat() * layerHeight }, high, continuing = true)
        high.lineTo(xs.last(), weatherTop); high.close()
        drawPath(high, Color.Gray.copy(alpha = 0.22f))

        val midY = weatherTop + weatherHeight / 2
        val midValues = samples.map { fraction(it.cloudCoverMid) }
        val mid = smoothPath(midValues, { midY - it.toFloat() * layerHeight / 2 })
        smoothPath(midValues.reversed(), { midY + it.toFloat() * layerHeight / 2 }, mid, continuing = true, xsIn = xs.reversed())
        mid.close()
        drawPath(mid, Color.Gray.copy(alpha = 0.32f))

        val low = Path().apply { moveTo(xs.first(), weatherBottom) }
        smoothPath(samples.map { fraction(it.cloudCoverLow) }, { weatherBottom - it.toFloat() * layerHeight }, low, continuing = true)
        low.lineTo(xs.last(), weatherBottom); low.close()
        drawPath(low, Color.Gray.copy(alpha = 0.45f))
    } else {
        val total = Path().apply { moveTo(xs.first(), weatherTop) }
        smoothPath(samples.map { fraction(it.cloudCover) }, { weatherTop + it.toFloat() * weatherHeight * 0.5f }, total, continuing = true)
        total.lineTo(xs.last(), weatherTop); total.close()
        drawPath(total, Color.Gray.copy(alpha = 0.35f))
    }

    val rainColor = Color(0xFF2F6FE0)
    val barWidth = (hourWidth * typicalStep.toFloat() - 3.dp.toPx()).coerceAtLeast(3.dp.toPx())
    val labelSet = labelIndices().toSet()
    samples.forEachIndexed { index, sample ->
        if (GraphLayer.RAIN !in visible || sample.precipitation <= 0.05) return@forEachIndexed
        val barHeight = (sample.precipitation.toFloat() * 14.dp.toPx()).coerceAtMost(weatherHeight * 0.4f)
        drawRect(rainColor.copy(alpha = 0.55f), topLeft = Offset(xs[index] - barWidth / 2, weatherBottom - barHeight), size = Size(barWidth, barHeight))
        if (sample.precipitation >= 1 && index in labelSet) {
            drawCentered(String.format(Locale.getDefault(), "%.1f", sample.precipitation), Offset(xs[index], weatherBottom - barHeight - 7.dp.toPx()), TextStyle(fontSize = 9.sp, color = rainColor))
        }
    }

    val innerTop = weatherTop + 14.dp.toPx()
    val innerBottom = weatherBottom - 14.dp.toPx()
    val innerHeight = innerBottom - innerTop
    val humidityColor = Color(0xFF4CAF50)
    val humidityY: (Double) -> Float = { innerBottom - (it.coerceIn(0.0, 100.0) / 100.0).toFloat() * innerHeight }
    if (GraphLayer.HUMIDITY in visible) drawPath(smoothPath(samples.map { it.humidity }, humidityY), humidityColor, style = Stroke(width = 1.5.dp.toPx()))
    if (GraphLayer.HUMIDITY in visible) labelIndices(every = 2).forEach { index ->
        drawCentered(samples[index].humidity.roundToInt().toString(), Offset(xs[index], humidityY(samples[index].humidity) + 9.dp.toPx()), TextStyle(fontSize = 9.sp, color = humidityColor))
    }

    val pressures = samples.map { it.pressure }.filter { it > 0 }
    if (pressures.isNotEmpty() && GraphLayer.PRESSURE in visible) {
        val center = (pressures.min() + pressures.max()) / 2
        val halfSpan = ((pressures.max() - pressures.min()) / 2 + 2).coerceAtLeast(6.0)
        val pressureY: (Double) -> Float = { innerBottom - ((it - (center - halfSpan)) / (halfSpan * 2)).toFloat() * innerHeight }
        val pressureColor = Color(0xFF2F6FE0)
        drawPath(smoothPath(samples.map { if (it.pressure > 0) it.pressure else center }, pressureY), pressureColor, style = Stroke(width = 1.5.dp.toPx()))
        labelIndices(offset = 1, every = 2).filter { samples[it].pressure > 0 }.forEach { index ->
            drawCentered(samples[index].pressure.roundToInt().toString(), Offset(xs[index], pressureY(samples[index].pressure) - 8.dp.toPx()), TextStyle(fontSize = 9.sp, color = pressureColor))
        }
    }

    val temperatures = samples.map { it.temperature }
    if (temperatures.isNotEmpty() && GraphLayer.TEMPERATURE in visible) {
        val center = (temperatures.min() + temperatures.max()) / 2
        val halfSpan = ((temperatures.max() - temperatures.min()) / 2 + 1.5).coerceAtLeast(4.0)
        val bandTop = innerTop + 10.dp.toPx()
        val bandBottom = innerBottom - 10.dp.toPx()
        val temperatureY: (Double) -> Float = { bandBottom - ((it - (center - halfSpan)) / (halfSpan * 2)).toFloat() * (bandBottom - bandTop) }
        drawPath(smoothPath(temperatures, temperatureY), colors.text.copy(alpha = 0.7f), style = Stroke(width = 1.dp.toPx()))
        labelIndices().forEach { index ->
            val value = temperatures[index]
            val point = Offset(xs[index], temperatureY(value))
            drawCircle(ForecastGraphScale.color(colors.celsius(value), colors.temperatureStops), radius = 10.dp.toPx(), center = point)
            drawCircle(Color.Black.copy(alpha = 0.55f), radius = 10.dp.toPx(), center = point, style = Stroke(width = 0.75.dp.toPx()))
            drawCentered(value.roundToInt().toString(), point, TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Black))
        }
    }

    if (hasWave && GraphLayer.WAVE in visible) {
        val waveColor = Color(0xFF3F51B5)
        val maxWave = (samples.mapNotNull { it.wave }.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val waveBottom = waveTop + waveHeight
        val waveY: (Double) -> Float = { waveBottom - (it / maxWave).toFloat() * (waveHeight - 14.dp.toPx()) }
        val waveValues = samples.map { it.wave ?: 0.0 }
        val area = smoothPath(waveValues, waveY)
        area.lineTo(xs.last(), waveBottom); area.lineTo(xs.first(), waveBottom); area.close()
        drawPath(area, waveColor.copy(alpha = 0.25f))
        drawPath(smoothPath(waveValues, waveY), waveColor, style = Stroke(width = 1.5.dp.toPx()))
        labelIndices().filter { samples[it].wave != null }.forEach { index ->
            drawCentered(String.format(Locale.getDefault(), "%.1f", samples[index].wave), Offset(xs[index], waveY(samples[index].wave ?: 0.0) - 9.dp.toPx()), TextStyle(fontSize = 9.sp, color = colors.text))
        }
    }

    selectedIndex?.let { samples.getOrNull(it) }?.let {
        val markerX = xs[selectedIndex]
        drawLine(Color(0xFF2F6FE0), Offset(markerX, axisHeight), Offset(markerX, bottom), 2.dp.toPx())
        drawCircle(Color(0xFF2F6FE0), radius = 4.dp.toPx(), center = Offset(markerX, axisHeight))
    }
}

private fun createPoints(source: SpotForecast, tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS, hourStep: Int = 1): List<ForecastGraphPoint> {
    val weather = source.forecast ?: return emptyList()
    val basePoints = source.graphHours(hourStep).mapNotNull { hour ->
        val date = source.forecastDate(hour) ?: return@mapNotNull null
        
        val windKts = weather.windSpeed(hour) ?: 0.0
        val gustKts = weather.windGustsKnots(hour) ?: windKts
        
        ForecastGraphPoint(
            id = hour,
            date = date,
            wind = windKts,
            gust = gustKts,
            direction = weather.windDirection(hour),
            cloudCover = weather.cloudCoverTotal(hour)?.toDouble() ?: 0.0,
            humidity = weather.relativeHumidity(hour)?.toDouble() ?: 0.0,
            pressure = weather.seaLevelPressure(hour) ?: 0.0,
            temperature = Temperature(weather.temperatureReal(hour) ?: weather.temperature(hour) ?: 0.0).value(tempUnit),
            precipitation = (weather.precipitation1(hour) ?: weather.precipitation(hour)) ?: 0.0,
            wave = weather.waveHeight(hour),
            cloudCoverLow = weather.cloudCoverLow(hour)?.toDouble(),
            cloudCoverMid = weather.cloudCoverMid(hour)?.toDouble(),
            cloudCoverHigh = weather.cloudCoverHigh(hour)?.toDouble(),
            isNight = !source.isDaylight(date)
        )
    }
    
    if (basePoints.size < 2) return basePoints
    
    val daylightPoints = source.insertingDaylightEvents<ForecastGraphPoint>(
        items = basePoints,
        dateProvider = { it.date },
        makeEvent = { prev, next, eventDate, symbolName ->
            ForecastGraphPoint(
                id = "sun:$symbolName:${prev.id}:${next.id}",
                date = eventDate,
                wind = (prev.wind + next.wind) / 2,
                gust = (prev.gust + next.gust) / 2,
                direction = if (prev.direction != null && next.direction != null) (prev.direction + next.direction) / 2 else prev.direction ?: next.direction,
                cloudCover = (prev.cloudCover + next.cloudCover) / 2,
                humidity = (prev.humidity + next.humidity) / 2,
                pressure = (prev.pressure + next.pressure) / 2,
                temperature = (prev.temperature + next.temperature) / 2,
                precipitation = (prev.precipitation + next.precipitation) / 2
            )
        }
    )
    
    if (daylightPoints.isEmpty()) return daylightPoints
    
    val firstDate = daylightPoints.first().date
    val lastDate = daylightPoints.last().date
    val moonEvents = ForecastMoonCalendar.events(source, firstDate, lastDate)
    
    val moonPoints = moonEvents.mapNotNull { event ->
        val nearest = daylightPoints.minByOrNull { Math.abs(it.date.time - event.first.time) } ?: return@mapNotNull null
        ForecastGraphPoint(
            id = "moon:${event.second}:${nearest.id}",
            date = event.first,
            wind = nearest.wind,
            gust = nearest.gust,
            direction = nearest.direction,
            cloudCover = nearest.cloudCover,
            humidity = nearest.humidity,
            pressure = nearest.pressure,
            temperature = nearest.temperature,
            precipitation = nearest.precipitation
        )
    }
    
    return (daylightPoints + moonPoints).sortedBy { it.date }
}
