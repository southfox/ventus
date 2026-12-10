package org.forescoop.ventus.ui.common

import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.ui.R
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.theme.VentusSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ForecastHourSelector(
    forecast: SpotForecast,
    selectedHour: String?,
    step: Int,
    onHourSelected: (String) -> Unit
) {
    val context = LocalContext.current
    val current = forecast.currentForecastHour
    val hours = forecast.dashboardHours(step)
    val selection = nearestHour(selectedHour, hours) ?: current?.takeIf { it in hours } ?: hours.firstOrNull()
    val index = hours.indexOf(selection)
    var expanded by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val is24Hour = DateFormat.is24HourFormat(context)
    val hoursSuffix = stringResource(R.string.hours_suffix)
    val today = stringResource(R.string.today)

    fun label(hour: String): String {
        val date = forecast.forecastDate(hour) ?: return "%02d:00".format((hour.toIntOrNull() ?: 0) % 24)
        val day = if (ForecastDateFormatter.isToday(date, forecast.tz)) today
                  else ForecastDateFormatter.formatDay(date, forecast.tz)
        return "$day, ${hourText(date, forecast.tz, is24Hour, hoursSuffix)}"
    }

    LaunchedEffect(selection) {
        if (selection != null && selectedHour != selection) onHourSelected(selection)
    }
    val title = stringResource(R.string.forecast_date_hour)
    val hint = stringResource(R.string.forecast_date_hour_hint)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VentusSpacing.screenHorizontal, vertical = VentusSpacing.s)
            .semantics {
                contentDescription = title
                stateDescription = hint
                testTag = "forecast.hour.selector"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VentusSpacing.xs)
    ) {
        Icon(
            Icons.Outlined.CalendarToday,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        IconButton(onClick = { onHourSelected(hours[index - 1]) }, enabled = index > 0) {
            Icon(
                Icons.Outlined.ChevronLeft,
                contentDescription = stringResource(R.string.previous_hour),
                tint = if (index > 0) accent else MaterialTheme.colorScheme.outline
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            TextButton(onClick = { expanded = true }, enabled = selection != null) {
                Text(
                    text = selection?.let(::label) ?: "--",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selection == current) FontWeight.Bold else FontWeight.Normal,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(VentusSpacing.xs))
                Icon(Icons.Outlined.UnfoldMore, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            val menuScroll = rememberScrollState()
            val itemHeight = with(LocalDensity.current) { 48.dp.roundToPx() }
            LaunchedEffect(expanded) {
                if (expanded && index > 2) menuScroll.scrollTo((index - 2) * itemHeight)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                scrollState = menuScroll,
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                hours.forEach { hour ->
                    val isSelected = hour == selection
                    DropdownMenuItem(
                        modifier = Modifier.semantics { selected = isSelected },
                        text = {
                            Text(label(hour), fontWeight = if (hour == current) FontWeight.Bold else FontWeight.Normal)
                        },
                        trailingIcon = if (isSelected) {
                            { Icon(Icons.Outlined.Check, contentDescription = null, tint = accent) }
                        } else null,
                        onClick = {
                            expanded = false
                            onHourSelected(hour)
                        }
                    )
                }
            }
        }
        IconButton(onClick = { onHourSelected(hours[index + 1]) }, enabled = index >= 0 && index < hours.lastIndex) {
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.next_hour),
                tint = if (index >= 0 && index < hours.lastIndex) accent else MaterialTheme.colorScheme.outline
            )
        }
    }
}

private fun hourText(date: Date, timeZone: String?, is24Hour: Boolean, suffix: String): String {
    val tz = timeZone?.let { TimeZone.getTimeZone(it) } ?: TimeZone.getDefault()
    val locale = Locale.getDefault()
    val pattern = DateFormat.getBestDateTimePattern(locale, if (is24Hour) "HH" else "ha")
    val formatter = SimpleDateFormat(pattern, locale).apply { this.timeZone = tz }
    val text = formatter.format(date)
    return if (is24Hour && !text.any { !it.isDigit() }) text + suffix else text
}

internal fun nearestHour(hour: String?, hours: List<String>): String? {
    if (hour == null) return null
    if (hour in hours) return hour
    val target = hour.toIntOrNull() ?: return null
    return hours.minByOrNull { candidate -> candidate.toIntOrNull()?.let { kotlin.math.abs(it - target) } ?: Int.MAX_VALUE }
}
