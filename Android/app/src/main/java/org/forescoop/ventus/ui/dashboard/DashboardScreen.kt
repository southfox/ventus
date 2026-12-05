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
import androidx.compose.foundation.background
import org.forescoop.ventus.ui.theme.VentusSpacing
import org.forescoop.ventus.ui.theme.VentusShapes
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.border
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
import org.forescoop.ventus.ui.theme.SystemCyan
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
    val availableModels by viewModel.availableModels.collectAsState()
    val selectedModelIds by viewModel.selectedModelIds.collectAsState()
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
                        TextButton(onClick = { viewModel.cancelForecastLoad() }) {
                            Text(stringResource(R.string.stop))
                        }
                    }
                }
            }
            is DashboardUiState.Success -> {
                var showModelPicker by rememberSaveable { mutableStateOf(false) }
                var showModelInfo by rememberSaveable { mutableStateOf(false) }
                var isComparing by rememberSaveable { mutableStateOf(false) }
                val comparisonSources = state.spotForecast.forecasts.filter { it.model != MIX_MODEL_ID && it.info != null }
                if (showModelPicker) {
                    ForecastModelPickerSheet(
                        models = availableModels,
                        selectedIds = selectedModelIds,
                        onDone = {
                            viewModel.setModelSelection(it)
                            showModelPicker = false
                        },
                        onDismiss = { showModelPicker = false }
                    )
                }
                if (showModelInfo) {
                    ForecastModelInfoSheet(
                        models = comparisonSources,
                        shares = viewModel.modelShares(state.spotForecast),
                        onDismiss = { showModelInfo = false }
                    )
                }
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

                        ForecastContextHeader(
                            spotForecast = state.spotForecast,
                            lastUpdatedAt = lastUpdatedAt,
                            onSelectLocation = onNavigateToSearch,
                            onRefresh = { viewModel.retry() }
                        )

                        // Status banner
                        if (state.isRefreshing) {
                            val updatingLabel = stringResource(R.string.forecast_updating_a11y)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .semantics(mergeDescendants = true) { contentDescription = updatingLabel },
                                shape = VentusShapes.small,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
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
                                        style = MaterialTheme.typography.bodyMedium,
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
                            val errorLabel = stringResource(R.string.forecast_update_unavailable_a11y, state.refreshError)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .semantics(mergeDescendants = true) { contentDescription = errorLabel },
                                shape = VentusShapes.small,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.WifiOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = state.refreshError,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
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
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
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

                            val windowWidth = LocalConfiguration.current.screenWidthDp
                            val wideLayout = windowWidth >= 600
                            val compactLayout = windowWidth < 360
                            if (wideLayout) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(if (windowWidth >= 840) 24.dp else 8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        DashboardContent(
                                            spotForecast = state.spotForecast,
                                            selectedHour = state.selectedHour,
                                            tempUnit = state.tempUnit,
                                            onNavigateToSearch = onNavigateToSearch,
                                            onOpenModelPicker = { showModelPicker = true },
                                            onOpenModelInfo = { showModelInfo = true },
                                            isComparing = isComparing,
                                            onToggleCompare = { isComparing = !isComparing },
                                            isCompact = compactLayout,
                                            onNextHour = { viewModel.nextHour() },
                                            onPreviousHour = { viewModel.previousHour() },
                                            onSelectTempUnit = viewModel::setTempUnit
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        ForecastDetailCard {
                                        WindDetailsSection(
                                            state.spotForecast, state.selectedHour, state.windUnit, state.tempUnit,
                                            viewModel::setWindUnit, viewModel::setTempUnit,
                                            comparisonSources = if (isComparing) comparisonSources else emptyList()
                                        )
                                        WeatherDetailsSection(
                                            state.spotForecast, state.selectedHour, state.precipitationUnit,
                                            state.pressureUnit, state.freezingLevelUnit, state.waveHeightUnit,
                                            viewModel::setPrecipUnit, viewModel::setPressureUnit,
                                            viewModel::setFreezingLevelUnit, viewModel::setWaveUnit,
                                            comparisonSources = if (isComparing) comparisonSources else emptyList()
                                        )
                                        }
                                    }
                                }
                            } else {
                                DashboardContent(
                                    spotForecast = state.spotForecast,
                                    selectedHour = state.selectedHour,
                                    tempUnit = state.tempUnit,
                                    onNavigateToSearch = onNavigateToSearch,
                                    onOpenModelPicker = { showModelPicker = true },
                                    onOpenModelInfo = { showModelInfo = true },
                                    isComparing = isComparing,
                                    onToggleCompare = { isComparing = !isComparing },
                                    isCompact = compactLayout,
                                    onNextHour = { viewModel.nextHour() },
                                    onPreviousHour = { viewModel.previousHour() },
                                    onSelectTempUnit = viewModel::setTempUnit
                                )

                                ForecastDetailCard {
                                WindDetailsSection(
                                    spotForecast = state.spotForecast,
                                    selectedHour = state.selectedHour,
                                    windUnit = state.windUnit,
                                    tempUnit = state.tempUnit,
                                    onSelectWindUnit = viewModel::setWindUnit,
                                    onSelectTempUnit = viewModel::setTempUnit,
                                    comparisonSources = if (isComparing) comparisonSources else emptyList()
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
                                    onSelectWaveUnit = viewModel::setWaveUnit,
                                    comparisonSources = if (isComparing) comparisonSources else emptyList()
                                )
                                }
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
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.choose_location)) { onNavigateToSearch() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
            is DashboardUiState.Empty -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ForecastUnavailable(onRetry = viewModel::retry, onSearch = onNavigateToSearch)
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
        val networkMessage = "${stringResource(R.string.cant_reach_windguru)}. ${stringResource(R.string.check_connection_try_again)}"
        ForecastOfflineView(onRetry = onRetry, onSearch = onSearch, errorMessage = message.takeIf { it != networkMessage })
    } else {
        ForecastEmptyView(onRetry = onRetry, onSearch = onSearch, message = message)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DashboardContent(
    spotForecast: SpotForecast,
    selectedHour: String?,
    tempUnit: TemperatureUnit,
    onNavigateToSearch: () -> Unit,
    onNextHour: () -> Unit,
    onPreviousHour: () -> Unit,
    onSelectTempUnit: (TemperatureUnit) -> Unit,
    onOpenModelPicker: () -> Unit = {},
    onOpenModelInfo: () -> Unit = {},
    isComparing: Boolean = false,
    onToggleCompare: () -> Unit = {},
    isCompact: Boolean = false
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
        val comparisonSources = spotForecast.forecasts.filter { it.model != MIX_MODEL_ID && it.info != null }
        val baseStamp = forecast?.initStamp ?: 0L
        val mixTitle = stringResource(R.string.forecast_models_count, comparisonSources.size)
        val modelTitle = if (spotForecast.forecastModel?.model == MIX_MODEL_ID) mixTitle
            else forecast?.modelName ?: spotForecast.forecastModel?.model ?: stringResource(R.string.forecast_model)
        FlowRow(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpenModelPicker)
                    .padding(vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Memory,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = modelTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onOpenModelInfo, modifier = Modifier.align(Alignment.CenterVertically)) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.models_about),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (comparisonSources.size > 1) {
                IconButton(onClick = onToggleCompare, modifier = Modifier.align(Alignment.CenterVertically).semantics { selected = isComparing }) {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = stringResource(R.string.compare_models),
                        modifier = Modifier.size(18.dp),
                        tint = if (isComparing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
            forecast?.let {
                val stepCount = spotForecast.availableForecastHours.size
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterVertically)) {
                    Text(
                        text = "|",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Text(
                        text = when {
                            stepCount <= 1 -> stringResource(R.string.forecast_single_time)
                            it.stepIntervalHours == 1 -> stringResource(R.string.forecast_hourly)
                            else -> pluralStringResource(R.plurals.forecast_every_hours, it.stepIntervalHours, it.stepIntervalHours)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        val rawTemp = forecast?.temperature(hour) ?: forecast?.temperatureReal(hour)
        val celsius = rawTemp ?: 0.0
        val displayTemp = rawTemp?.let { Temperature(it).value(tempUnit).roundToInt() }
        val accent = MaterialTheme.colorScheme.primary
        val secondary = MaterialTheme.colorScheme.onSurfaceVariant

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Icon(
                    imageVector = conditionImageVector(spotForecast.weatherSymbolName(hour)),
                    contentDescription = null,
                    modifier = Modifier.size(if (isCompact) 36.dp else 48.dp),
                    tint = contentColor
                )
                if (spotForecast.weatherSymbolNames(hour).drop(1).contains("wind")) {
                    Icon(
                        imageVector = Icons.Outlined.Air,
                        contentDescription = stringResource(R.string.condition_windy),
                        modifier = Modifier.size(18.dp).offset(x = 8.dp, y = 4.dp),
                        tint = contentColor
                    )
                }
            }
            HeroSeparator(if (isCompact) 44.dp else 56.dp)
            UnitMenu(TemperatureUnit.entries, { it.label }, onSelectTempUnit, selected = tempUnit) { open ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.change_unit), onClick = open)
                ) {
                    Icon(
                        imageVector = thermalImageVector(celsius),
                        contentDescription = null,
                        tint = WeatherColorScale.temperatureColor(celsius),
                        modifier = Modifier.size(if (isCompact) 30.dp else 40.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${displayTemp ?: "—"}${tempUnit.label}",
                        style = if (isCompact) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }

        spotForecast.dailyTemperatureRange(hour)?.let { (low, high) ->
            val lowText = "${Temperature(low).value(tempUnit).roundToInt()}°"
            val highText = "${Temperature(high).value(tempUnit).roundToInt()}°"
            val rangeLabel = stringResource(R.string.daily_low_high, lowText, highText)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .semantics(mergeDescendants = true) { contentDescription = rangeLabel }
            ) {
                listOf(R.drawable.ic_thermometer_low to lowText, R.drawable.ic_thermometer_high to highText).forEach { (icon, text) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp), tint = secondary)
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(text = text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Normal, color = secondary)
                    }
                }
            }
        }

        if (isComparing) {
            Box(modifier = Modifier.widthIn(max = 360.dp).padding(top = 8.dp)) {
                ForecastModelSourceRows(comparisonSources, enabled = true) { source ->
                    (source.info?.temperature(source.alignedHour(hour, baseStamp)) ?: source.info?.temperatureReal(source.alignedHour(hour, baseStamp)))
                        ?.let { "${Temperature(it).value(tempUnit).roundToInt()}${tempUnit.label}" } ?: "—"
                }
            }
        }

        val agreement = spotForecast.forecasts.precipitationAgreement(hour)?.takeIf { it.percentage > 0 }
        val real = forecast?.temperatureReal(hour)
        if (agreement != null || real != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(top = 10.dp)
            ) {
                if (agreement != null) {
                    val rainColor = SystemCyan.copy(alpha = if (agreement.isLow) 0.7f else 1f)
                    val rainLabel = stringResource(R.string.precipitation_agreement, agreement.percentage)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = rainLabel }
                    ) {
                        Icon(Icons.Outlined.WaterDrop, contentDescription = null, modifier = Modifier.size(22.dp), tint = rainColor)
                        Text("${agreement.percentage}%", style = MaterialTheme.typography.titleLarge, color = rainColor)
                    }
                }
                if (agreement != null && real != null) HeroSeparator(28.dp)
                if (real != null) {
                    val realText = "${Temperature(real).value(tempUnit).roundToInt()}${tempUnit.label}"
                    val realLabel = "${stringResource(R.string.real_temperature)} $realText"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = realLabel }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Accessibility,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = WeatherColorScale.temperatureColor(real)
                        )
                        Text(stringResource(R.string.feels_like), style = MaterialTheme.typography.bodyMedium, color = secondary)
                        Text(realText, style = MaterialTheme.typography.titleLarge, color = accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSeparator(height: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(height)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
    )
}

private fun thermalImageVector(celsius: Double) = when {
    celsius < 0 -> Icons.Outlined.AcUnit
    celsius < 18 -> Icons.Outlined.Thermostat
    else -> Icons.Outlined.WbSunny
}

@Composable
fun SummarySection(summary: String) {
    val title = stringResource(R.string.overview)
    val sections = remember(summary) {
        summary.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val spoken = "$title. ${summary.replace("**", "")}"
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VentusSpacing.screenHorizontal, vertical = VentusSpacing.s)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            sections.forEachIndexed { index, section ->
                if (index == 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), thickness = 0.5.dp)
                }
                Text(
                    text = parseMarkdown(section),
                    style = if (index == 0) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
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
    onSelectTempUnit: (TemperatureUnit) -> Unit,
    comparisonSources: List<ForecastModel> = emptyList()
) {
    val forecast = spotForecast.forecast ?: return
    val hour = selectedHour ?: spotForecast.currentForecastHour ?: return
    val baseStamp = forecast.initStamp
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
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { formatDashboardWindSpeed(it.info?.windSpeed(it.alignedHour(hour, baseStamp)), windUnit) }
        UnitDetailRow(
            icon = Icons.Outlined.WindPower,
            label = stringResource(R.string.wind_gusts),
            value = formatDashboardWindSpeed(forecast.windGustsKnots(hour), windUnit),
            options = WindSpeedUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectWindUnit,
            selected = windUnit
        )
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { formatDashboardWindSpeed(it.info?.windGustsKnots(it.alignedHour(hour, baseStamp)), windUnit) }
        val direction = forecast.windDirection(hour)
        DetailRow(
            icon = Icons.Outlined.Navigation,
            label = stringResource(R.string.wind_direction),
            value = formatWindDirection(direction, showDirectionDegrees),
            onClick = if (direction != null) ({ showDirectionDegrees = !showDirectionDegrees }) else null,
            accentLabel = false,
            valueStyle = if (direction != null && !showDirectionDegrees) MaterialTheme.typography.titleLarge else null,
            valueDescription = direction?.let { pluralStringResource(R.plurals.degrees_value, it.roundToInt(), it.roundToInt()) }
        )
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { it.info?.windDirection(it.alignedHour(hour, baseStamp))?.let { d -> "${d.roundToInt()}°" } ?: "—" }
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
            ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { it.info?.windChill(it.alignedHour(hour, baseStamp))?.let { c -> "${Temperature(c).value(tempUnit).roundToInt()}${tempUnit.label}" } ?: "—" }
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
    onSelectWaveUnit: (WaveHeightUnit) -> Unit,
    comparisonSources: List<ForecastModel> = emptyList()
) {
    val forecast = spotForecast.forecast ?: return
    val hour = selectedHour ?: spotForecast.currentForecastHour ?: return
    val baseStamp = forecast.initStamp
    var showCloudBreakdown by rememberSaveable { mutableStateOf(false) }
    val hasCloudLayers = forecast.cloudCoverHigh(hour) != null || forecast.cloudCoverMid(hour) != null || forecast.cloudCoverLow(hour) != null

    DetailCard(title = stringResource(R.string.weather_section)) {
        DetailRow(
            icon = Icons.Filled.Cloud,
            label = stringResource(R.string.cloud_cover),
            value = forecast.cloudCoverTotal(hour)?.let { "$it%" } ?: "—",
            onClick = if (hasCloudLayers) ({ showCloudBreakdown = !showCloudBreakdown }) else null,
            trailing = if (showCloudBreakdown && hasCloudLayers) {
                {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 180.dp)) {
                        CloudLayerColumn(stringResource(R.string.cloud_high_short), forecast.cloudCoverHigh(hour))
                        CloudLayerColumn(stringResource(R.string.cloud_mid_short), forecast.cloudCoverMid(hour))
                        CloudLayerColumn(stringResource(R.string.cloud_low_short), forecast.cloudCoverLow(hour))
                    }
                }
            } else null
        )
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { it.info?.cloudCoverTotal(it.alignedHour(hour, baseStamp))?.let { v -> "$v%" } ?: "—" }
        val humidity = forecast.relativeHumidity(hour)
        DetailRow(
            icon = Icons.Outlined.WaterDrop,
            label = stringResource(R.string.relative_humidity),
            value = humidity?.let { "$it%" } ?: "—",
            leadingValue = {
                LinearProgressIndicator(
                    progress = { ((humidity ?: 0).coerceIn(0, 100)) / 100f },
                    color = SystemCyan,
                    trackColor = SystemCyan.copy(alpha = 0.2f),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier.width(if (LocalConfiguration.current.screenWidthDp < 360) 48.dp else 96.dp)
                )
            }
        )
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { it.info?.relativeHumidity(it.alignedHour(hour, baseStamp))?.let { v -> "$v%" } ?: "—" }
        forecast.waveHeight(hour)?.let { waveH ->
            UnitDetailRow(
                icon = Icons.Outlined.Waves,
                label = stringResource(R.string.wave_height),
                value = "${String.format(Locale.getDefault(), "%.1f", WaveHeight(waveH).value(waveUnit))} ${waveUnit.label}",
                options = WaveHeightUnit.entries,
                unitLabel = { it.label },
                onSelect = onSelectWaveUnit,
                selected = waveUnit
            )
        }
        forecast.wavePeriod(hour)?.let { period ->
            DetailRow(
                icon = Icons.Outlined.GraphicEq,
                label = stringResource(R.string.wave_period),
                value = "${String.format(Locale.getDefault(), "%.0f", period)} s"
            )
        }
        forecast.waveDirection(hour)?.let { direction ->
            DetailRow(
                icon = Icons.Outlined.Explore,
                label = stringResource(R.string.wave_direction),
                value = "",
                valueDescription = pluralStringResource(R.plurals.degrees_value, direction.roundToInt(), direction.roundToInt()),
                trailing = {
                    Icon(
                        Icons.Outlined.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).rotate(direction.toFloat())
                    )
                }
            )
        }
        val precip = forecast.precipitation(hour) ?: forecast.precipitation1(hour)
        val precipVal = precip?.let { Precipitation(it).value(precipUnit) }
        val precipText = precipVal?.let { if (it < 1 && it > 0) String.format(Locale.getDefault(), "%.1f", it) else it.toInt().toString() }
        val phase = PrecipitationPhase.of(
            forecast.freezingLevelHeightInMeters(hour),
            spotForecast.altitude.toDouble(),
            forecast.temperature(hour) ?: forecast.temperatureReal(hour) ?: 10.0
        )
        UnitMenu(PrecipitationUnit.entries, { it.label }, onSelectPrecipUnit, selected = precipUnit) { open ->
            DetailRow(
                icon = Icons.Outlined.Umbrella,
                label = stringResource(R.string.precipitation),
                value = precipText?.let { "$it ${precipUnit.label}" } ?: "—",
                onClick = open,
                leadingValue = { PrecipitationIndicator(precip ?: 0.0, phase) }
            )
        }
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { source -> (source.info?.precipitation(source.alignedHour(hour, baseStamp)) ?: source.info?.precipitation1(source.alignedHour(hour, baseStamp)))?.let { v -> val c = Precipitation(v).value(precipUnit); "${if (c > 0 && c < 1) String.format(Locale.getDefault(), "%.1f", c) else c.toInt().toString()} ${precipUnit.label}" } ?: "—" }
        UnitDetailRow(
            icon = Icons.Outlined.Straighten,
            label = stringResource(R.string.freezing_level),
            value = forecast.freezingLevelHeightInMeters(hour)?.let { "${FreezingLevel(it).value(freezingLevelUnit).toInt()} ${freezingLevelUnit.label}" } ?: "—",
            options = FreezingLevelUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectFreezingLevelUnit,
            selected = freezingLevelUnit
        )
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { it.info?.freezingLevelHeightInMeters(it.alignedHour(hour, baseStamp))?.let { v -> "${FreezingLevel(v).value(freezingLevelUnit).toInt()} ${freezingLevelUnit.label}" } ?: "—" }
        UnitDetailRow(
            icon = Icons.Outlined.Speed,
            label = stringResource(R.string.sea_level_pressure),
            value = forecast.seaLevelPressure(hour)?.let {
                val converted = AtmosphericPressure(it).value(pressureUnit)
                val text = if (pressureUnit == PressureUnit.INCHES_OF_MERCURY)
                    String.format(Locale.getDefault(), "%.2f", converted) else converted.toInt().toString()
                "$text ${pressureUnit.label}"
            } ?: "—",
            options = PressureUnit.entries,
            unitLabel = { it.label },
            onSelect = onSelectPressureUnit,
            selected = pressureUnit,
            showDivider = false
        )
        ForecastModelSourceRows(comparisonSources, comparisonSources.isNotEmpty()) { it.info?.seaLevelPressure(it.alignedHour(hour, baseStamp))?.let { v -> "${AtmosphericPressure(v).value(pressureUnit).toInt()} ${pressureUnit.label}" } ?: "—" }
    }
}

@Composable
private fun RowScope.CloudLayerColumn(title: String, value: Int?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        val fraction = (value ?: 0).coerceIn(0, 100) / 100f
        Text(
            text = value?.let { "$it%" } ?: "—",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Gray.copy(alpha = 0.12f + fraction * 0.48f), RoundedCornerShape(4.dp))
                .padding(vertical = 4.dp)
        )
    }
}

@Composable
private fun PrecipitationIndicator(millimeters: Double, phase: PrecipitationPhase) {
    if (millimeters <= 0) return
    when (phase) {
        PrecipitationPhase.SNOW -> Icon(Icons.Outlined.AcUnit, contentDescription = stringResource(R.string.snow), tint = SystemCyan, modifier = Modifier.size(18.dp))
        PrecipitationPhase.SLEET -> Icon(Icons.Outlined.Grain, contentDescription = stringResource(R.string.sleet), tint = SystemCyan, modifier = Modifier.size(18.dp))
        PrecipitationPhase.RAIN -> {
            val drops = kotlin.math.ceil(millimeters / 2).toInt().coerceIn(1, 4)
            val label = stringResource(R.string.precipitation_intensity, drops)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.semantics { contentDescription = label }
            ) {
                repeat(drops) {
                    Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
fun DetailCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = title },
        content = content
    )
}

@Composable
fun ForecastDetailCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VentusSpacing.screenHorizontal, vertical = VentusSpacing.s)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), content = content)
    }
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
    icon: ImageVector,
    label: String,
    value: String,
    options: List<T>,
    unitLabel: (T) -> String,
    onSelect: (T) -> Unit,
    selected: T,
    showDivider: Boolean = true
) {
    UnitMenu(options, unitLabel, onSelect, selected = selected) { open ->
        DetailRow(icon = icon, label = label, value = value, onClick = open, showDivider = showDivider)
    }
}

@Composable
fun DetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    accentLabel: Boolean = onClick != null,
    valueStyle: androidx.compose.ui.text.TextStyle? = null,
    valueDescription: String? = null,
    showDivider: Boolean = true,
    leadingValue: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val labelColor = if (accentLabel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clickable(enabled = onClick != null, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = if (onClick != null) stringResource(R.string.change_unit) else null) { onClick?.invoke() }
                .padding(vertical = 10.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "$label: ${valueDescription ?: value}"
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = labelColor)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = labelColor,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                trailing()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    leadingValue?.invoke()
                    Text(
                        text = value,
                        style = (valueStyle ?: MaterialTheme.typography.bodyLarge).copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), thickness = 0.5.dp)
        }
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
