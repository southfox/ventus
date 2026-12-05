//
//  ForecastDaylightSummary.kt
//  Ventus
//

package org.forescoop.ventus.ui.common

import org.forescoop.ventus.ui.R as UiR
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.ForecastMoonCalendar
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing
import java.util.Date

@Composable
fun ForecastDaylightSummary(forecast: SpotForecast, selectedHour: String? = null, modifier: Modifier = Modifier, horizontalInset: androidx.compose.ui.unit.Dp = VentusSpacing.screenHorizontal) {
    val context = LocalContext.current
    val sunrise = forecast.sunrise ?: return
    val sunset = forecast.sunset ?: return
    val accent = MaterialTheme.colorScheme.primary
    val moon = ForecastMoonCalendar.info(forecast, forecast.forecastDate(selectedHour) ?: Date())

    if (LocalDensity.current.fontScale >= 1.3f) {
        val rows = buildList {
            add(Triple(UiR.drawable.ic_sunrise, stringResource(R.string.sunrise), sunrise))
            add(Triple(UiR.drawable.ic_sunset, stringResource(R.string.sunset), sunset))
            if (moon != null) {
                add(Triple(moonPhaseIcon(moon.symbolName), stringResource(moon.phaseNameResId), moon.illuminationText))
                moon.moonrise?.let { add(Triple(UiR.drawable.ic_moonrise, stringResource(R.string.moonrise), ForecastDateFormatter.formatHour(context, it, forecast.tz))) }
                moon.moonset?.let { add(Triple(UiR.drawable.ic_moonset, stringResource(R.string.moonset), ForecastDateFormatter.formatHour(context, it, forecast.tz))) }
            }
        }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalInset, vertical = VentusSpacing.s)
                .background(accent.copy(alpha = 0.10f), VentusShapes.card)
                .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                .semantics { testTag = "forecast.daylight" }
        ) {
            rows.forEachIndexed { index, (icon, caption, value) ->
                if (index > 0) HorizontalDivider(color = accent.copy(alpha = 0.25f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = VentusSpacing.s)
                        .semantics(mergeDescendants = true) {}
                ) {
                    Icon(painterResource(icon), contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(VentusSpacing.m))
                    Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(VentusSpacing.s))
                    Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
                }
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset, vertical = VentusSpacing.s)
            .background(accent.copy(alpha = 0.10f), VentusShapes.card)
            .padding(horizontal = 6.dp, vertical = VentusSpacing.m)
            .height(IntrinsicSize.Min)
            .semantics(mergeDescendants = true) { testTag = "forecast.daylight" },
        verticalAlignment = Alignment.Top
    ) {
        DaylightItem(UiR.drawable.ic_sunrise, sunrise, stringResource(R.string.sunrise))
        DaylightSeparator()
        DaylightItem(UiR.drawable.ic_sunset, sunset, stringResource(R.string.sunset))
        if (moon != null) {
            DaylightSeparator()
            Column(
                modifier = Modifier.weight(1.2f).padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    painter = painterResource(moonPhaseIcon(moon.symbolName)),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(moon.phaseNameResId),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Text(
                    text = moon.illuminationText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            moon.moonrise?.let {
                DaylightSeparator()
                DaylightItem(UiR.drawable.ic_moonrise, ForecastDateFormatter.formatHour(context, it, forecast.tz), stringResource(R.string.moonrise))
            }
            moon.moonset?.let {
                DaylightSeparator()
                DaylightItem(UiR.drawable.ic_moonset, ForecastDateFormatter.formatHour(context, it, forecast.tz), stringResource(R.string.moonset))
            }
        }
    }
}

@Composable
private fun RowScope.DaylightItem(iconId: Int, value: String, caption: String) {
    Column(
        modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            painter = painterResource(iconId),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun DaylightSeparator() {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .padding(vertical = 6.dp)
            .width(1.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    )
}

private fun moonPhaseIcon(symbolName: String): Int = when (symbolName) {
    "moonphase.new.moon" -> UiR.drawable.ic_moon_new
    "moonphase.waxing.crescent" -> UiR.drawable.ic_moon_waxing_crescent
    "moonphase.first.quarter" -> UiR.drawable.ic_moon_first_quarter
    "moonphase.waxing.gibbous" -> UiR.drawable.ic_moon_waxing_gibbous
    "moonphase.full.moon" -> UiR.drawable.ic_moon_full
    "moonphase.waning.gibbous" -> UiR.drawable.ic_moon_waning_gibbous
    "moonphase.last.quarter" -> UiR.drawable.ic_moon_last_quarter
    "moonphase.waning.crescent" -> UiR.drawable.ic_moon_waning_crescent
    else -> UiR.drawable.ic_moon_new
}
