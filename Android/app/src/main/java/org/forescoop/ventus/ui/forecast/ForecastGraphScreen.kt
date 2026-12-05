//
//  ForecastGraphScreen.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.forecast

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.CustomColor
import org.forescoop.ventus.data.model.ForecastGraphPoint
import org.forescoop.ventus.data.model.ForecastMoonCalendar
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.Temperature
import java.util.*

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
                direction = prev.direction?.let { p -> next.direction?.let { n -> (p + n) / 2 } } ?: prev.direction ?: next.direction,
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
