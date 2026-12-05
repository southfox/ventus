package org.forescoop.ventus.ui.forecast

import org.forescoop.ventus.data.model.alignedHour
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.ForecastMoonCalendar
import org.forescoop.ventus.data.model.ForecastPrecipitationAgreement
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.precipitationAgreement
import org.forescoop.ventus.ui.common.*
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val GridColumnWidth = 60.dp
private val GridDayBandHeight = 20.dp
private val LocalGridColumnSelected = compositionLocalOf { false }

data class GridDaySegment(val date: Date, val start: Int, val end: Int)

sealed class GridHour {
    data class Forecast(val hour: String) : GridHour()
    data class SunEvent(val symbolName: String, val date: Date, val previousHour: String, val nextHour: String) : GridHour()

    val id: String get() = when(this) {
        is Forecast -> hour
        is SunEvent -> "sun:$symbolName:${date.time}"
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ForecastGridScreen(
    spotForecast: SpotForecast,
    viewModel: ForecastGridViewModel = viewModel(),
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
    onRefresh: () -> Unit = {},
    selectedHour: String? = null,
    onSelectHour: (String) -> Unit = {},
    onOpenHourInDashboard: (String) -> Unit = {},
    availableModels: List<org.forescoop.ventus.data.model.ForecastModel> = emptyList(),
    selectedModelIds: Set<String> = emptySet(),
    onModelSelectionChange: (Set<String>) -> Unit = {}
) {
    val locationPermissionState = rememberPermissionState(
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    )
    val hours = remember(spotForecast) {
        val baseHours = spotForecast.availableForecastHours
        spotForecast.insertingDaylightEvents<GridHour>(
            items = baseHours.map { GridHour.Forecast(it) },
            dateProvider = { 
                when(it) {
                    is GridHour.Forecast -> spotForecast.forecastDate(it.hour) ?: Date(0)
                    is GridHour.SunEvent -> it.date
                }
            },
            makeEvent = { prev, next, date, symbol ->
                GridHour.SunEvent(symbol, date, (prev as GridHour.Forecast).hour, (next as GridHour.Forecast).hour)
            }
        )
    }
    val windUnit by viewModel.windUnit.collectAsState()
    val tempUnit by viewModel.tempUnit.collectAsState()
    val precipUnit by viewModel.precipitationUnit.collectAsState()
    val pressureUnit by viewModel.pressureUnit.collectAsState()
    val freezingLevelUnit by viewModel.freezingLevelUnit.collectAsState()
    val waveUnit by viewModel.waveHeightUnit.collectAsState()
    val isLabelsExpanded by viewModel.isLabelsExpanded.collectAsState()
    val listState = rememberLazyListState()
    val activeHour = selectedHour ?: spotForecast.currentForecastHour
    val columnWidth = GridColumnWidth * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.7f)
    var isComparing by rememberSaveable { mutableStateOf(false) }
    val comparisonSources = remember(spotForecast) {
        spotForecast.forecasts.filter { it.model != org.forescoop.ventus.data.model.MIX_MODEL_ID && it.info != null }
    }
    val comparing = isComparing && comparisonSources.size > 1
    LaunchedEffect(spotForecast.idSpot, hours.size) {
        val index = hours.indexOfFirst { it is GridHour.Forecast && it.hour == activeHour }
        if (index > 0) listState.scrollToItem(index)
    }
    LaunchedEffect(activeHour) {
        val index = hours.indexOfFirst { it is GridHour.Forecast && it.hour == activeHour }
        if (index < 0) return@LaunchedEffect
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
        val fullyVisible = item != null && item.offset >= layout.viewportStartOffset && item.offset + item.size <= layout.viewportEndOffset
        if (!fullyVisible) listState.animateScrollToItem(maxOf(0, index - 1))
    }
    val daySegments = remember(hours) {
        val segments = mutableListOf<GridDaySegment>()
        var lastKey: String? = null
        hours.forEachIndexed { index, hour ->
            val date = when (hour) {
                is GridHour.Forecast -> spotForecast.forecastDate(hour.hour)
                is GridHour.SunEvent -> hour.date
            } ?: return@forEachIndexed
            val key = ForecastDateFormatter.dayKey(date, spotForecast.tz)
            if (key == lastKey) {
                segments[segments.size - 1] = segments.last().copy(end = index + 1)
            } else {
                segments.add(GridDaySegment(date, index, index + 1))
                lastKey = key
            }
        }
        segments.toList()
    }
    val firstHoursOfDay = remember(daySegments) { daySegments.drop(1).map { hours[it.start].id }.toSet() }
    
    val hasWaveData = remember(spotForecast) {
        spotForecast.forecast?.let { it.waveHeight("0") != null } ?: false
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .forecastAccessibilityContainer(
                label = ForecastAccessibility.summary(LocalContext.current, spotForecast, null),
                hint = "",
                identifier = "forecast_grid_root"
            ),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            VentusTopBar(
                currentRoute = "grid",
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
            GridModelBar(
                models = availableModels,
                selectedIds = selectedModelIds,
                isComparing = comparing,
                canCompare = comparisonSources.size > 1,
                onSelectionChange = onModelSelectionChange,
                onToggleCompare = { isComparing = !isComparing }
            )

            val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
            val labelColumnWidth by animateDpAsState(
                targetValue = when {
                    isLabelsExpanded -> 150.dp
                    isTablet -> 72.dp
                    else -> 44.dp
                },
                label = "labelColumnWidth"
            )
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(labelColumnWidth)
                        .verticalScroll(rememberScrollState())
                ) {
                    GridLabel(
                        text = stringResource(R.string.hour), 
                        isHeader = true, 
                        isExpanded = isLabelsExpanded,
                        onToggleExpand = { viewModel.toggleLabelsExpanded() }
                    )
                    GridLabel(stringResource(R.string.wind_speed), icon = Icons.Outlined.Air, unit = windUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleWindUnit() })
                    if (comparing) GridSourceLabels(comparisonSources, isLabelsExpanded)
                    GridLabel(stringResource(R.string.wind_gusts), icon = Icons.Outlined.WindPower, unit = windUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleWindUnit() })
                    if (comparing) GridSourceLabels(comparisonSources, isLabelsExpanded)
                    GridLabel(stringResource(R.string.wind_direction), icon = Icons.Outlined.Explore, isExpanded = isLabelsExpanded)
                    GridLabel(stringResource(R.string.temperature), icon = Icons.Outlined.DeviceThermostat, unit = tempUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleTempUnit() })
                    if (comparing) GridSourceLabels(comparisonSources, isLabelsExpanded)
                    GridLabel(stringResource(R.string.real_temperature), icon = Icons.Outlined.DeviceThermostat, unit = tempUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleTempUnit() })
                    GridLabel(stringResource(R.string.wind_chill), icon = Icons.Outlined.AcUnit, unit = tempUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleTempUnit() })
                    GridLabel(stringResource(R.string.freezing_level), icon = Icons.Outlined.Landscape, unit = freezingLevelUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleFreezingLevelUnit() })
                    GridLabel(stringResource(R.string.cloud_cover), icon = Icons.Outlined.Cloud, unit = "%", isExpanded = isLabelsExpanded)
                    GridLabel(stringResource(R.string.precipitation), icon = Icons.Outlined.BeachAccess, unit = precipUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.togglePrecipUnit() })
                    GridLabel(stringResource(R.string.pressure), icon = Icons.Outlined.Compress, unit = pressureUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.togglePressureUnit() })
                    GridLabel(stringResource(R.string.humidity), icon = Icons.Outlined.WaterDrop, unit = "%", isExpanded = isLabelsExpanded)
                    if (hasWaveData) {
                        GridLabel(stringResource(R.string.wave_height), icon = Icons.Outlined.Water, unit = waveUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleWaveUnit() })
                        GridLabel(stringResource(R.string.wave_period), icon = Icons.Outlined.Timer, unit = "s", isExpanded = isLabelsExpanded)
                        GridLabel(stringResource(R.string.wave_direction), icon = Icons.Outlined.Explore, isExpanded = isLabelsExpanded)
                    }
                }

                // Forecast Data (LazyRow)
                Column(modifier = Modifier.weight(1f)) {
                    GridDayBand(listState, daySegments, columnWidth, spotForecast.tz)
                    LazyRow(state = listState) {
                        items(hours, key = { it.id }) { hour ->
                            ForecastColumn(
                                hour, spotForecast, windUnit, tempUnit, precipUnit, pressureUnit, freezingLevelUnit, waveUnit,
                                isSelected = hour is GridHour.Forecast && hour.hour == activeHour,
                                isFirstOfDay = hour.id in firstHoursOfDay,
                                comparisonSources = if (comparing) comparisonSources else emptyList(),
                                columnWidth = columnWidth,
                                onSelect = {
                                    val target = when (hour) {
                                        is GridHour.Forecast -> hour.hour
                                        is GridHour.SunEvent -> hour.previousHour
                                    }
                                    if (target == activeHour) onOpenHourInDashboard(target) else onSelectHour(target)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GridDayBand(listState: LazyListState, segments: List<GridDaySegment>, columnWidth: Dp, timeZone: String?) {
    val density = LocalDensity.current
    val columnPx = with(density) { columnWidth.toPx() }
    val accent = MaterialTheme.colorScheme.primary
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(GridDayBandHeight)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .clipToBounds()
    ) {
        val viewport = constraints.maxWidth.toFloat()
        val offset = listState.firstVisibleItemIndex * columnPx + listState.firstVisibleItemScrollOffset
        segments.forEach { segment ->
            val start = segment.start * columnPx
            val end = segment.end * columnPx
            if (end <= offset || start >= offset + viewport) return@forEach
            val visibleStart = max(start, offset)
            val visibleEnd = min(end, offset + viewport)
            val width = with(density) { (visibleEnd - visibleStart).toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset((visibleStart - offset).roundToInt(), 0) }
                    .width(width)
                    .fillMaxHeight()
                    .drawBehind {
                        if (start >= offset && segment.start > 0) {
                            drawLine(accent.copy(alpha = 0.45f), Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
                        }
                    }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ForecastDateFormatter.formatDayTitle(segment.date, timeZone, compact = width < 180.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GridLabel(
    text: String, 
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null, 
    unit: String? = null, 
    isHeader: Boolean = false, 
    isExpanded: Boolean = true,
    onClick: (() -> Unit)? = null,
    onToggleExpand: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .height(if (isHeader) 85.dp else 30.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .clickable(enabled = onClick != null || onToggleExpand != null) { 
                if (isHeader && onToggleExpand != null) onToggleExpand()
                else onClick?.invoke() 
            }
            .padding(horizontal = 4.dp),
        contentAlignment = if (isExpanded) Alignment.CenterStart else Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isHeader) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ViewSidebar,
                    contentDescription = stringResource(R.string.toggle_labels),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            } else {
                if (icon != null) {
                    val collapsedIconSize = if (LocalConfiguration.current.smallestScreenWidthDp >= 600) 24.dp else 20.dp
                    Icon(
                        imageVector = icon,
                        contentDescription = if (isExpanded) null else text,
                        modifier = Modifier.size(if (isExpanded) 14.dp else collapsedIconSize),
                        tint = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    if (isExpanded) {
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                }
                if (isExpanded) {
                    Column {
                        Text(
                            text = text, 
                            style = MaterialTheme.typography.bodySmall, 
                            fontSize = 10.sp, 
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (unit != null) {
                            Text(
                                text = "($unit)", 
                                style = MaterialTheme.typography.labelSmall, 
                                fontSize = 8.sp, 
                                color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ForecastColumn(
    gridHour: GridHour,
    spotForecast: SpotForecast,
    windUnit: WindSpeedUnit,
    tempUnit: TemperatureUnit,
    precipUnit: PrecipitationUnit,
    pressureUnit: PressureUnit,
    freezingLevelUnit: FreezingLevelUnit,
    waveUnit: WaveHeightUnit,
    isSelected: Boolean = false,
    isFirstOfDay: Boolean = false,
    comparisonSources: List<org.forescoop.ventus.data.model.ForecastModel> = emptyList(),
    columnWidth: Dp = GridColumnWidth,
    onSelect: () -> Unit = {}
) {
    val forecast = spotForecast.forecast ?: return
    val date = when (gridHour) {
        is GridHour.Forecast -> spotForecast.forecastDate(gridHour.hour)
        is GridHour.SunEvent -> gridHour.date
    }
    val hourLabel = ForecastDateFormatter.formatHour(LocalContext.current, date, spotForecast.tz)
    
    val hasWaveData = forecast.waveHeight("0") != null

    val agreement = remember(spotForecast, gridHour) {
        if (gridHour is GridHour.Forecast) {
            spotForecast.forecasts.precipitationAgreement(gridHour.hour)
        } else null
    }

    val separatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    CompositionLocalProvider(LocalGridColumnSelected provides isSelected) {
    val accent = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val a11yHour = (gridHour as? GridHour.Forecast)?.hour
    val columnDescription = a11yHour?.let { h ->
        context.getString(
            R.string.grid_column_a11y,
            hourLabel,
            forecast.windSpeed(h)?.let { "${Knots(it).value(windUnit).toInt()} ${windUnit.label}" } ?: "--",
            forecast.windGustsKnots(h)?.let { "${Knots(it).value(windUnit).toInt()} ${windUnit.label}" } ?: "--",
            (forecast.temperature(h) ?: forecast.temperatureReal(h))?.let { "${Temperature(it).value(tempUnit).toInt()}${tempUnit.label}" } ?: "--"
        )
    }
    val openLabel = stringResource(if (isSelected) R.string.grid_open_in_dashboard else R.string.grid_select_hour)
    Column(
        modifier = Modifier
            .width(columnWidth)
            .drawWithSeparator(isFirstOfDay, separatorColor)
            .drawWithContent {
                drawContent()
                if (isSelected) {
                    drawRect(accent.copy(alpha = 0.10f))
                    drawRect(accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                }
            }
            .then(
                if (columnDescription != null) Modifier
                    .clickable(onClickLabel = openLabel, role = androidx.compose.ui.semantics.Role.Button, onClick = onSelect)
                    .semantics(mergeDescendants = true) {
                        contentDescription = columnDescription
                        selected = isSelected
                    }
                else Modifier.clickable(onClick = onSelect)
            )
    ) {
        val symbols = mutableListOf<String>()
        when (gridHour) {
            is GridHour.SunEvent -> symbols.add(gridHour.symbolName)
            is GridHour.Forecast -> {
                symbols.addAll(spotForecast.weatherSymbolNames(gridHour.hour))
            }
        }
        
        GridHeaderCell(
            hour = hourLabel,
            symbols = symbols.take(3),
            precipitationAgreement = agreement,
            isSelected = isSelected,
            onClick = onSelect
        )
        
        // Wind speed
        val rawWind = when(gridHour) {
            is GridHour.Forecast -> forecast.windSpeed(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.windSpeed(gridHour.previousHour)
                val b = forecast.windSpeed(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(
            text = rawWind?.let { Knots(it).value(windUnit).toInt().toString() } ?: "--",
            backgroundColor = rawWind?.let { WeatherColorScale.windColor(it) } ?: Color.Transparent
        )
        SourceCells(comparisonSources, gridHour, spotForecast) { model, h -> model.windSpeed(h)?.let { Knots(it).value(windUnit).toInt().toString() } }
        
        // Wind gusts
        val rawGust = when(gridHour) {
            is GridHour.Forecast -> forecast.windGustsKnots(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.windGustsKnots(gridHour.previousHour)
                val b = forecast.windGustsKnots(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(
            text = rawGust?.let { Knots(it).value(windUnit).toInt().toString() } ?: "--",
            backgroundColor = rawGust?.let { WeatherColorScale.gustColor(it) } ?: Color.Transparent
        )
        SourceCells(comparisonSources, gridHour, spotForecast) { model, h -> model.windGustsKnots(h)?.let { Knots(it).value(windUnit).toInt().toString() } }
        
        // Wind direction
        val dirDegrees = when(gridHour) {
            is GridHour.Forecast -> forecast.windDirection(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.windDirection(gridHour.previousHour)
                val b = forecast.windDirection(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(
            text = dirDegrees?.let { 
                // Convert wind direction (from) to travel direction (to) by adding 180 as in iOS
                val travel = (it + 180.0) % 360.0
                val arrows = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
                arrows[( ((travel + 22.5) / 45.0).toInt() % 8 )]
            } ?: "--",
            isDirection = true
        )
        
        // Temperature
        val rawTemp = when(gridHour) {
            is GridHour.Forecast -> forecast.temperature(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.temperature(gridHour.previousHour)
                val b = forecast.temperature(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(
            text = rawTemp?.let { Temperature(it).value(tempUnit).toInt().toString() } ?: "--",
            backgroundColor = rawTemp?.let { WeatherColorScale.temperatureColor(it) } ?: Color.Transparent
        )
        SourceCells(comparisonSources, gridHour, spotForecast) { model, h -> model.temperature(h)?.let { Temperature(it).value(tempUnit).toInt().toString() } }

        // Real Temperature
        val rawTempReal = when(gridHour) {
            is GridHour.Forecast -> forecast.temperatureReal(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.temperatureReal(gridHour.previousHour)
                val b = forecast.temperatureReal(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(
            text = rawTempReal?.let { Temperature(it).value(tempUnit).toInt().toString() } ?: "--",
            backgroundColor = rawTempReal?.let { WeatherColorScale.temperatureColor(it) } ?: Color.Transparent
        )

        // Wind Chill
        val rawChill = when(gridHour) {
            is GridHour.Forecast -> forecast.windChill(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.windChill(gridHour.previousHour)
                val b = forecast.windChill(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(
            text = rawChill?.let { Temperature(it).value(tempUnit).toInt().toString() } ?: "--",
            backgroundColor = rawChill?.let { WeatherColorScale.temperatureColor(it) } ?: Color.Transparent
        )

        // Freezing Level
        val rawFreezing = when(gridHour) {
            is GridHour.Forecast -> forecast.freezingLevelHeightInMeters(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.freezingLevelHeightInMeters(gridHour.previousHour)
                val b = forecast.freezingLevelHeightInMeters(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(text = rawFreezing?.let { FreezingLevel(it).value(freezingLevelUnit).toInt().toString() } ?: "--")

        // Cloud cover
        val cloud = when(gridHour) {
            is GridHour.Forecast -> forecast.cloudCoverTotal(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.cloudCoverTotal(gridHour.previousHour) ?: 0
                val b = forecast.cloudCoverTotal(gridHour.nextHour) ?: 0
                (a + b) / 2
            }
        }
        DataCell(
            text = cloud?.toString() ?: "--",
            backgroundColor = cloud?.let { WeatherColorScale.cloudColor(it) } ?: Color.Transparent
        )
        
        // Precipitation
        val rawPrecip = when(gridHour) {
            is GridHour.Forecast -> forecast.precipitation(gridHour.hour) ?: forecast.precipitation1(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.precipitation(gridHour.previousHour) ?: forecast.precipitation1(gridHour.previousHour) ?: 0.0
                val b = forecast.precipitation(gridHour.nextHour) ?: forecast.precipitation1(gridHour.nextHour) ?: 0.0
                (a + b) / 2.0
            }
        }
        DataCell(
            text = rawPrecip?.let { Precipitation(it).value(precipUnit).let { v -> if (v < 1 && v > 0) String.format(Locale.getDefault(), "%.1f", v) else v.toInt().toString() } } ?: "--",
            backgroundColor = rawPrecip?.let { WeatherColorScale.precipitationColor(it) } ?: Color.Transparent,
            textColor = if (rawPrecip != null && rawPrecip > 0 && (rawTempReal ?: 0.0) <= 0) Color.Blue else Color.Unspecified
        )

        // Pressure
        val rawPressure = when(gridHour) {
            is GridHour.Forecast -> forecast.seaLevelPressure(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.seaLevelPressure(gridHour.previousHour)
                val b = forecast.seaLevelPressure(gridHour.nextHour)
                if (a != null && b != null) (a + b) / 2.0 else a ?: b
            }
        }
        DataCell(text = rawPressure?.let { AtmosphericPressure(it).value(pressureUnit).toInt().toString() } ?: "--")

        // Humidity
        val rawHum = when(gridHour) {
            is GridHour.Forecast -> forecast.relativeHumidity(gridHour.hour)
            is GridHour.SunEvent -> {
                val a = forecast.relativeHumidity(gridHour.previousHour) ?: 0
                val b = forecast.relativeHumidity(gridHour.nextHour) ?: 0
                (a + b) / 2
            }
        }
        DataCell(text = rawHum?.toString() ?: "--")

        if (hasWaveData) {
            // Wave Height
            val rawWaveH = when(gridHour) {
                is GridHour.Forecast -> forecast.waveHeight(gridHour.hour)
                is GridHour.SunEvent -> {
                    val a = forecast.waveHeight(gridHour.previousHour)
                    val b = forecast.waveHeight(gridHour.nextHour)
                    if (a != null && b != null) (a + b) / 2.0 else a ?: b
                }
            }
            DataCell(text = rawWaveH?.let { WaveHeight(it).value(waveUnit).let { v -> String.format(Locale.getDefault(), "%.1f", v) } } ?: "--")

            // Wave Period
            val rawWaveP = when(gridHour) {
                is GridHour.Forecast -> forecast.wavePeriod(gridHour.hour)
                is GridHour.SunEvent -> {
                    val a = forecast.wavePeriod(gridHour.previousHour)
                    val b = forecast.wavePeriod(gridHour.nextHour)
                    if (a != null && b != null) (a + b) / 2.0 else a ?: b
                }
            }
            DataCell(text = rawWaveP?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--")

            // Wave Direction
            val rawWaveD = when(gridHour) {
                is GridHour.Forecast -> forecast.waveDirection(gridHour.hour)
                is GridHour.SunEvent -> {
                    val a = forecast.waveDirection(gridHour.previousHour)
                    val b = forecast.waveDirection(gridHour.nextHour)
                    if (a != null && b != null) (a + b) / 2.0 else a ?: b
                }
            }
            DataCell(text = rawWaveD?.let { 
                val travel = (it + 180.0) % 360.0
                val arrows = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
                arrows[( ((travel + 22.5) / 45.0).toInt() % 8 )]
            } ?: "--")
        }
    }
    }
}

private fun Modifier.drawWithSeparator(enabled: Boolean, color: Color): Modifier =
    if (!enabled) this else drawWithContent {
        drawContent()
        drawLine(color, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
    }

@Composable
fun GridHeaderCell(
    hour: String,
    symbols: List<String> = emptyList(),
    precipitationAgreement: ForecastPrecipitationAgreement? = null,
    isSelected: Boolean = false,
    onClick: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .height(85.dp - GridDayBandHeight)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .semantics { selected = isSelected }
            .clickable(onClick = onClick)
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 2.dp)
        ) {
            Text(
                text = hour,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else accent,
                maxLines = 1,
                modifier = Modifier
                    .background(if (isSelected) accent else Color.Transparent, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 1.dp)
            )

            Spacer(modifier = Modifier.height(2.dp))

            if (precipitationAgreement != null && precipitationAgreement.percentage > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${precipitationAgreement.percentage}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Cyan
                    )
                    Icon(
                        imageVector = Icons.Outlined.WaterDrop,
                        contentDescription = null,
                        modifier = Modifier.size(9.dp),
                        tint = Color.Cyan
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.height(24.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                symbols.forEach { symbol ->
                    when (symbol) {
                        "sunrise", "sunset", "moonrise", "moonset",
                        "moonphase.new.moon", "moonphase.waxing.crescent", "moonphase.first.quarter",
                        "moonphase.waxing.gibbous", "moonphase.full.moon", "moonphase.waning.gibbous",
                        "moonphase.last.quarter", "moonphase.waning.crescent" -> {
                            val iconId = when(symbol) {
                                "sunrise" -> R.drawable.ic_sunrise
                                "sunset" -> R.drawable.ic_sunset
                                "moonrise" -> R.drawable.ic_moonrise
                                "moonset" -> R.drawable.ic_moonset
                                "moonphase.new.moon" -> R.drawable.ic_moon_new
                                "moonphase.waxing.crescent" -> R.drawable.ic_moon_waxing_crescent
                                "moonphase.first.quarter" -> R.drawable.ic_moon_first_quarter
                                "moonphase.waxing.gibbous" -> R.drawable.ic_moon_waxing_gibbous
                                "moonphase.full.moon" -> R.drawable.ic_moon_full
                                "moonphase.waning.gibbous" -> R.drawable.ic_moon_waning_gibbous
                                "moonphase.last.quarter" -> R.drawable.ic_moon_last_quarter
                                "moonphase.waning.crescent" -> R.drawable.ic_moon_waning_crescent
                                else -> R.drawable.ic_moonrise
                            }
                            Icon(
                                painter = painterResource(id = iconId),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (symbol.startsWith("moon")) Color(0xFF3F51B5) else MaterialTheme.colorScheme.primary
                            )
                        }
                        else -> {
                            val icon = conditionImageVector(symbol)
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(5.dp)
                    .background(if (isSelected) accent else Color.Transparent, CircleShape)
            )
        }
    }
}

@Composable
fun DataCell(
    text: String,
    isHeader: Boolean = false,
    isDirection: Boolean = false,
    backgroundColor: Color = Color.Transparent,
    textColor: Color = Color.Unspecified
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .fillMaxWidth()
            .background(if (isHeader) MaterialTheme.colorScheme.secondaryContainer else backgroundColor)
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = if (isDirection) 14.sp else if (isHeader) 12.sp else 11.sp,
            fontWeight = if (isHeader || isDirection || LocalGridColumnSelected.current) FontWeight.Bold else FontWeight.Normal,
            color = if (isHeader) MaterialTheme.colorScheme.onSecondaryContainer else textColor
        )
    }
}

@Composable
private fun SourceCells(
    sources: List<org.forescoop.ventus.data.model.ForecastModel>,
    gridHour: GridHour,
    spotForecast: SpotForecast,
    value: (org.forescoop.ventus.data.model.Forecast, String) -> String?
) {
    if (sources.isEmpty()) return
    val hour = when (gridHour) {
        is GridHour.Forecast -> gridHour.hour
        is GridHour.SunEvent -> gridHour.previousHour
    }
    val baseStamp = spotForecast.forecast?.initStamp ?: 0L
    sources.forEach { source ->
        val forecast = source.info
        val aligned = forecast?.let { source.alignedHour(hour, baseStamp) }
        val text = if (forecast != null && aligned != null) value(forecast, aligned) else null
        Box(
            modifier = Modifier
                .height(GridSourceRowHeight)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text ?: "--", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
fun GridSourceLabels(sources: List<org.forescoop.ventus.data.model.ForecastModel>, isExpanded: Boolean) {
    sources.forEach { source ->
        val name = source.info?.modelName ?: source.model.orEmpty()
        Box(
            modifier = Modifier
                .height(GridSourceRowHeight)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 4.dp),
            contentAlignment = if (isExpanded) Alignment.CenterStart else Alignment.Center
        ) {
            Text(
                if (isExpanded) name else name.take(4),
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

private val GridSourceRowHeight = 20.dp

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GridModelBar(
    models: List<org.forescoop.ventus.data.model.ForecastModel>,
    selectedIds: Set<String>,
    isComparing: Boolean,
    canCompare: Boolean,
    onSelectionChange: (Set<String>) -> Unit,
    onToggleCompare: () -> Unit
) {
    if (models.size < 2) return
    val allIds = models.mapNotNull { it.model }.toSet()
    val effective = if (selectedIds.isEmpty()) allIds else selectedIds.intersect(allIds).ifEmpty { allIds }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (canCompare) {
            androidx.compose.material3.FilterChip(
                selected = isComparing,
                onClick = onToggleCompare,
                label = { Text(stringResource(R.string.compare_models)) },
                leadingIcon = { Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }
        models.forEach { model ->
            val id = model.model ?: return@forEach
            val isOn = id in effective
            androidx.compose.material3.FilterChip(
                selected = isOn,
                onClick = {
                    val next = if (isOn) effective - id else effective + id
                    if (next.isNotEmpty()) onSelectionChange(next)
                },
                label = { Text(model.info?.modelName ?: id, maxLines = 1) }
            )
        }
        if (effective != allIds) {
            androidx.compose.material3.TextButton(onClick = { onSelectionChange(allIds) }) {
                Text(stringResource(R.string.models_reset_defaults))
            }
        }
    }
}
