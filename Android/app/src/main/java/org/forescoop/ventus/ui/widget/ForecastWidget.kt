package org.forescoop.ventus.ui.widget

import org.forescoop.ventus.ui.R as UiR
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.first
import org.forescoop.ventus.MainActivity
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.data.model.ForecastPrecipitationSettings
import org.forescoop.ventus.data.model.ForecastWidgetDay
import org.forescoop.ventus.data.model.PrecipitationMixMode
import org.forescoop.ventus.data.model.restrictedTo
import org.forescoop.ventus.data.model.withMix
import org.forescoop.ventus.data.model.ForecastWidgetEntry
import org.forescoop.ventus.data.model.ForecastWidgetHour
import org.forescoop.ventus.ui.common.ForecastSelection
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelSelection
import org.forescoop.ventus.ui.common.ForecastUnitPreferences
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WeatherColorScale
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.common.conditionDrawable
import org.forescoop.ventus.ui.common.formatWindDirection
import org.forescoop.ventus.ui.theme.SecondaryLabelDark
import org.forescoop.ventus.ui.theme.SecondaryLabelLight
import org.forescoop.ventus.ui.theme.VentusPalette

object ForecastWidgetUpdater {
    const val EXTRA_SPOT_ID = "org.forescoop.ventus.widget.SPOT_ID"
    val spotKey = ActionParameters.Key<String>(EXTRA_SPOT_ID)

    suspend fun refresh(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        if (manager.getGlanceIds(ForecastWidget::class.java).isNotEmpty()) ForecastWidget().updateAll(context)
        if (manager.getGlanceIds(MediumForecastWidget::class.java).isNotEmpty()) MediumForecastWidget().updateAll(context)
        if (manager.getGlanceIds(LargeForecastWidget::class.java).isNotEmpty()) LargeForecastWidget().updateAll(context)
    }
}

data class WidgetColors(
    val background: ColorProvider,
    val text: ColorProvider,
    val secondary: ColorProvider,
    val accent: ColorProvider,
    val divider: ColorProvider
) {
    companion object {
        fun from(palette: VentusPalette) = WidgetColors(
            background = ColorProvider(day = palette.background(false), night = palette.background(true)),
            text = ColorProvider(day = palette.primaryText(false), night = palette.primaryText(true)),
            secondary = if (palette.isSystem) ColorProvider(day = SecondaryLabelLight, night = SecondaryLabelDark)
            else ColorProvider(day = palette.primaryText(false).copy(alpha = 0.7f), night = palette.primaryText(true).copy(alpha = 0.7f)),
            accent = ColorProvider(day = palette.accent(false), night = palette.accent(true)),
            divider = ColorProvider(day = palette.primaryText(false).copy(alpha = 0.15f), night = palette.primaryText(true).copy(alpha = 0.2f))
        )
    }
}

enum class WidgetKind { SMALL, MEDIUM, LARGE }

class MediumForecastWidget : ForecastWidget(WidgetKind.MEDIUM)
class LargeForecastWidget : ForecastWidget(WidgetKind.LARGE)

open class ForecastWidget(private val kind: WidgetKind = WidgetKind.SMALL) : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as VentusApplication
        val provider = app.forecastProvider
        val prefs = PreferenceStore(context)
        val (spotId, place) = ForecastSelection.current(prefs)
        val windUnit = WindSpeedUnit.fromWindguruPreference(prefs.getString(PreferenceStore.KEY_WIND_UNIT).first()) ?: WindSpeedUnit.KNOTS
        val tempUnit = TemperatureUnit.fromWindguruPreference(prefs.getString(PreferenceStore.KEY_TEMP_UNIT).first()) ?: TemperatureUnit.CELSIUS
        val palette = VentusPalette.from(prefs.getString(PreferenceStore.KEY_THEME_TYPE).first())

        val entry = try {
            requireNotNull(place)
            val mixMode = PrecipitationMixMode.from(prefs.getString(ForecastPrecipitationSettings.KEY_MIX_MODE).first())
            val selectedModels = ForecastModelSelection.selection(prefs.getString(place.modelSelectionKey).first())
            val forecast = provider.forecast(ForecastLocation(place.latitude, place.longitude, place.name, country = place.country, spotId = place.spotId))
                .withMix(mixMode)
                .restrictedTo(selectedModels)
                .withMix(mixMode)
            val built = ForecastWidgetEntryBuilder.build(context, forecast, ForecastUnitPreferences(temperatureUnit = tempUnit, windSpeedUnit = windUnit))
            val name = place.name?.takeIf { it.isNotBlank() }
            val sourced = built.copy(sources = provider.sourceShortNames(selectedModels))
            if (name != null) sourced.copy(locationName = name, insight = sourced.insight.replace(sourced.locationName, name)) else sourced
        } catch (e: Exception) {
            ForecastWidgetEntry.placeholder.copy(errorMessage = context.getString(UiR.string.forecast_unavailable), spotId = spotId)
        }

        provideContent {
            GlanceTheme {
                ForecastWidgetContent(entry, WidgetColors.from(palette), kind)
            }
        }
    }
}

@Composable
fun ForecastWidgetContent(entry: ForecastWidgetEntry, colors: WidgetColors, kind: WidgetKind = WidgetKind.SMALL) {
    val open = entry.spotId?.let { actionStartActivity<MainActivity>(actionParametersOf(ForecastWidgetUpdater.spotKey to it)) }
        ?: actionStartActivity<MainActivity>()
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(colors.background)
            .clickable(open)
    ) {
        when {
            entry.errorMessage != null -> ErrorWidget(entry, colors)
            kind == WidgetKind.LARGE -> LargeWidget(entry, colors)
            kind == WidgetKind.MEDIUM -> MediumWidget(entry, colors)
            else -> SmallWidget(entry, colors)
        }
    }
}

@Composable
private fun ErrorWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(ImageProvider(org.forescoop.ventus.ui.R.drawable.ic_cond_cloud), null, GlanceModifier.size(28.dp), colorFilter = ColorFilter.tint(colors.secondary))
        Text(entry.errorMessage.orEmpty(), style = TextStyle(fontSize = 12.sp, color = colors.secondary))
    }
}

@Composable
private fun ConditionImage(symbol: String, size: androidx.compose.ui.unit.Dp, colors: WidgetColors) {
    Image(
        provider = ImageProvider(conditionDrawable(symbol)),
        contentDescription = null,
        modifier = GlanceModifier.size(size),
        colorFilter = ColorFilter.tint(colors.accent)
    )
}

@Composable
private fun TemperaturePill(text: String, celsius: Double, fontSize: Int) {
    Box(
        modifier = GlanceModifier
            .cornerRadius(8.dp)
            .background(ColorProvider(WeatherColorScale.temperatureColor(celsius)))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(text, maxLines = 1, style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold, color = ColorProvider(Color.Black)))
    }
}

@Composable
private fun Divider(colors: WidgetColors) {
    Box(modifier = GlanceModifier.fillMaxWidth().height(1.dp).background(colors.divider)) {}
}

@Composable
private fun PlaceTitle(entry: ForecastWidgetEntry, colors: WidgetColors, iconSize: androidx.compose.ui.unit.Dp, fontSize: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ConditionImage(entry.symbolName, iconSize, colors)
        Spacer(GlanceModifier.width(6.dp))
        Text(entry.locationName, maxLines = 1, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = fontSize.sp, color = colors.text))
    }
}

@Composable
private fun TemperatureWithRange(entry: ForecastWidgetEntry, colors: WidgetColors, fontSize: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TemperaturePill(entry.temperature, entry.temperatureCelsius, fontSize)
        if (entry.low != entry.high) {
            Spacer(GlanceModifier.width(4.dp))
            Column {
                Text("↓ ${entry.low}", maxLines = 1, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
                Text("↑ ${entry.high}", maxLines = 1, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
            }
        }
    }
}

private fun splitMeasurement(text: String): Pair<String, String?> {
    val parts = text.trim().split(Regex("\\s+"))
    val value = parts.firstOrNull()?.takeIf { it.isNotEmpty() } ?: return "—" to null
    return value to parts.drop(1).joinToString(" ").ifEmpty { null }
}

@Composable
private fun WindGusts(entry: ForecastWidgetEntry, colors: WidgetColors) {
    val context = LocalContext.current
    Column {
        WindLine(context.getString(R.string.overview_wind), formatWindDirection(entry.windDirectionDegrees, false), entry.wind, colors)
        WindLine(context.getString(R.string.overview_gusts), null, entry.gust, colors)
    }
}

@Composable
private fun WindLine(label: String, arrow: String?, measurement: String, colors: WidgetColors) {
    val (value, unit) = splitMeasurement(measurement)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, maxLines = 1, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
        Spacer(GlanceModifier.width(4.dp))
        arrow?.let {
            Text(it, maxLines = 1, style = TextStyle(fontSize = 13.sp, color = colors.secondary))
            Spacer(GlanceModifier.width(3.dp))
        }
        Text(value, maxLines = 1, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.text))
        unit?.let {
            Spacer(GlanceModifier.width(2.dp))
            Text(it, maxLines = 1, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
        }
    }
}

@Composable
private fun SymbolMetric(symbol: String, value: String, colors: WidgetColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(conditionDrawable(symbol)), null, GlanceModifier.size(12.dp), colorFilter = ColorFilter.tint(colors.secondary))
        Spacer(GlanceModifier.width(3.dp))
        Text(value, maxLines = 1, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.text))
    }
}

@Composable
private fun Header(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        PlaceTitle(entry, colors, 22.dp, 15)
        Spacer(GlanceModifier.height(4.dp))
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TemperatureWithRange(entry, colors, 20)
            Spacer(GlanceModifier.defaultWeight())
            WindGusts(entry, colors)
        }
    }
}

@Composable
private fun HourlyRow(hours: List<ForecastWidgetHour>, colors: WidgetColors, labelSize: Int = 11, iconSize: androidx.compose.ui.unit.Dp = 22.dp, temperatureSize: Int = 13) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        hours.forEach { hour ->
            Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(hour.label, maxLines = 1, style = TextStyle(fontSize = labelSize.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
                Spacer(GlanceModifier.height(3.dp))
                ConditionImage(hour.symbolName, iconSize, colors)
                Spacer(GlanceModifier.height(3.dp))
                Text(hour.temperature, maxLines = 1, style = TextStyle(fontSize = temperatureSize.sp, fontWeight = FontWeight.Bold, color = ColorProvider(WeatherColorScale.temperatureColor(hour.temperatureCelsius))))
            }
        }
    }
}

@Composable
private fun DailyRows(days: List<ForecastWidgetDay>, colors: WidgetColors, track: Float, compact: Boolean) {
    val low = days.minOfOrNull { it.lowValue } ?: 0.0
    val high = days.maxOfOrNull { it.highValue } ?: 1.0
    val span = (high - low).coerceAtLeast(1.0)
    val fontSize = if (compact) 10 else 11
    days.forEach { day ->
        Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = if (compact) 1.dp else 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(day.label, maxLines = 1, modifier = GlanceModifier.width(if (compact) 40.dp else 44.dp), style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Medium, color = colors.text))
            ConditionImage(day.symbolName, if (compact) 15.dp else 18.dp, colors)
            Spacer(GlanceModifier.width(4.dp))
            Text(day.low, maxLines = 1, modifier = GlanceModifier.width(28.dp), style = TextStyle(fontSize = fontSize.sp, color = colors.secondary))
            val start = ((day.lowValue - low) / span * track).toFloat().coerceIn(0f, track - 6f)
            val width = ((day.highValue - day.lowValue) / span * track).toFloat().coerceIn(6f, track - start)
            Box(modifier = GlanceModifier.width(track.dp).height(5.dp).cornerRadius(3.dp).background(colors.divider)) {
                Row {
                    Spacer(GlanceModifier.width(start.dp))
                    Box(
                        modifier = GlanceModifier.width(width.dp).height(5.dp).cornerRadius(3.dp)
                            .background(ColorProvider(WeatherColorScale.temperatureColor((day.lowValue + day.highValue) / 2)))
                    ) {}
                }
            }
            Text(day.high, maxLines = 1, modifier = GlanceModifier.width(30.dp).padding(start = 4.dp), style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold, color = colors.text))
            Spacer(GlanceModifier.defaultWeight())
            DayWind(day, colors, fontSize)
        }
    }
}

@Composable
private fun DayWind(day: ForecastWidgetDay, colors: WidgetColors, fontSize: Int) {
    val wind = day.wind ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(formatWindDirection(day.windDirectionDegrees, false), maxLines = 1, style = TextStyle(fontSize = (fontSize + 2).sp, color = colors.secondary))
        Spacer(GlanceModifier.width(3.dp))
        Text(splitMeasurement(wind).first, maxLines = 1, style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Medium, color = colors.text))
        day.gust?.let {
            Text(" / ${splitMeasurement(it).first}", maxLines = 1, style = TextStyle(fontSize = fontSize.sp, color = colors.secondary))
        }
    }
}

@Composable
private fun SourceLabel(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Text(entry.sources.joinToString("-"), maxLines = 1, style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
    }
}

@Composable
private fun SmallWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(12.dp)
            .semantics { contentDescription = "${entry.locationName}, ${entry.temperature}, ${entry.condition}" }
    ) {
        PlaceTitle(entry, colors, 18.dp, 14)
        Spacer(GlanceModifier.height(6.dp))
        TemperatureWithRange(entry, colors, 20)
        Text(entry.condition, maxLines = 1, style = TextStyle(fontSize = 12.sp, color = colors.text))
        Spacer(GlanceModifier.defaultWeight())
        HourlyRow(entry.hourly.take(3), colors, labelSize = 10, iconSize = 18.dp, temperatureSize = 12)
        Spacer(GlanceModifier.defaultWeight())
        WindLine(LocalContext.current.getString(R.string.overview_wind), formatWindDirection(entry.windDirectionDegrees, false), "${splitMeasurement(entry.wind).first}/${entry.gust}", colors)
        Spacer(GlanceModifier.height(2.dp))
        Row {
            SymbolMetric("cloud.rain.fill", entry.rain, colors)
            Spacer(GlanceModifier.width(8.dp))
            SymbolMetric("cloud.fill", entry.cloudCover, colors)
        }
    }
}

@Composable
private fun MediumWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(modifier = GlanceModifier.fillMaxSize().padding(14.dp)) {
        Header(entry, colors)
        Spacer(GlanceModifier.defaultWeight())
        HourlyRow(entry.hourly.take(6), colors, labelSize = 12, iconSize = 26.dp, temperatureSize = 15)
    }
}

@Composable
private fun LargeWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(modifier = GlanceModifier.fillMaxSize().padding(14.dp)) {
        Header(entry, colors)
        Spacer(GlanceModifier.height(10.dp))
        HourlyRow(entry.hourly.take(6), colors, labelSize = 12, iconSize = 24.dp, temperatureSize = 14)
        Spacer(GlanceModifier.height(10.dp))
        Divider(colors)
        Spacer(GlanceModifier.height(6.dp))
        DailyRows(entry.daily.drop(1).take(6), colors, track = 60f, compact = false)
        Spacer(GlanceModifier.defaultWeight())
        SourceLabel(entry, colors)
    }
}

class ForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ForecastWidget()
}

class MediumForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MediumForecastWidget()
}

class LargeForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LargeForecastWidget()
}
