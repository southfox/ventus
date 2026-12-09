package org.forescoop.ventus.ui.forecast

import org.forescoop.ventus.ui.dashboard.OpenMeteoModels
import org.forescoop.ventus.ui.R as UiR
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.*
import java.util.Date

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
            val gridScroll = rememberScrollState()
            Row(modifier = Modifier.fillMaxSize().verticalScroll(gridScroll)) {
                Column(
                    modifier = Modifier.width(labelColumnWidth)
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
                    GridLabel(stringResource(UiR.string.temperature), icon = Icons.Outlined.DeviceThermostat, unit = tempUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleTempUnit() })
                    if (comparing) GridSourceLabels(comparisonSources, isLabelsExpanded)
                    GridLabel(stringResource(R.string.real_temperature), icon = Icons.Outlined.DeviceThermostat, unit = tempUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleTempUnit() })
                    GridLabel(stringResource(R.string.wind_chill), icon = Icons.Outlined.AcUnit, unit = tempUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleTempUnit() })
                    GridLabel(stringResource(R.string.freezing_level), icon = Icons.Outlined.Landscape, unit = freezingLevelUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.toggleFreezingLevelUnit() })
                    GridLabel(stringResource(R.string.cloud_cover), icon = Icons.Outlined.Cloud, unit = "%", isExpanded = isLabelsExpanded)
                    GridLabel(stringResource(R.string.precipitation), icon = Icons.Outlined.BeachAccess, unit = precipUnit.label + "/1h", isExpanded = isLabelsExpanded, onClick = { viewModel.togglePrecipUnit() })
                    if (comparing) GridSourceLabels(comparisonSources, isLabelsExpanded)
                    GridLabel(stringResource(UiR.string.pressure), icon = Icons.Outlined.Compress, unit = pressureUnit.label, isExpanded = isLabelsExpanded, onClick = { viewModel.togglePressureUnit() })
                    GridLabel(stringResource(UiR.string.humidity), icon = Icons.Outlined.WaterDrop, unit = "%", isExpanded = isLabelsExpanded)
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
        val defaultIds = OpenMeteoModels.defaults(allIds)
        if (effective != defaultIds) {
            androidx.compose.material3.TextButton(onClick = { onSelectionChange(defaultIds) }) {
                Text(stringResource(R.string.models_reset_defaults))
            }
        }
    }
}
