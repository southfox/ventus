package org.forescoop.ventus.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.conditionIcon
import org.forescoop.ventus.ui.common.AtmosphericPressure
import org.forescoop.ventus.ui.common.ForecastDateFormatter
import org.forescoop.ventus.ui.common.ForecastDaylightSummary
import org.forescoop.ventus.ui.common.FreezingLevel
import org.forescoop.ventus.ui.common.FreezingLevelUnit
import org.forescoop.ventus.ui.common.Knots
import org.forescoop.ventus.ui.common.Precipitation
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.PressureUnit
import org.forescoop.ventus.ui.common.Temperature
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.VentusTopBar
import org.forescoop.ventus.ui.common.WeatherColorScale
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.common.conditionImageVector
import org.forescoop.ventus.ui.common.formatWindDirection
import org.forescoop.ventus.ui.dashboard.ForecastContextHeader
import org.forescoop.ventus.ui.dashboard.parseMarkdown
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class OverviewUnits(
    val wind: WindSpeedUnit,
    val temperature: TemperatureUnit,
    val precipitation: PrecipitationUnit,
    val pressure: PressureUnit,
    val freezingLevel: FreezingLevelUnit
)

data class OverviewDay(val label: String, val symbolName: String, val low: Double, val high: Double)

fun SpotForecast.overviewHours(limit: Int = 25): List<String> {
    val current = currentForecastHour?.toIntOrNull() ?: return availableForecastHours.take(limit)
    return availableForecastHours.filter { (it.toIntOrNull() ?: -1) >= current }.take(limit)
}

fun SpotForecast.overviewDays(todayLabel: String, locale: Locale = Locale.getDefault(), maxDays: Int = 10): List<OverviewDay> {
    val weather = forecast ?: return emptyList()
    val zone = TimeZone.getTimeZone(tz ?: "UTC")
    val calendar = Calendar.getInstance(zone)
    val today = Calendar.getInstance(zone).let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
    val formatter = SimpleDateFormat("EEE d", locale).apply { timeZone = zone }
    return availableForecastHours
        .mapNotNull { hour -> forecastDate(hour)?.let { hour to it } }
        .groupBy { (_, date) -> calendar.time = date; calendar.get(Calendar.YEAR) * 1000 + calendar.get(Calendar.DAY_OF_YEAR) }
        .toSortedMap()
        .filterKeys { it >= today }
        .entries
        .take(maxDays)
        .mapNotNull { (key, entries) ->
            val temperatures = entries.mapNotNull { (hour, _) -> weather.temperatureReal(hour) ?: weather.temperature(hour) }
            if (temperatures.isEmpty()) return@mapNotNull null
            OverviewDay(
                label = if (key == today) todayLabel else formatter.format(entries.first().second),
                symbolName = conditionIcon(entries.map { it.first }).symbolName,
                low = temperatures.min(),
                high = temperatures.max()
            )
        }
}

@Composable
fun ForecastOverviewScreen(
    spotForecast: SpotForecast,
    summary: String,
    units: OverviewUnits,
    lastUpdatedAt: Long?,
    onRefresh: () -> Unit,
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
    isAuthenticated: Boolean
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            VentusTopBar(
                currentRoute = "overview",
                onNavigateToDashboard = onNavigateToDashboard,
                onNavigateToGrid = onNavigateToGrid,
                onNavigateToGraph = onNavigateToGraph,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToSearch = onNavigateToSearch,
                onNavigateToLogin = onNavigateToLogin,
                onNavigateToProfile = onNavigateToProfile,
                onLogout = onLogout,
                onToggleFavorite = onToggleFavorite,
                onCurrentLocationClick = onCurrentLocationClick,
                isFavorite = isFavorite,
                isAuthenticated = isAuthenticated
            )
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    ForecastContextHeader(
                        spotForecast = spotForecast,
                        lastUpdatedAt = lastUpdatedAt,
                        onSelectLocation = onNavigateToSearch,
                        onRefresh = onRefresh
                    )
                    OverviewContent(spotForecast, summary, units)
                }
            }
        }
    }
}

@Composable
fun OverviewContent(spotForecast: SpotForecast, summary: String, units: OverviewUnits) {
    val hour = spotForecast.currentForecastHour
    val weather = spotForecast.forecast
    Column(
        modifier = Modifier
            .padding(horizontal = VentusSpacing.screenHorizontal, vertical = VentusSpacing.s)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), VentusShapes.card)
            .padding(VentusSpacing.l),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.l)
    ) {
        TemperatureHeader(spotForecast, hour, units.temperature)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        HourlySection(spotForecast, units)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ForecastDaylightSummary(spotForecast, hour, horizontalInset = 0.dp)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        if (weather != null && hour != null) {
            ConditionsSection(spotForecast, hour, units)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        }
        if (summary.isNotBlank()) {
            InsightSection(summary)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        }
        DailySection(spotForecast, units.temperature)
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(VentusSpacing.s))
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        trailing?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun TemperatureHeader(spotForecast: SpotForecast, hour: String?, unit: TemperatureUnit) {
    val weather = spotForecast.forecast ?: return
    val celsius = weather.temperature(hour) ?: weather.temperatureReal(hour) ?: return
    val real = weather.temperatureReal(hour)
    val shown = Temperature(celsius).value(unit).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(VentusSpacing.m)) {
        Icon(conditionImageVector(spotForecast.weatherSymbolName(hour)), contentDescription = null, modifier = Modifier.size(40.dp))
        Icon(Icons.Outlined.Thermostat, contentDescription = null, tint = WeatherColorScale.temperatureColor(celsius), modifier = Modifier.size(32.dp))
        Text("$shown${unit.label}", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Light)
        if (real != null && real.roundToInt() != celsius.roundToInt()) {
            Text("${Temperature(real).value(unit).roundToInt()}°", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HourlySection(spotForecast: SpotForecast, units: OverviewUnits) {
    val context = LocalContext.current
    val weather = spotForecast.forecast ?: return
    val hours = remember(spotForecast) { spotForecast.overviewHours() }
    if (hours.isEmpty()) return
    val scroll = rememberScrollState()
    val nowLabel = stringResource(R.string.overview_now)
    val locale = Locale.getDefault()
    SectionTitle(Icons.Outlined.Schedule, stringResource(R.string.overview_hourly), pluralStringResource(R.plurals.overview_hours_count, hours.size, hours.size))
    val labels = listOf(
        "",
        "",
        stringResource(R.string.overview_row_temp, units.temperature.label),
        stringResource(R.string.overview_row_wind, units.wind.label),
        stringResource(R.string.overview_row_gusts, units.wind.label),
        stringResource(R.string.overview_direction),
        stringResource(R.string.overview_row_freezing, units.freezingLevel.label),
        stringResource(R.string.overview_row_precip, units.precipitation.label)
    )
    val rowHeight = 26.dp
    Row {
        Column(modifier = Modifier.width(112.dp)) {
            labels.forEachIndexed { index, label ->
                Box(modifier = Modifier.height(if (index == 1) 30.dp else rowHeight), contentAlignment = Alignment.CenterStart) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        Row(modifier = Modifier.horizontalScroll(scroll)) {
            hours.forEachIndexed { index, h ->
                val isNow = index == 0
                val temp = weather.temperature(h) ?: weather.temperatureReal(h)
                val wind = weather.windSpeed(h)
                val gust = weather.windGustsKnots(h)
                val direction = weather.windDirection(h)
                val freezing = weather.freezingLevelHeightInMeters(h)
                val precip = weather.precipitation(h) ?: weather.precipitation1(h)
                val timeLabel = if (isNow) nowLabel else ForecastDateFormatter.formatHour(context, spotForecast.forecastDate(h), spotForecast.tz)
                val cells = listOf(
                    temp?.let { "${Temperature(it).value(units.temperature).roundToInt()}°" } ?: "—",
                    wind?.let { "${Knots(it).value(units.wind).roundToInt()}" } ?: "—",
                    gust?.let { "${Knots(it).value(units.wind).roundToInt()}" } ?: "—",
                    formatWindDirection(direction, false),
                    freezing?.let { String.format(locale, "%,d", FreezingLevel(it).value(units.freezingLevel).roundToInt()) } ?: "—",
                    precip?.takeIf { it > 0 }?.let { String.format(locale, "%.1f", Precipitation(it).value(units.precipitation)) } ?: ""
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(60.dp)
                        .background(if (isNow) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent, VentusShapes.small)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$timeLabel, ${cells[0]}, ${labels[3]} ${cells[1]}, ${labels[4]} ${cells[2]}"
                        }
                ) {
                    Box(Modifier.height(rowHeight), contentAlignment = Alignment.Center) {
                        Text(timeLabel, style = MaterialTheme.typography.labelMedium, fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                    Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                        Icon(conditionImageVector(spotForecast.weatherSymbolName(h)), contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                    cells.forEachIndexed { cellIndex, value ->
                        Box(Modifier.height(rowHeight), contentAlignment = Alignment.Center) {
                            Text(
                                value,
                                style = if (cellIndex == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                                fontWeight = if (cellIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
    if (scroll.maxValue > 0) {
        LinearProgressIndicator(
            progress = { (scroll.value.toFloat() / scroll.maxValue).coerceIn(0.05f, 1f) },
            modifier = Modifier.fillMaxWidth().height(4.dp),
            drawStopIndicator = {},
            gapSize = 0.dp
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(VentusSpacing.xs))
            Text(stringResource(R.string.overview_swipe_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ConditionsSection(spotForecast: SpotForecast, hour: String, units: OverviewUnits) {
    val weather = spotForecast.forecast ?: return
    val locale = Locale.getDefault()
    SectionTitle(Icons.Outlined.ViewList, stringResource(R.string.overview_conditions))
    Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)) {
        weather.windSpeed(hour)?.let { ConditionRow(Icons.Outlined.Air, stringResource(R.string.overview_wind), String.format(locale, "%.0f %s", Knots(it).value(units.wind), units.wind.label)) }
        weather.windGustsKnots(hour)?.let { ConditionRow(Icons.Outlined.Air, stringResource(R.string.overview_gusts), String.format(locale, "%.0f %s", Knots(it).value(units.wind), units.wind.label)) }
        weather.windDirection(hour)?.let { degrees ->
            ConditionRow(Icons.Outlined.Navigation, stringResource(R.string.overview_direction), "${formatWindDirection(degrees, false)} ${degrees.roundToInt()}°")
        }
        (weather.precipitation(hour) ?: weather.precipitation1(hour))?.let {
            ConditionRow(Icons.Outlined.WaterDrop, stringResource(R.string.overview_rain), String.format(locale, "%.1f %s", Precipitation(it).value(units.precipitation), units.precipitation.label))
        }
        weather.relativeHumidity(hour)?.let { ConditionRow(Icons.Outlined.WaterDrop, stringResource(R.string.overview_humidity), "$it%") }
        weather.cloudCoverTotal(hour)?.let { ConditionRow(Icons.Outlined.Cloud, stringResource(R.string.overview_clouds), "$it%") }
        weather.seaLevelPressure(hour)?.let {
            val value = AtmosphericPressure(it).value(units.pressure)
            val text = if (units.pressure == PressureUnit.entries.firstOrNull { u -> u.label == "inHg" }) String.format(locale, "%.2f", value) else value.roundToInt().toString()
            ConditionRow(Icons.Outlined.Speed, stringResource(R.string.overview_pressure), "$text ${units.pressure.label}")
        }
    }
}

@Composable
private fun ConditionRow(icon: ImageVector, title: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(VentusSpacing.m))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun InsightSection(summary: String) {
    SectionTitle(Icons.Outlined.AutoAwesome, stringResource(R.string.overview_insight))
    Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)) {
        summary.split("\n\n").filter { it.isNotBlank() }.forEach { section ->
            Text(parseMarkdown(section.trim()), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DailySection(spotForecast: SpotForecast, unit: TemperatureUnit) {
    val todayLabel = stringResource(R.string.overview_today)
    val days = remember(spotForecast, todayLabel) { spotForecast.overviewDays(todayLabel) }
    if (days.isEmpty()) return
    SectionTitle(Icons.Outlined.CalendarMonth, stringResource(R.string.overview_daily))
    val overallLow = days.minOf { it.low }
    val overallHigh = days.maxOf { it.high }
    val span = (overallHigh - overallLow).takeIf { it > 0 } ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)) {
        days.forEach { day ->
            val low = Temperature(day.low).value(unit).roundToInt()
            val high = Temperature(day.high).value(unit).roundToInt()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "${day.label}, $low° – $high°" }
            ) {
                Text(day.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.width(72.dp), maxLines = 1)
                Icon(conditionImageVector(day.symbolName), contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(VentusSpacing.m))
                Text("$low°", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
                Spacer(Modifier.width(VentusSpacing.s))
                Box(modifier = Modifier.weight(1f).height(6.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), VentusShapes.capsule)) {
                    val start = ((day.low - overallLow) / span).toFloat()
                    val end = ((day.high - overallLow) / span).toFloat()
                    Row(Modifier.fillMaxWidth()) {
                        if (start > 0f) Spacer(Modifier.weight(start))
                        Box(
                            Modifier
                                .weight((end - start).coerceAtLeast(0.02f))
                                .height(6.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(WeatherColorScale.temperatureColor(day.low), WeatherColorScale.temperatureColor(day.high))
                                    ),
                                    VentusShapes.capsule
                                )
                        )
                        if (end < 1f) Spacer(Modifier.weight(1f - end))
                    }
                }
                Spacer(Modifier.width(VentusSpacing.s))
                Text("$high°", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(36.dp))
            }
        }
    }
}
