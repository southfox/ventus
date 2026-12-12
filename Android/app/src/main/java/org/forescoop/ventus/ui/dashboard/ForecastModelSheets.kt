package org.forescoop.ventus.ui.dashboard

import org.forescoop.ventus.data.provider.ForecastModelSelection
import org.forescoop.ventus.data.remote.RemoteSettings
import android.text.format.DateUtils
import androidx.compose.foundation.background
import org.forescoop.ventus.data.provider.ForecastModelInfo
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing
import java.util.Locale
import kotlin.math.roundToInt

data class ForecastModelGroup(val name: String, val models: List<ForecastModelInfo>)

private val resolutionPattern = Regex("""\s*\d+(?:[.,]\d+)?\s*km\b""", RegexOption.IGNORE_CASE)

internal fun modelShortName(name: String): String = name.replace(resolutionPattern, "").trim().ifEmpty { name }

internal fun modelResolution(name: String): String? = resolutionPattern.find(name)?.value?.trim()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForecastModelPickerSheet(
    groups: List<ForecastModelGroup>,
    selectedIds: Set<String>,
    onDone: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val allIds = groups.flatMap { group -> group.models.map { it.id } }.distinct()
    val initial = selectedIds.filter { it in allIds }.toSet().ifEmpty { allIds.toSet() }
    var selection by remember(groups, selectedIds) { mutableStateOf(initial) }
    val accent = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = VentusSpacing.l)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(VentusSpacing.m)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Spacer(Modifier.weight(1f))
                org.forescoop.ventus.ui.guide.GuideButton(org.forescoop.ventus.ui.guide.GuideChapter.MODELS)
                TextButton(onClick = { onDone(selection) }, enabled = selection.isNotEmpty()) {
                    Text(stringResource(R.string.done), fontWeight = FontWeight.SemiBold)
                }
            }
            Text(stringResource(R.string.models_title), style = MaterialTheme.typography.headlineLarge)
            Text(
                stringResource(R.string.models_choose_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SelectAllRow(
                title = pluralStringResource(R.plurals.models_selected_count, selection.size, selection.size, allIds.size),
                titleColor = accent,
                ids = allIds,
                selection = selection,
                onChange = { selection = it }
            )
            groups.forEach { group ->
                val ids = group.models.map { it.id }
                if (group.name.isNotEmpty()) {
                    SelectAllRow(
                        title = group.name,
                        detail = "${ids.count { it in selection }}/${ids.size}",
                        ids = ids,
                        selection = selection,
                        onChange = { selection = it }
                    )
                }
                group.models.forEach { model ->
                    val isSelected = model.id in selection
                    ModelCard(model, isSelected) { selection = if (isSelected) selection - model.id else selection + model.id }
                }
            }
            Text(
                text = stringResource(
                    when {
                        selection.isEmpty() -> R.string.models_select_one
                        selection != initial -> R.string.models_tap_done
                        else -> R.string.models_up_to_date
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = VentusSpacing.l)
            )
        }
    }
}

@Composable
private fun SelectAllRow(
    title: String,
    ids: List<String>,
    selection: Set<String>,
    onChange: (Set<String>) -> Unit,
    detail: String? = null,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    val allSelected = selection.containsAll(ids)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor, fontWeight = FontWeight.SemiBold)
        detail?.let {
            Spacer(Modifier.width(VentusSpacing.s))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { onChange(if (allSelected) selection - ids.toSet() else selection + ids) }) {
            Text(stringResource(if (allSelected) R.string.models_deselect_all else R.string.models_select_all))
        }
    }
}

@Composable
private fun ModelCard(model: ForecastModelInfo, isSelected: Boolean, onToggle: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .background(if (isSelected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), shape)
            .border(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), shape)
            .clip(shape)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics(mergeDescendants = true) { toggleableState = ToggleableState(isSelected) }
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                modelShortName(model.name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            modelResolution(model.name)?.let {
                Text(stringResource(R.string.models_resolution, it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            model.summary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
            }
        }
        Spacer(Modifier.width(VentusSpacing.s))
        Icon(
            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Circle,
            contentDescription = null,
            tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
            modifier = Modifier.size(26.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForecastModelInfoSheet(
    models: List<ForecastModel>,
    shares: Map<String, Double>,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val now = System.currentTimeMillis()
    val rows = models.sortedByDescending { shares[it.model] ?: 0.0 }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = VentusSpacing.l)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(VentusSpacing.m)
        ) {
            Text(stringResource(R.string.models_about), style = MaterialTheme.typography.titleLarge)
            if (models.size > 1) {
                Text(stringResource(R.string.models_mix_explanation), style = MaterialTheme.typography.bodyMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable(role = Role.Button) { uriHandler.openUri(RemoteSettings.current.modelsHelpUrl) }
                        .padding(vertical = VentusSpacing.xs)
                ) {
                    Text(stringResource(R.string.models_about_link), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(VentusSpacing.xs))
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                stringResource(if (models.size > 1) R.string.models_selected_models else R.string.forecast_model).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, VentusShapes.card)
                    .padding(horizontal = VentusSpacing.l)
            ) {
                rows.forEachIndexed { index, source ->
                    val stamp = source.info?.initStamp ?: 0L
                    val run = if (stamp > 0) DateUtils.getRelativeTimeSpanString(stamp * 1000, now, DateUtils.MINUTE_IN_MILLIS).toString() else null
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = VentusSpacing.s)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(source.info?.modelName ?: source.model.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                            run?.let {
                                Text(
                                    stringResource(R.string.models_run, it),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        shares[source.model]?.let { share ->
                            Text(
                                "${(share * 100).roundToInt()}%",
                                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), thickness = 0.5.dp)
                    }
                }
            }
            if (shares.isNotEmpty()) {
                Text(
                    stringResource(R.string.models_share_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = VentusSpacing.l)
                )
            }
        }
    }
}

@Composable
fun ForecastModelSourceRows(
    sources: List<ForecastModel>,
    enabled: Boolean,
    value: (ForecastModel) -> String
) {
    if (!enabled || sources.size < 2) return
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, bottom = VentusSpacing.s),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.xxs)
    ) {
        sources.forEach { source ->
            val name = source.info?.modelName ?: source.model.orEmpty()
            val text = value(source)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$name: $text" }
            ) {
                Icon(Icons.Outlined.Memory, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(VentusSpacing.xs))
                Text(name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(text, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"))
            }
        }
    }
}
