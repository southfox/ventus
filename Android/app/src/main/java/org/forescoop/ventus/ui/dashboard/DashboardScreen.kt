package org.forescoop.ventus.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.input.pointer.pointerInput
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.data.model.*
import org.forescoop.ventus.data.model.precipitationAgreement
import org.forescoop.ventus.domain.repository.WindguruRepository
import org.forescoop.ventus.ui.common.*
import org.forescoop.ventus.util.LocationTracker
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun rememberDashboardViewModel(): DashboardViewModel {
    val application = LocalContext.current.applicationContext as VentusApplication
    return viewModel(factory = LambdaViewModelFactory {
        DashboardViewModel(
            application, 
            application.analytics, 
            WindguruRepository(application.windguruService),
            LocationTracker(application)
        )
    })
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = rememberDashboardViewModel(),
    onNavigateToDashboard: () -> Unit,
    onNavigateToGrid: () -> Unit,
    onNavigateToGraph: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val gridHourStep by viewModel.gridHourStep.collectAsState()
    val lastUpdatedAt by viewModel.lastUpdatedAt.collectAsState()
    val locationPermissionState = rememberPermissionState(
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    )

    Surface(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (val state = uiState) {
            is DashboardUiState.Loading -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.loading_forecast),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is DashboardUiState.Success -> {
                Box(modifier = Modifier
                    .fillMaxSize()
                    .forecastAccessibilityContainer(
                        label = ForecastAccessibility.summary(LocalContext.current, state.spotForecast, state.selectedHour),
                        hint = "",
                        identifier = "dashboard_root"
                    )
                ) {
                    AnimatedWeatherBackground(forecast = state.spotForecast, hour = state.selectedHour)
                    val dashboardScroll = rememberScrollState()
                    val locationTitleThreshold = with(LocalDensity.current) { 420.dp.toPx() }
                    val showsLocationTitle by remember {
                        derivedStateOf { dashboardScroll.value > locationTitleThreshold }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 1100.dp)
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .verticalScroll(dashboardScroll)
                    ) {
                        VentusTopBar(
                            currentRoute = "dashboard",
                            onNavigateToDashboard = onNavigateToDashboard,
                            onNavigateToGrid = onNavigateToGrid,
                            onNavigateToGraph = onNavigateToGraph,
                            onNavigateToSettings = onNavigateToSettings,
                            onNavigateToSearch = onNavigateToSearch,
                            onNavigateToLogin = onNavigateToLogin,
                            onNavigateToProfile = onNavigateToProfile,
                            onLogout = { viewModel.logout() },
                            onToggleFavorite = { viewModel.toggleFavorite() },
                            onCurrentLocationClick = {
                                if (locationPermissionState.status.isGranted) {
                                    viewModel.loadForecastForCurrentLocation()
                                } else {
                                    locationPermissionState.launchPermissionRequest()
                                }
                            },
                            isFavorite = state.isFavorite,
                            isAuthenticated = state.isAuthenticated
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.retry() }) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.refresh_forecast)
                                )
                            }
                        }

                        // Status banner
                        if (state.isRefreshing) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.updating_forecast),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = { viewModel.cancelForecastLoad() },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.stop),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        } else if (state.refreshError != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.WifiOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = state.refreshError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2
                                    )
                                    IconButton(
                                        onClick = { viewModel.dismissRefreshError() },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.dismiss),
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        } else {
                            lastUpdatedAt?.let { updated ->
                                val context = LocalContext.current
                                val time = android.text.format.DateFormat.getTimeFormat(context).format(Date(updated))
                                Row(
                                    modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.forecast_updated_at, time),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }

                        if (state.spotForecast.forecast == null || state.spotForecast.availableForecastHours.isEmpty()) {
                            ForecastUnavailable(onRetry = viewModel::retry, onSearch = onNavigateToSearch)
                        } else {
                            ForecastHourSelector(
                                forecast = state.spotForecast,
                                selectedHour = state.selectedHour,
                                step = gridHourStep,
                                onHourSelected = { viewModel.selectHour(it) }
                            )

                            ForecastDaylightSummary(forecast = state.spotForecast, selectedHour = state.selectedHour)

                            val wideLayout = LocalConfiguration.current.screenWidthDp >= 700
                            if (wideLayout) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        DashboardContent(
                                            spotForecast = state.spotForecast,
                                            selectedHour = state.selectedHour,
                                            tempUnit = state.tempUnit,
                                            onNavigateToSearch = onNavigateToSearch,
                                            onSelectModel = { viewModel.selectModel(it) },
                                            onNextHour = { viewModel.nextHour() },
                                            onPreviousHour = { viewModel.previousHour() },
                                            onSelectTempUnit = viewModel::setTempUnit
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        WindDetailsSection(
                                            state.spotForecast, state.selectedHour, state.windUnit, state.tempUnit,
                                            viewModel::setWindUnit, viewModel::setTempUnit
                                        )
                                        WeatherDetailsSection(
                                            state.spotForecast, state.selectedHour, state.precipitationUnit,
                                            state.pressureUnit, state.freezingLevelUnit, state.waveHeightUnit,
                                            viewModel::setPrecipUnit, viewModel::setPressureUnit,
                                            viewModel::setFreezingLevelUnit, viewModel::setWaveUnit
                                        )
                                    }
                                }
                            } else {
                                DashboardContent(
                                    spotForecast = state.spotForecast,
                                    selectedHour = state.selectedHour,
                                    tempUnit = state.tempUnit,
                                    onNavigateToSearch = onNavigateToSearch,
                                    onSelectModel = { viewModel.selectModel(it) },
                                    onNextHour = { viewModel.nextHour() },
                                    onPreviousHour = { viewModel.previousHour() },
                                    onSelectTempUnit = viewModel::setTempUnit
                                )

                                WindDetailsSection(
                                    spotForecast = state.spotForecast,
                                    selectedHour = state.selectedHour,
                                    windUnit = state.windUnit,
                                    tempUnit = state.tempUnit,
                                    onSelectWindUnit = viewModel::setWindUnit,
                                    onSelectTempUnit = viewModel::setTempUnit
                                )

                                WeatherDetailsSection(
                                    spotForecast = state.spotForecast,
                                    selectedHour = state.selectedHour,
                                    precipUnit = state.precipitationUnit,
                                    pressureUnit = state.pressureUnit,
                                    freezingLevelUnit = state.freezingLevelUnit,
                                    waveUnit = state.waveHeightUnit,
                                    onSelectPrecipUnit = viewModel::setPrecipUnit,
                                    onSelectPressureUnit = viewModel::setPressureUnit,
                                    onSelectFreezingLevelUnit = viewModel::setFreezingLevelUnit,
                                    onSelectWaveUnit = viewModel::setWaveUnit
                                )
                            }
                            SummarySection(state.summary)
                        }
                    }
                    AnimatedVisibility(
                        visible = showsLocationTitle,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding(),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = state.spotForecast.locationDisplayName(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToSearch() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
            is DashboardUiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ForecastUnavailable(message = state.message, onRetry = viewModel::retry, onSearch = onNavigateToSearch)
                }
            }
        }
    }
}

@Composable
internal fun ForecastUnavailable(message: String? = null, onRetry: () -> Unit, onSearch: () -> Unit) {
    if (message != null) {
        ForecastOfflineView(onRetry = onRetry, onSearch = onSearch, errorMessage = message)
    } else {
        ForecastEmptyView(onRetry = onRetry, onSearch = onSearch, message = message)
    }
}

@Composable
fun DashboardContent(
    spotForecast: SpotForecast,
    selectedHour: String?,
    tempUnit: TemperatureUnit,
    onNavigateToSearch: () -> Unit,
    onSelectModel: (String) -> Unit,
    onNextHour: () -> Unit,
    onPreviousHour: () -> Unit,
    onSelectTempUnit: (TemperatureUnit) -> Unit
) {
    val forecast = spotForecast.forecast
    val hour = selectedHour ?: spotForecast.currentForecastHour
    val condition = remember(spotForecast, hour) { WeatherBackgroundCondition(spotForecast, hour) }
    val contentColor = if (condition.isNight) Color.White else MaterialTheme.colorScheme.onBackground
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .padding(top = 10.dp, bottom = 24.dp)
            .pointerInput(onPreviousHour, onNextHour) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, amount -> totalDrag += amount },
                    onDragEnd = {
                        if (totalDrag > 80.dp.toPx()) onPreviousHour()
                        else if (totalDrag < -80.dp.toPx()) onNextHour()
                    }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Location Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .clickable { onNavigateToSearch() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Place,
                contentDescription = stringResource(R.string.choose_location),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = spotForecast.locationDisplayName(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
        if (spotForecast.isCoordinateLocation) {
            Text(
                text = spotForecast.coordinateSummary,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.75f)
            )
        }

        // Model Summary
        val availableModels = spotForecast.forecasts.filter { it.model != null && it.info != null }
        var modelMenuExpanded by remember { mutableStateOf(false) }
        val mixCount = spotForecast.forecasts.count { it.model != MIX_MODEL_ID && it.info != null }
        val mixTitle = stringResource(R.string.forecast_models_count, mixCount)
        val modelTitle = if (spotForecast.forecastModel?.model == MIX_MODEL_ID) mixTitle
            else forecast?.modelName ?: spotForecast.forecastModel?.model ?: stringResource(R.string.forecast_model)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (availableModels.size > 1) Modifier.clickable { modelMenuExpanded = true } else Modifier
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Memory,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = contentColor.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = modelTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = contentColor.copy(alpha = 0.85f)
                    )
                    if (availableModels.size > 1) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDropDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = contentColor.copy(alpha = 0.8f)
                        )
                    }
                }
                DropdownMenu(expanded = modelMenuExpanded, onDismissRequest = { modelMenuExpanded = false }) {
                    availableModels.forEach { source ->
                        DropdownMenuItem(
                            text = { Text(if (source.model == MIX_MODEL_ID) mixTitle else source.info?.modelName ?: source.model.orEmpty()) },
                            onClick = {
                                modelMenuExpanded = false
                                source.model?.let(onSelectModel)
                            }
                        )
                    }
                }
            }
            IconButton(
                onClick = { uriHandler.openUri("https://www.windguru.cz/help.php?sec=models") },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.about_models),
                    modifier = Modifier.size(15.dp),
                    tint = contentColor.copy(alpha = 0.7f)
                )
            }
        }

        // Cadence
        forecast?.let {
            Text(
                text = if (it.stepIntervalHours == 1) stringResource(R.string.forecast_hourly)
                    else pluralStringResource(R.plurals.forecast_every_hours, it.stepIntervalHours, it.stepIntervalHours),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.75f)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        // Weather Icon
        val icon = conditionImageVector(spotForecast.weatherSymbolName(hour))
        Box(contentAlignment = Alignment.BottomEnd) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(42.dp), tint = contentColor)
            if (spotForecast.weatherSymbolNames(hour).drop(1).contains("wind")) {
                Icon(
                    imageVector = Icons.Outlined.Air,
                    contentDescription = stringResource(R.string.condition_windy),
                    modifier = Modifier.size(18.dp).offset(x = 8.dp, y = 4.dp),
                    tint = contentColor
                )
            }
        }

        // Precipitation Agreement
        spotForecast.forecasts.precipitationAgreement(hour)?.let { agreement ->
            if (agreement.percentage > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(Icons.Outlined.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Cyan)
                    Text("${agreement.percentage}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color.Cyan)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        // Temperature with ThermalLabel
        val rawTemp = forecast?.temperature(hour) ?: forecast?.temperatureReal(hour)
        val celsius = rawTemp ?: 0.0
        val tempColor = WeatherColorScale.temperatureColor(celsius)
        val displayTemp = rawTemp?.let { Temperature(it).value(tempUnit).roundToInt() }
        val thermalIcon = when {
            celsius < 0 -> Icons.Outlined.AcUnit
            celsius < 18 -> Icons.Outlined.DeviceThermostat
            else -> Icons.Outlined.WbSunny
        }

        UnitMenu(TemperatureUnit.entries, { it.label }, onSelectTempUnit, selected = tempUnit) { open ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = open)
            ) {
                Icon(
                    imageVector = thermalIcon,
                    contentDescription = null,
                    tint = tempColor,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${displayTemp ?: "—"}${tempUnit.label}",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tempColor
                )
            }
        }

        // Daily Temperature Range
        spotForecast.dailyTemperatureRange(hour)?.let { (low, high) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowDownward,
                        contentDescription = "Daily low",
                        modifier = Modifier.size(14.dp),
                        tint = contentColor.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${Temperature(low).value(tempUnit).roundToInt()}°",
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowUpward,
                        contentDescription = "Daily high",
                        modifier = Modifier.size(14.dp),
                        tint = contentColor.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${Temperature(high).value(tempUnit).roundToInt()}°",
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Real Temperature
        forecast?.temperatureReal(hour)?.let { real ->
            val realTempColor = WeatherColorScale.temperatureColor(real)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Thermostat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = realTempColor
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${stringResource(R.string.real_temperature)}: ${Temperature(real).value(tempUnit).roundToInt()}${tempUnit.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun SummarySection(summary: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.overview),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = parseMarkdown(summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
fun WindDetailsSection(
    spotForecast: SpotForecast, 
    selectedHour: String?, 
    windUnit: WindSpeedUnit, 
    tempUnit: TemperatureUnit,
    onSelectWindUnit: (WindSpeedUnit) -> Unit,
    onSelectTempUnit: (TemperatureUnit) -> Unit
) {
    val forecast = spotForecast.forecast ?: return
    val hour = selectedHour ?: spotForecast.currentForecastHour ?: return
    var showDirectionDegrees by rememberSaveable { mutableStateOf(false) }
    
    DetailCard(title = stringResource(R.string.wind_section)) {
        UnitDetailRow(
            icon = Icons.Outlined.Air,
            label = stringResource(R.string.wind_speed),
            value = formatDashboardWindSpeed(forecast.windSpeed(hour), windUnit),
            options = WindSpeedUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectWindUnit,
            selected = windUnit
        )
        UnitDetailRow(
            icon = Icons.Outlined.WindPower,
            label = stringResource(R.string.wind_gusts),
            value = formatDashboardWindSpeed(forecast.windGustsKnots(hour), windUnit),
            options = WindSpeedUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectWindUnit,
            selected = windUnit
        )
        DetailRow(
            icon = Icons.Outlined.Explore,
            label = stringResource(R.string.wind_direction),
            value = formatWindDirection(forecast.windDirection(hour), showDirectionDegrees),
            onClick = if (forecast.windDirection(hour) != null) ({ showDirectionDegrees = !showDirectionDegrees }) else null
        )
        forecast.windChill(hour)?.let { chill ->
            UnitDetailRow(
                icon = Icons.Outlined.AcUnit,
                label = stringResource(R.string.wind_chill),
                value = "${Temperature(chill).value(tempUnit).roundToInt()}${tempUnit.label}",
                options = TemperatureUnit.entries,
                unitLabel = { it.label },
                onSelect = onSelectTempUnit,
                selected = tempUnit
            )
        }
    }
}

@Composable
fun WeatherDetailsSection(
    spotForecast: SpotForecast, 
    selectedHour: String?,
    precipUnit: PrecipitationUnit,
    pressureUnit: PressureUnit,
    freezingLevelUnit: FreezingLevelUnit,
    waveUnit: WaveHeightUnit,
    onSelectPrecipUnit: (PrecipitationUnit) -> Unit,
    onSelectPressureUnit: (PressureUnit) -> Unit,
    onSelectFreezingLevelUnit: (FreezingLevelUnit) -> Unit,
    onSelectWaveUnit: (WaveHeightUnit) -> Unit
) {
    val forecast = spotForecast.forecast ?: return
    val hour = selectedHour ?: spotForecast.currentForecastHour ?: return
    val hasWaveData = forecast.waveHeight(hour) != null
    var showCloudBreakdown by rememberSaveable { mutableStateOf(false) }
    val hasCloudLayers = forecast.cloudCoverHigh(hour) != null || forecast.cloudCoverMid(hour) != null || forecast.cloudCoverLow(hour) != null

    DetailCard(title = stringResource(R.string.weather_section)) {
        DetailRow(
            icon = Icons.Outlined.Cloud,
            label = stringResource(R.string.cloud_cover),
            value = forecast.cloudCoverTotal(hour)?.let { "$it%" } ?: "—",
            onClick = if (hasCloudLayers) ({ showCloudBreakdown = !showCloudBreakdown }) else null
        )
        if (showCloudBreakdown && hasCloudLayers) {
            forecast.cloudCoverHigh(hour)?.let { high ->
                DetailRow(
                    icon = Icons.Outlined.Cloud,
                    label = "  " + stringResource(R.string.cloud_high),
                    value = "$high%"
                )
            }
            forecast.cloudCoverMid(hour)?.let { mid ->
                DetailRow(
                    icon = Icons.Outlined.Cloud,
                    label = "  " + stringResource(R.string.cloud_mid),
                    value = "$mid%"
                )
            }
            forecast.cloudCoverLow(hour)?.let { low ->
                DetailRow(
                    icon = Icons.Outlined.Cloud,
                    label = "  " + stringResource(R.string.cloud_low),
                    value = "$low%"
                )
            }
        }
        DetailRow(
            icon = Icons.Outlined.WaterDrop,
            label = stringResource(R.string.humidity),
            value = forecast.relativeHumidity(hour)?.let { "$it%" } ?: "—"
        )
        UnitDetailRow(
            icon = Icons.Outlined.Compress,
            label = stringResource(R.string.pressure),
            value = forecast.seaLevelPressure(hour)?.let { "${AtmosphericPressure(it).value(pressureUnit).toInt()} ${pressureUnit.label}" } ?: "—",
            options = PressureUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectPressureUnit,
            selected = pressureUnit
        )
        val precip = forecast.precipitation(hour) ?: forecast.precipitation1(hour)
        val precipVal = precip?.let { Precipitation(it).value(precipUnit) }
        val precipText = precipVal?.let { if (it < 1 && it > 0) String.format(Locale.getDefault(), "%.1f", it) else it.toInt().toString() }
        
        UnitDetailRow(
            icon = Icons.Outlined.BeachAccess,
            label = stringResource(R.string.precipitation),
            value = precipText?.let { "$it ${precipUnit.label}" } ?: "—",
            options = PrecipitationUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectPrecipUnit,
            selected = precipUnit
        )
        UnitDetailRow(
            icon = Icons.Outlined.Landscape,
            label = stringResource(R.string.freezing_level),
            value = forecast.freezingLevelHeightInMeters(hour)?.let { "${FreezingLevel(it).value(freezingLevelUnit).toInt()} ${freezingLevelUnit.label}" } ?: "—",
            options = FreezingLevelUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectFreezingLevelUnit,
            selected = freezingLevelUnit
        )
        
        if (hasWaveData) {
            val waveH = forecast.waveHeight(hour) ?: 0.0
            UnitDetailRow(
                icon = Icons.Outlined.Water,
                label = stringResource(R.string.wave_height),
                value = "${String.format(Locale.getDefault(), "%.1f", WaveHeight(waveH).value(waveUnit))} ${waveUnit.label}",
                options = WaveHeightUnit.entries,
                unitLabel = { it.label },
                onSelect = onSelectWaveUnit,
                selected = waveUnit
            )
            DetailRow(
                icon = Icons.Outlined.Timer,
                label = stringResource(R.string.wave_period),
                value = "${forecast.wavePeriod(hour)?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--"} s"
            )
            DetailRow(
                icon = Icons.Outlined.Explore,
                label = stringResource(R.string.wave_direction),
                value = forecast.waveDirection(hour)?.let { 
                    val travel = (it + 180.0) % 360.0
                    val arrows = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
                    arrows[( ((travel + 22.5) / 45.0).toInt() % 8 )]
                } ?: "--"
            )
        }
    }
}

@Composable
fun DetailCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .semantics { contentDescription = title },
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
internal fun <T> UnitMenu(
    options: List<T>,
    unitLabel: (T) -> String,
    onSelect: (T) -> Unit,
    selected: T? = null,
    content: @Composable (() -> Unit) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val onClickAction: () -> Unit = {
        if (options.size == 2 && selected != null) {
            val alternate = options.firstOrNull { it != selected } ?: options.first()
            onSelect(alternate)
        } else {
            expanded = true
        }
    }

    Box {
        content(onClickAction)
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    modifier = Modifier.semantics { this.selected = isSelected },
                    text = { Text(unitLabel(option)) },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun <T> UnitDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    options: List<T>,
    unitLabel: (T) -> String,
    onSelect: (T) -> Unit,
    selected: T
) {
    UnitMenu(options, unitLabel, onSelect, selected = selected) { open ->
        DetailRow(icon = icon, label = label, value = value, onClick = open)
    }
}

@Composable
fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: $value"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = value, 
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

fun parseMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        val parts = text.split("**")
        parts.forEachIndexed { index, part ->
            if (index % 2 == 1) {
                withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(part)
                }
            } else {
                append(part)
            }
        }
    }
}
