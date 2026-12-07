package org.forescoop.ventus.ui.guide

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.forescoop.ventus.R
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing

data class GuidePage(@StringRes val title: Int, @StringRes val detail: Int)

enum class GuideChapter(
    @StringRes val title: Int,
    @StringRes val summary: Int,
    val icon: ImageVector,
    val pages: List<GuidePage>
) {
    WELCOME(R.string.guide_ch_welcome, R.string.guide_sum_welcome, Icons.Outlined.Air, listOf(
        GuidePage(R.string.guide_welcome_1_title, R.string.guide_welcome_1_detail),
        GuidePage(R.string.guide_welcome_2_title, R.string.guide_welcome_2_detail),
        GuidePage(R.string.guide_welcome_3_title, R.string.guide_welcome_3_detail)
    )),
    DASHBOARD(R.string.guide_ch_dashboard, R.string.guide_sum_dashboard, Icons.Outlined.Dashboard, listOf(
        GuidePage(R.string.guide_dashboard_1_title, R.string.guide_dashboard_1_detail),
        GuidePage(R.string.guide_dashboard_2_title, R.string.guide_dashboard_2_detail),
        GuidePage(R.string.guide_dashboard_3_title, R.string.guide_dashboard_3_detail)
    )),
    GRID(R.string.guide_ch_grid, R.string.guide_sum_grid, Icons.Outlined.TableChart, listOf(
        GuidePage(R.string.guide_grid_1_title, R.string.guide_grid_1_detail),
        GuidePage(R.string.guide_grid_2_title, R.string.guide_grid_2_detail),
        GuidePage(R.string.guide_grid_3_title, R.string.guide_grid_3_detail),
        GuidePage(R.string.guide_grid_4_title, R.string.guide_grid_4_detail)
    )),
    GRAPH(R.string.guide_ch_graph, R.string.guide_sum_graph, Icons.AutoMirrored.Filled.ShowChart, listOf(
        GuidePage(R.string.guide_graph_1_title, R.string.guide_graph_1_detail),
        GuidePage(R.string.guide_graph_2_title, R.string.guide_graph_2_detail),
        GuidePage(R.string.guide_graph_3_title, R.string.guide_graph_3_detail)
    )),
    LOCATIONS(R.string.guide_ch_locations, R.string.guide_sum_locations, Icons.Outlined.Place, listOf(
        GuidePage(R.string.guide_locations_1_title, R.string.guide_locations_1_detail),
        GuidePage(R.string.guide_locations_2_title, R.string.guide_locations_2_detail),
        GuidePage(R.string.guide_locations_3_title, R.string.guide_locations_3_detail),
        GuidePage(R.string.guide_locations_4_title, R.string.guide_locations_4_detail),
        GuidePage(R.string.guide_locations_5_title, R.string.guide_locations_5_detail)
    )),
    MODELS(R.string.guide_ch_models, R.string.guide_sum_models, Icons.Outlined.Layers, listOf(
        GuidePage(R.string.guide_models_1_title, R.string.guide_models_1_detail),
        GuidePage(R.string.guide_models_2_title, R.string.guide_models_2_detail),
        GuidePage(R.string.guide_models_3_title, R.string.guide_models_3_detail),
        GuidePage(R.string.guide_models_4_title, R.string.guide_models_4_detail)
    )),
    OVERVIEW(R.string.guide_ch_overview, R.string.guide_sum_overview, Icons.Outlined.GridView, listOf(
        GuidePage(R.string.guide_overview_1_title, R.string.guide_overview_1_detail),
        GuidePage(R.string.guide_overview_2_title, R.string.guide_overview_2_detail),
        GuidePage(R.string.guide_overview_3_title, R.string.guide_overview_3_detail)
    )),
    WIDGETS(R.string.guide_ch_widgets, R.string.guide_sum_widgets, Icons.Outlined.Watch, listOf(
        GuidePage(R.string.guide_widgets_1_title, R.string.guide_widgets_1_detail),
        GuidePage(R.string.guide_widgets_2_title, R.string.guide_widgets_2_detail),
        GuidePage(R.string.guide_widgets_3_title, R.string.guide_widgets_3_detail),
        GuidePage(R.string.guide_widgets_4_title, R.string.guide_widgets_4_detail),
        GuidePage(R.string.guide_widgets_5_title, R.string.guide_widgets_5_detail)
    )),
    SETTINGS(R.string.guide_ch_settings, R.string.guide_sum_settings, Icons.Outlined.Settings, listOf(
        GuidePage(R.string.guide_settings_1_title, R.string.guide_settings_1_detail),
        GuidePage(R.string.guide_settings_2_title, R.string.guide_settings_2_detail),
        GuidePage(R.string.guide_settings_3_title, R.string.guide_settings_3_detail),
        GuidePage(R.string.guide_settings_4_title, R.string.guide_settings_4_detail),
        GuidePage(R.string.guide_settings_5_title, R.string.guide_settings_5_detail)
    )),
    RAIN(R.string.guide_ch_rain, R.string.guide_sum_rain, Icons.Outlined.Umbrella, listOf(
        GuidePage(R.string.guide_rain_1_title, R.string.guide_rain_1_detail),
        GuidePage(R.string.guide_rain_2_title, R.string.guide_rain_2_detail),
        GuidePage(R.string.guide_rain_3_title, R.string.guide_rain_3_detail),
        GuidePage(R.string.guide_rain_4_title, R.string.guide_rain_4_detail)
    )),
    SOURCES(R.string.guide_ch_sources, R.string.guide_sum_sources, Icons.Outlined.Info, listOf(
        GuidePage(R.string.guide_sources_1_title, R.string.guide_sources_1_detail),
        GuidePage(R.string.guide_sources_2_title, R.string.guide_sources_2_detail),
        GuidePage(R.string.guide_sources_3_title, R.string.guide_sources_3_detail)
    ));

    val previous: GuideChapter? get() = entries.getOrNull(ordinal - 1)
    val next: GuideChapter? get() = entries.getOrNull(ordinal + 1)

    companion object {
        val indexChapters: List<GuideChapter> get() = entries.filter { it != WELCOME }
    }
}

@Composable
fun VentusGuideDialog(initialChapter: GuideChapter? = null, onDismiss: () -> Unit) {
    var chapterName by rememberSaveable { mutableStateOf(initialChapter?.name) }
    val chapter = chapterName?.let { GuideChapter.valueOf(it) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BackHandler(enabled = chapter != null) { chapterName = null }
            val dialogView = androidx.compose.ui.platform.LocalView.current
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            val visibleHeight = with(androidx.compose.ui.platform.LocalDensity.current) {
                androidx.compose.runtime.remember(configuration) {
                    android.graphics.Rect().also { dialogView.getWindowVisibleDisplayFrame(it) }.height()
                }.toDp()
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(modifier = Modifier.fillMaxWidth().then(if (visibleHeight > 0.dp) Modifier.heightIn(max = visibleHeight) else Modifier).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                    if (chapter == null) {
                        GuideIndex(onOpen = { chapterName = it.name })
                    } else {
                        GuideChapterContent(
                            chapter = chapter,
                            onMove = { chapterName = it?.name },
                            onBack = { chapterName = null }
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(VentusSpacing.s)) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.help_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideIndex(onOpen: (GuideChapter) -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 900.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.l)
    ) {
        Text(
            stringResource(R.string.guide_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(end = 40.dp).semantics { heading() }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, VentusShapes.card)
                .clickable(role = Role.Button) { onOpen(GuideChapter.WELCOME) }
                .padding(VentusSpacing.l)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically
        ) {
            GuideIllustration(GuideChapter.WELCOME, Modifier.size(width = 96.dp, height = 72.dp))
            Spacer(Modifier.width(VentusSpacing.m))
            Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.xs)) {
                Text(stringResource(R.string.guide_start_here), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(GuideChapter.WELCOME.summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        GuideCardGrid(GuideChapter.indexChapters, onOpen)
    }
}

@Composable
private fun GuideCardGrid(chapters: List<GuideChapter>, onOpen: (GuideChapter) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 520.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.m)) {
            chapters.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(VentusSpacing.m)) {
                    row.forEach { chapter ->
                        GuideCard(chapter, Modifier.weight(1f)) { onOpen(chapter) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun GuideCard(chapter: GuideChapter, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .heightIn(min = 120.dp)
            .background(MaterialTheme.colorScheme.surface, VentusShapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(VentusSpacing.l)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)
    ) {
        Icon(chapter.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Text(stringResource(chapter.title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(chapter.summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GuideChapterContent(chapter: GuideChapter, onMove: (GuideChapter?) -> Unit, onBack: () -> Unit) {
    val scrollState = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(chapter) { scrollState.scrollTo(0) }
    Column(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.l)
    ) {
        TextButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(VentusSpacing.xs))
            Text(stringResource(R.string.guide_all_chapters))
        }
        Text(
            stringResource(chapter.title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() }
        )
        GuideIllustration(
            chapter,
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, VentusShapes.banner)
                .padding(VentusSpacing.l)
                .heightIn(min = 140.dp)
        )
        Text(
            stringResource(chapter.summary),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        chapter.pages.forEach { page ->
            Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp).padding(top = 2.dp))
                Spacer(Modifier.width(VentusSpacing.m))
                Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.xxs)) {
                    Text(stringResource(page.title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(page.detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            stringResource(R.string.guide_chapter_of, chapter.ordinal + 1, GuideChapter.entries.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = VentusSpacing.xxl)) {
            chapter.previous?.let { previous ->
                val previousLabel = stringResource(R.string.guide_previous)
                OutlinedButton(
                    onClick = { onMove(previous) },
                    modifier = Modifier.semantics { onClick(label = previousLabel) { onMove(previous); true } }
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(VentusSpacing.xs))
                    Text(stringResource(previous.title), maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            val next = chapter.next
            if (next != null) {
                val nextLabel = stringResource(R.string.guide_next)
                Button(
                    onClick = { onMove(next) },
                    modifier = Modifier.semantics { onClick(label = nextLabel) { onMove(next); true } }
                ) {
                    Text(stringResource(next.title), maxLines = 1)
                    Spacer(Modifier.width(VentusSpacing.xs))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            } else {
                Button(onClick = onBack) { Text(stringResource(R.string.guide_all_chapters)) }
            }
        }
    }
}

@Composable
fun GuideButton(chapter: GuideChapter, modifier: Modifier = Modifier, label: String? = null) {
    var showsGuide by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(R.string.guide_open_chapter, stringResource(chapter.title))
    if (label == null) {
        IconButton(onClick = { showsGuide = true }, modifier = modifier) {
            Icon(Icons.Outlined.HelpOutline, contentDescription = description)
        }
    } else {
        TextButton(onClick = { showsGuide = true }, modifier = modifier) {
            Icon(Icons.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(VentusSpacing.s))
            Text(label)
        }
    }
    if (showsGuide) {
        VentusGuideDialog(initialChapter = chapter, onDismiss = { showsGuide = false })
    }
}
