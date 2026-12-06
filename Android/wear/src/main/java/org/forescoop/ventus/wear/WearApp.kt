package org.forescoop.ventus.wear

import android.app.RemoteInput
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import androidx.wear.input.RemoteInputIntentHelper
import java.util.Locale
import kotlin.math.roundToInt
import org.forescoop.ventus.data.remote.RemoteSettings
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.Knots
import org.forescoop.ventus.ui.common.Temperature
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.common.conditionImageVector

private object Routes {
    const val DASHBOARD = "dashboard"
    const val HOURS = "hours"
    const val SPOTS = "spots"
    const val SETTINGS = "settings"
}

private const val SEARCH_KEY = "spot_search"

@Composable
fun WearApp(viewModel: WearForecastViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val navController = rememberSwipeDismissableNavController()
    MaterialTheme {
        AppScaffold(timeText = { TimeText() }) {
            SwipeDismissableNavHost(navController = navController, startDestination = Routes.DASHBOARD) {
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        state = state,
                        onRefresh = { viewModel.load(force = true) },
                        onHours = { navController.navigate(Routes.HOURS) },
                        onSpots = { navController.navigate(Routes.SPOTS) },
                        onSettings = { navController.navigate(Routes.SETTINGS) }
                    )
                }
                composable(Routes.HOURS) {
                    HoursScreen(state) { hour ->
                        viewModel.selectHour(hour)
                        navController.popBackStack()
                    }
                }
                composable(Routes.SPOTS) {
                    SpotsScreen(
                        state = state,
                        onSelect = { spot ->
                            viewModel.selectSpot(spot)
                            navController.popBackStack(Routes.DASHBOARD, inclusive = false)
                        },
                        onRemove = viewModel::removeSpot,
                        onSearch = viewModel::search,
                        onClearSearch = viewModel::clearSearch
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(state, viewModel::cycleWindUnit, viewModel::cycleTemperatureUnit)
                }
            }
        }
    }
}

@Composable
private fun DashboardScreen(
    state: WearUiState,
    onRefresh: () -> Unit,
    onHours: () -> Unit,
    onSpots: () -> Unit,
    onSettings: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val forecast = state.forecast?.takeIf { it.idSpot == state.selectedId }
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item {
                Text(
                    state.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            when {
                forecast != null -> {
                    val hours = forecast.upcomingHours()
                    val current = hours.firstOrNull { it.hour == state.selectedHour } ?: hours.firstOrNull()
                    if (current != null) {
                        item { Text(forecast.hourLabel(current.hour), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        item { WindSummary(current, state.windUnit) }
                        item { ConditionRow(current, state.temperatureUnit) }
                    }
                }
                state.loading -> item { CircularProgressIndicator(modifier = Modifier.size(32.dp)) }
                state.failed -> item {
                    Text(stringResource(R.string.wear_unavailable), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    ActionIcon(Icons.Outlined.Schedule, stringResource(R.string.wear_hours), onHours, enabled = forecast != null)
                    ActionIcon(Icons.Outlined.Place, stringResource(R.string.wear_spots), onSpots)
                    ActionIcon(Icons.Outlined.Refresh, stringResource(R.string.wear_refresh), onRefresh)
                    ActionIcon(Icons.Outlined.Settings, stringResource(R.string.wear_settings), onSettings)
                }
            }
            if (forecast != null) {
                item {
                    Text(
                        stringResource(R.string.wear_attribution),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(36.dp)) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun WindSummary(hour: WearHour, unit: WindSpeedUnit) {
    val wind = windText(hour.windKnots, unit)
    val gust = windText(hour.gustKnots, unit)
    val direction = hour.directionName ?: "--"
    val description = stringResource(R.string.wear_wind_description, wind, unit.label, gust, direction)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }
    ) {
        DirectionArrow(hour.directionDegrees, Modifier.size(30.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(wind, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                Text(" ${unit.label}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 6.dp))
            }
            Text(
                stringResource(R.string.wear_gust_direction, gust, direction),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConditionRow(hour: WearHour, unit: TemperatureUnit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(conditionImageVector(hour.symbolName), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(temperatureText(hour.temperatureCelsius, unit), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun DirectionArrow(degrees: Double?, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    if (degrees == null) {
        Box(modifier)
        return
    }
    Icon(
        Icons.Filled.Navigation,
        contentDescription = null,
        tint = tint,
        modifier = modifier.rotate((degrees + 180).toFloat())
    )
}

@Composable
private fun HoursScreen(state: WearUiState, onSelect: (String) -> Unit) {
    val forecast = state.forecast ?: return
    val hours = forecast.upcomingHours()
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text(stringResource(R.string.wear_hours)) } }
            hours.forEach { hour ->
                item {
                    HourButton(forecast, hour, state, onSelect)
                }
            }
        }
    }
}

@Composable
private fun HourButton(forecast: SpotForecast, hour: WearHour, state: WearUiState, onSelect: (String) -> Unit) {
    val selected = hour.hour == (state.selectedHour ?: forecast.upcomingHours(1).firstOrNull()?.hour)
    val colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
    Button(
        onClick = { onSelect(hour.hour) },
        colors = colors,
        modifier = Modifier.fillMaxWidth(),
        icon = { DirectionArrow(hour.directionDegrees, Modifier.size(20.dp), tint = LocalContentColor.current) },
        secondaryLabel = {
            Text(
                "${windText(hour.windKnots, state.windUnit)}/${windText(hour.gustKnots, state.windUnit)} ${state.windUnit.label} · " +
                    "${hour.directionName ?: "--"} · ${temperatureText(hour.temperatureCelsius, state.temperatureUnit)}",
                maxLines = 2
            )
        }
    ) {
        Text(forecast.hourLabel(hour.hour), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SpotsScreen(
    state: WearUiState,
    onSelect: (WearSpot) -> Unit,
    onRemove: (WearSpot) -> Unit,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit
) {
    val context = LocalContext.current
    val searchLabel = stringResource(R.string.wear_search)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.let { RemoteInput.getResultsFromIntent(it) }?.getCharSequence(SEARCH_KEY)?.toString()
        if (!text.isNullOrBlank()) onSearch(text)
    }
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text(stringResource(R.string.wear_spots)) } }
            item {
                FilledTonalButton(
                    onClick = {
                        val intent: Intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
                        RemoteInputIntentHelper.putRemoteInputsExtra(
                            intent,
                            listOf(RemoteInput.Builder(SEARCH_KEY).setLabel(searchLabel).build())
                        )
                        launcher.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    icon = { Icon(Icons.Outlined.Search, contentDescription = null) }
                ) { Text(searchLabel) }
            }
            val results = state.searchResults
            if (state.searching) {
                item { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
            } else if (results != null) {
                if (results.isEmpty()) {
                    item { Text(stringResource(R.string.wear_no_results), style = MaterialTheme.typography.bodySmall) }
                }
                results.forEach { spot ->
                    item {
                        Button(
                            onClick = { onSelect(spot) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) }
                        ) { Text(spot.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
                item {
                    IconButton(onClick = onClearSearch) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.wear_clear_search))
                    }
                }
            }
            if (results == null && !state.searching) {
                state.spots.forEach { spot ->
                    item {
                        val selected = spot.id == state.selectedId
                        Button(
                            onClick = { onSelect(spot) },
                            onLongClick = { if (state.spots.size > 1) onRemove(spot) },
                            onLongClickLabel = stringResource(R.string.wear_remove),
                            colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                            modifier = Modifier.fillMaxWidth(),
                            icon = { Icon(Icons.Outlined.Place, contentDescription = null) },
                            secondaryLabel = if (state.spots.size > 1) {
                                { Text(stringResource(R.string.wear_long_press_remove), maxLines = 1) }
                            } else null
                        ) { Text(spot.name.ifBlank { "#${spot.id}" }, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(state: WearUiState, onWind: () -> Unit, onTemperature: () -> Unit) {
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text(stringResource(R.string.wear_settings)) } }
            item {
                FilledTonalButton(
                    onClick = onWind,
                    modifier = Modifier.fillMaxWidth(),
                    secondaryLabel = { Text(state.windUnit.label) }
                ) { Text(stringResource(R.string.wear_wind_unit)) }
            }
            item {
                FilledTonalButton(
                    onClick = onTemperature,
                    modifier = Modifier.fillMaxWidth(),
                    secondaryLabel = { Text(state.temperatureUnit.label) }
                ) { Text(stringResource(R.string.wear_temperature_unit)) }
            }
            item {
                val account = state.account
                FilledTonalButton(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    icon = { Icon(Icons.Outlined.AccountCircle, contentDescription = null) },
                    secondaryLabel = {
                        Text(
                            if (account == null) stringResource(R.string.wear_account_signed_out)
                            else account.username + if (account.isPro) " · PRO" else "",
                            maxLines = 2
                        )
                    }
                ) { Text(stringResource(R.string.wear_account)) }
            }
            item { ListHeader { Text(stringResource(R.string.wear_tips)) } }
            listOf(R.string.wear_tip_spots, R.string.wear_tip_hours, R.string.wear_tip_tile, R.string.wear_tip_account).forEach { tip ->
                item {
                    Text(
                        stringResource(tip),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Text(
                    RemoteSettings.current.websiteUrl.removePrefix("https://").trimEnd('/'),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            item {
                Text(
                    stringResource(R.string.wear_independent),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Text(
                    stringResource(R.string.wear_also_apple),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Text(
                    stringResource(R.string.wear_attribution),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun windText(knots: Double?, unit: WindSpeedUnit): String =
    knots?.let { Knots(it).value(unit).roundToInt().toString() } ?: "--"

fun temperatureText(celsius: Double?, unit: TemperatureUnit, locale: Locale = Locale.getDefault()): String =
    celsius?.let { String.format(locale, "%.0f%s", Temperature(it).value(unit), unit.label) } ?: "--"
