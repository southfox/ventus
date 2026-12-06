package org.forescoop.ventus.ui.common

import androidx.compose.foundation.ScrollState
import org.forescoop.ventus.data.remote.RemoteSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.forescoop.ventus.R
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing

@Composable
fun VentusHelpDialog(onDismiss: () -> Unit) {
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier.safeDrawingPadding().padding(bottom = navigationBottom).dpadScroll(scrollState),
                contentAlignment = Alignment.TopCenter
            ) {
                VentusHelpContent(modifier = Modifier.widthIn(max = 760.dp), scrollState = scrollState)
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(VentusSpacing.s)) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.help_close))
                }
            }
        }
    }
}

@Composable
fun VentusHelpContent(modifier: Modifier = Modifier, scrollState: ScrollState = rememberScrollState()) {
    val uriHandler = LocalUriHandler.current
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.xl)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s), modifier = Modifier.padding(end = 40.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Air, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(VentusSpacing.s))
                Text(
                    stringResource(R.string.help_welcome),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() }
                )
            }
            Text(stringResource(R.string.help_tagline), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            var showsGuide by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.material3.Button(onClick = { showsGuide = true }) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(VentusSpacing.s))
                Text(stringResource(R.string.guide_open))
            }
            if (showsGuide) {
                org.forescoop.ventus.ui.guide.VentusGuideDialog(onDismiss = { showsGuide = false })
            }
        }

        HelpSection(Icons.Outlined.FormatListNumbered, stringResource(R.string.help_quick_guide)) {
            HelpStep(1, stringResource(R.string.help_step1_title), stringResource(R.string.help_step1_detail))
            HelpStep(2, stringResource(R.string.help_step2_title), stringResource(R.string.help_step2_detail))
            HelpStep(3, stringResource(R.string.help_step3_title), stringResource(R.string.help_step3_detail))
        }

        HelpSection(Icons.Outlined.Memory, stringResource(R.string.help_models_title)) {
            HelpFeature(Icons.Outlined.Memory, stringResource(R.string.help_models_location_title), stringResource(R.string.help_models_location_detail))
            HelpFeature(Icons.Outlined.Hub, stringResource(R.string.models_title), stringResource(R.string.help_models_mix_detail))
            HelpFeature(Icons.Outlined.Layers, stringResource(R.string.help_compare_title), stringResource(R.string.help_compare_detail))
            HelpFeature(
                Icons.Outlined.Checklist,
                stringResource(R.string.help_models_choose_title),
                stringResource(R.string.help_models_choose_detail) + " " + stringResource(R.string.help_models_choose_grid)
            )
        }

        HelpSection(Icons.Outlined.AutoStories, stringResource(R.string.help_essentials)) {
            HelpFeature(Icons.Outlined.TableChart, stringResource(R.string.help_grid_title), stringResource(R.string.help_grid_detail))
            HelpFeature(Icons.AutoMirrored.Filled.ShowChart, stringResource(R.string.help_graph_title), stringResource(R.string.help_graph_detail))
            HelpFeature(Icons.Outlined.GridView, stringResource(R.string.overview), stringResource(R.string.help_overview_detail))
            HelpFeature(Icons.Outlined.Memory, stringResource(R.string.models_title), stringResource(R.string.help_forecast_models_detail))
            HelpFeature(Icons.Outlined.Map, stringResource(R.string.help_maps_title), stringResource(R.string.help_maps_detail))
            HelpFeature(Icons.Outlined.Contrast, stringResource(R.string.help_appearance_title), stringResource(R.string.help_appearance_detail))
        }

        HelpSection(Icons.Outlined.Visibility, stringResource(R.string.help_icons)) {
            HelpFeature(Icons.Outlined.Thermostat, stringResource(R.string.help_real_temp_title), stringResource(R.string.help_real_temp_detail))
            HelpFeature(Icons.Outlined.WbSunny, stringResource(R.string.help_thermo_title), stringResource(R.string.help_thermo_detail))
            HelpFeature(Icons.Outlined.Air, stringResource(R.string.help_wind_icon_title), stringResource(R.string.help_wind_icon_detail))
        }

        listOf(org.forescoop.ventus.ui.guide.GuideChapter.RAIN, org.forescoop.ventus.ui.guide.GuideChapter.WIDGETS).forEach { chapter ->
            HelpSection(chapter.icon, stringResource(chapter.title)) {
                chapter.pages.forEach { page ->
                    HelpFeature(chapter.icon, stringResource(page.title), stringResource(page.detail))
                }
            }
        }
        HelpSection(Icons.Outlined.Devices, stringResource(R.string.help_also_apple_title)) {
            Text(
                stringResource(R.string.help_also_apple_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HelpLink(stringResource(R.string.store_app_store)) { uriHandler.openUri(RemoteSettings.current.appStoreUrl) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)) {
            HelpLink(stringResource(R.string.help_open_website)) { uriHandler.openUri(RemoteSettings.current.websiteUrl) }
            HelpLink(stringResource(R.string.help_open_intro)) { uriHandler.openUri(RemoteSettings.current.helpUrl) }
            HelpLink(stringResource(R.string.help_open_models)) { uriHandler.openUri(RemoteSettings.current.modelsHelpUrl) }
        }
    }
}

@Composable
private fun HelpSection(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(VentusSpacing.s))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, VentusShapes.card)
                .padding(VentusSpacing.l),
            verticalArrangement = Arrangement.spacedBy(VentusSpacing.l)
        ) { content() }
    }
}

@Composable
private fun HelpStep(number: Int, title: String, detail: String) {
    Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("$number", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(VentusSpacing.m))
        Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.xxs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HelpFeature(icon: ImageVector, title: String, detail: String) {
    Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp).padding(top = 2.dp))
        Spacer(Modifier.width(VentusSpacing.m))
        Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.xxs)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HelpLink(title: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = VentusSpacing.xs)
    ) {
        Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(VentusSpacing.s))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}
