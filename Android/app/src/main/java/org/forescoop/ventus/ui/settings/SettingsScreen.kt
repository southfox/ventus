//
//  SettingsScreen.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Functions
import org.forescoop.ventus.data.model.PrecipitationMixMode
import org.forescoop.ventus.ui.R as UiR
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import org.forescoop.ventus.ui.theme.VentusSpacing
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.ui.common.LambdaViewModelFactory
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit


private const val FORECAST_ALERTS_ENABLED = false
private const val SEVERE_WEATHER_ALERTS_ENABLED = false

@Composable
private fun rememberSettingsViewModel(): SettingsViewModel {
    val application = LocalContext.current.applicationContext as VentusApplication
    return viewModel(factory = LambdaViewModelFactory { SettingsViewModel(application, application.analytics) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = rememberSettingsViewModel(),
    onNavigateBack: () -> Unit
) {
    val windUnit by viewModel.windUnit.collectAsState()
    val tempUnit by viewModel.tempUnit.collectAsState()
    val gridHourStep by viewModel.gridHourStep.collectAsState()
    val weatherBackgroundType by viewModel.weatherBackgroundType.collectAsState()
    val appearanceMode by viewModel.appearanceMode.collectAsState()
    val themeType by viewModel.themeType.collectAsState()
    val languageCode by viewModel.languageCode.collectAsState()
    val severeWeatherAlerts by viewModel.severeWeatherAlerts.collectAsState()
    val moonPhases by viewModel.moonPhases.collectAsState()
    val showsRainAgreement by viewModel.showsRainAgreement.collectAsState()
    val precipitationMixMode by viewModel.precipitationMixMode.collectAsState()
    val forecastView by viewModel.forecastView.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
                actions = {
                    Button(
                        onClick = onNavigateBack,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    ) {
                        Text(stringResource(R.string.done), fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(VentusSpacing.l),
            verticalArrangement = Arrangement.spacedBy(VentusSpacing.xl)
        ) {
            item {
                SettingsSection(
                    title = stringResource(R.string.settings_layout),
                    footer = stringResource(R.string.settings_layout_footer)
                ) {
                    listOf(
                        Triple("dashboard", R.string.menu_dashboard, Icons.AutoMirrored.Outlined.ViewQuilt),
                        Triple("grid", R.string.menu_grid, Icons.Outlined.TableChart),
                        Triple("graph", R.string.menu_graph, Icons.AutoMirrored.Outlined.ShowChart),
                        Triple("overview", R.string.menu_overview, Icons.Outlined.GridView)
                    ).forEach { (mode, label, icon) ->
                        SettingsOptionRow(
                            title = stringResource(label),
                            icon = icon,
                            isSelected = forecastView == mode,
                            onClick = { viewModel.setForecastView(mode) }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.forecast_hours),
                    footer = stringResource(R.string.forecast_hours_footer)
                ) {
                    val stepLabel = if (gridHourStep == 1) stringResource(R.string.settings_hourly) else stringResource(R.string.every_x_hours, gridHourStep)
                    val stepTitle = stringResource(R.string.settings_forecast_hour_step)
                    Text(
                        stepLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    Slider(
                        value = gridHourStep.toFloat(),
                        onValueChange = { viewModel.setGridHourStep(it.roundToInt()) },
                        valueRange = 1f..6f,
                        steps = 4,
                        modifier = Modifier
                            .padding(horizontal = VentusSpacing.l)
                            .semantics { contentDescription = stepTitle; stateDescription = stepLabel }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("1", style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics { })
                        Text("6", style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.animations),
                    footer = stringResource(R.string.settings_animations_footer)
                ) {
                    Text(
                        stringResource(R.string.weather_background),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.m)
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = VentusSpacing.l))
                    val backgrounds = listOf(
                        "None" to R.string.none,
                        "Native" to R.string.native_anim,
                        "Metal" to R.string.metal,
                        "SpriteKit" to R.string.spritekit,
                        "Lottie - Adriana" to null,
                        "Lottie - Asad" to null
                    )
                    backgrounds.forEach { (type, resId) ->
                        val icon = when (type) {
                            "None" -> Icons.Outlined.Block
                            "Native" -> Icons.Outlined.AutoAwesome
                            "Metal" -> Icons.Outlined.Memory
                            "SpriteKit" -> Icons.Outlined.Animation
                            else -> Icons.Outlined.PlayCircle
                        }
                        SettingsOptionRow(
                            title = if (resId != null) stringResource(resId) else type.replace(" - ", " – "),
                            icon = icon,
                            isSelected = weatherBackgroundType == type,
                            onClick = { viewModel.setWeatherBackgroundType(type) }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_display),
                    footer = stringResource(R.string.appearance_footer)
                ) {
                    listOf(
                        "System" to R.string.system,
                        "Light" to R.string.light,
                        "Dark" to R.string.dark
                    ).forEach { (mode, resId) ->
                        val icon = when (mode) {
                            "System" -> Icons.Outlined.Contrast
                            "Light" -> Icons.Outlined.WbSunny
                            else -> Icons.Outlined.Nightlight
                        }
                        SettingsOptionRow(
                            title = stringResource(resId),
                            icon = icon,
                            isSelected = appearanceMode == mode,
                            onClick = { viewModel.setAppearanceMode(mode) }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_astronomy),
                    footer = stringResource(R.string.settings_astronomy_footer)
                ) {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_moon_phases),
                        checked = moonPhases,
                        onCheckedChange = { viewModel.setMoonPhases(it) }
                    )
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_rain),
                    footer = stringResource(R.string.settings_rain_footer)
                ) {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_rain_agreement),
                        checked = showsRainAgreement,
                        onCheckedChange = { viewModel.setShowsRainAgreement(it) }
                    )
                    Text(
                        stringResource(R.string.settings_rain_mix),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                    )
                    listOf(
                        PrecipitationMixMode.MEDIAN to R.string.settings_rain_mix_median,
                        PrecipitationMixMode.FINE_TUNE to R.string.settings_rain_mix_fine_tune
                    ).forEach { (mode, resId) ->
                        SettingsOptionRow(
                            title = stringResource(resId),
                            icon = if (mode == PrecipitationMixMode.MEDIAN) Icons.Outlined.Functions else Icons.Outlined.Tune,
                            isSelected = precipitationMixMode == mode,
                            onClick = { viewModel.setPrecipitationMixMode(mode) }
                        )
                    }
                    org.forescoop.ventus.ui.guide.GuideButton(
                        org.forescoop.ventus.ui.guide.GuideChapter.RAIN,
                        label = stringResource(R.string.guide_rain_link),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.appearance),
                    footer = stringResource(R.string.theme_footer)
                ) {
                    listOf(
                        "System" to R.string.system,
                        "Liquid Glass" to R.string.liquid_glass,
                        "Ocean" to R.string.ocean,
                        "Forest" to R.string.forest,
                        "Sunset" to R.string.sunset,
                        "Arctic" to R.string.arctic,
                        "Lavender" to R.string.lavender,
                        "Desert" to R.string.desert
                    ).forEach { (theme, resId) ->
                        SettingsOptionRow(
                            title = stringResource(resId),
                            icon = Icons.Outlined.Palette,
                            isSelected = themeType == theme,
                            onClick = { viewModel.setThemeType(theme) }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.language),
                    footer = stringResource(R.string.language_footer)
                ) {
                    val languages = listOf(
                        "System" to "System",
                        "English (US)" to "en-US",
                        "Español (España)" to "es-ES",
                        "Deutsch" to "de-DE",
                        "Français" to "fr-FR",
                        "Português (Brasil)" to "pt-BR"
                    )
                    languages.forEach { (label, code) ->
                        SettingsOptionRow(
                            title = label,
                            icon = Icons.Outlined.Language,
                            isSelected = languageCode == code,
                            onClick = { viewModel.setLanguageCode(code) }
                        )
                    }
                }
            }

            if (SEVERE_WEATHER_ALERTS_ENABLED) item {
                SettingsSection(
                    title = stringResource(R.string.notifications),
                    footer = stringResource(R.string.notifications_footer)
                ) {
                    SettingsToggleRow(
                        title = stringResource(R.string.severe_weather_alerts),
                        checked = severeWeatherAlerts,
                        onCheckedChange = { viewModel.setSevereWeatherAlerts(it) }
                    )
                    if (FORECAST_ALERTS_ENABLED) {
                        SettingsNavItemRow(
                            title = stringResource(R.string.forecast_alerts),
                            icon = Icons.Outlined.Notifications,
                            onClick = { }
                        )
                    }
                }
            }
            
            item {
                SettingsSection(title = stringResource(R.string.units)) {
                    Text(
                        stringResource(R.string.wind_speed),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    WindSpeedUnit.entries.forEach { unit ->
                        SettingsOptionRow(
                            title = unit.label,
                            icon = Icons.Outlined.Air,
                            isSelected = windUnit == unit,
                            onClick = { viewModel.setWindUnit(unit) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(UiR.string.temperature),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    TemperatureUnit.entries.forEach { unit ->
                        SettingsOptionRow(
                            title = unit.label,
                            icon = Icons.Outlined.DeviceThermostat,
                            isSelected = tempUnit == unit,
                            onClick = { viewModel.setTempUnit(unit) }
                        )
                    }
                }
            }
            
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(vertical = 4.dp),
            content = content
        )
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
            )
        }
    }
}

@Composable
fun SettingsOptionRow(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp).weight(1f)
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}

@Composable
fun SettingsNavItemRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp).weight(1f)
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}
