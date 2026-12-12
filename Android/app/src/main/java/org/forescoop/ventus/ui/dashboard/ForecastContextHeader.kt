package org.forescoop.ventus.ui.dashboard

import org.forescoop.ventus.data.location.ForecastLocations
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing
import java.util.Locale
import java.util.TimeZone

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ForecastContextHeader(
    spotForecast: SpotForecast,
    lastUpdatedAt: Long?,
    onSelectLocation: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenModels: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val title = spotForecast.locationDisplayName()
    val subtitle = headerSubtitle(spotForecast)
    val chooseLocation = stringResource(R.string.choose_location)
    val showOnMap = stringResource(R.string.header_show_on_map, title)
    val hasCoordinate = spotForecast.latitude != 0.0 || spotForecast.longitude != 0.0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = VentusSpacing.screenHorizontal, vertical = VentusSpacing.xs)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), VentusShapes.card),
        shape = VentusShapes.card,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.m),
            verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Place,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(VentusSpacing.m))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button, onClickLabel = chooseLocation, onClick = onSelectLocation)
                        .semantics(mergeDescendants = true) {
                            contentDescription = listOf(title, subtitle).filter { it.isNotEmpty() }.joinToString(", ")
                        }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(VentusSpacing.xs))
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                onOpenModels?.let {
                    HeaderAction(Icons.Outlined.Memory, stringResource(R.string.models_title), it)
                    Spacer(Modifier.width(VentusSpacing.s))
                }
                HeaderAction(Icons.Outlined.Refresh, stringResource(R.string.refresh_forecast), onRefresh)
                if (hasCoordinate) {
                    Spacer(Modifier.width(VentusSpacing.s))
                    HeaderAction(Icons.Outlined.Map, showOnMap) {
                        val label = Uri.encode(title)
                        val uri = "geo:${spotForecast.latitude},${spotForecast.longitude}?q=${spotForecast.latitude},${spotForecast.longitude}($label)".toUri()
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }
                }
            }
            val zone = localTimeZoneName(spotForecast)
            if (lastUpdatedAt != null || zone != null) {
                FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    if (lastUpdatedAt != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(lastUpdatedAt) {
                            while (true) {
                                now = System.currentTimeMillis()
                                delay(30_000)
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(VentusSpacing.xs))
                        val elapsed = (now - lastUpdatedAt).coerceAtLeast(0)
                        val relative = if (elapsed < DateUtils.MINUTE_IN_MILLIS) stringResource(R.string.header_just_now)
                            else DateUtils.getRelativeTimeSpanString(lastUpdatedAt, now, DateUtils.MINUTE_IN_MILLIS).toString()
                        Text(
                            text = stringResource(R.string.header_updated, relative),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    zone?.let {
                        Text(
                            text = stringResource(R.string.header_local_time, it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = VentusShapes.small,
        color = accent.copy(alpha = 0.12f),
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = label }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.padding(11.dp)
        )
    }
}

internal fun headerSubtitle(spotForecast: SpotForecast): String {
    spotForecast.countryName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    if (!spotForecast.isCoordinateLocation) return ""
    return listOf(spotForecast.coordinateText, spotForecast.altitude.takeIf { it != 0 }?.let { "$it m" })
        .filterNotNull()
        .joinToString(" · ")
}

private fun localTimeZoneName(spotForecast: SpotForecast): String? {
    val zone = spotForecast.tz?.takeIf { it.isNotBlank() }?.let { TimeZone.getTimeZone(it) } ?: return null
    return zone.getDisplayName(zone.inDaylightTime(java.util.Date()), TimeZone.SHORT, Locale.getDefault())
}
