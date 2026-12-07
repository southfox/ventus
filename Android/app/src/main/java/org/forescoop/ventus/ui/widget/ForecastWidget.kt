package org.forescoop.ventus.ui.widget

import org.forescoop.ventus.ui.R as UiR
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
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
import org.forescoop.ventus.data.model.WindguruFineTune
import org.forescoop.ventus.data.model.restrictedTo
import org.forescoop.ventus.data.model.withMix
import org.forescoop.ventus.data.model.ForecastWidgetEntry
import org.forescoop.ventus.data.model.ForecastWidgetHour
import org.forescoop.ventus.domain.repository.WindguruRepository
import org.forescoop.ventus.ui.common.ForecastUnitPreferences
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WeatherColorScale
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.common.conditionDrawable
import org.forescoop.ventus.ui.theme.SecondaryLabelDark
import org.forescoop.ventus.ui.theme.SecondaryLabelLight
import org.forescoop.ventus.ui.theme.VentusPalette

object ForecastWidgetUpdater {
    const val EXTRA_SPOT_ID = "org.forescoop.ventus.widget.SPOT_ID"
    val spotKey = ActionParameters.Key<String>(EXTRA_SPOT_ID)

    suspend fun refresh(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        if (manager.getGlanceIds(ForecastWidget::class.java).isNotEmpty()) ForecastWidget().updateAll(context)
    }
}

data class WidgetColors(
    val background: ColorProvider,
    val text: ColorProvider,
    val secondary: ColorProvider,
    val accent: ColorProvider
) {
    companion object {
        fun from(palette: VentusPalette) = WidgetColors(
            background = ColorProvider(day = palette.background(false), night = palette.background(true)),
            text = ColorProvider(day = palette.primaryText(false), night = palette.primaryText(true)),
            secondary = if (palette.isSystem) ColorProvider(day = SecondaryLabelLight, night = SecondaryLabelDark)
            else ColorProvider(day = palette.primaryText(false).copy(alpha = 0.7f), night = palette.primaryText(true).copy(alpha = 0.7f)),
            accent = ColorProvider(day = palette.accent(false), night = palette.accent(true))
        )
    }
}

class ForecastWidget : GlanceAppWidget() {

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val MEDIUM = DpSize(250.dp, 110.dp)
        private val LARGE = DpSize(250.dp, 250.dp)
        private val EXTRA_LARGE = DpSize(350.dp, 250.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE, EXTRA_LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as VentusApplication
        val repo = WindguruRepository(app.windguruService)
        val prefs = PreferenceStore(context)
        val spotId = prefs.getString("last_spot_id").first() ?: "64141"
        val windUnit = WindSpeedUnit.fromWindguruPreference(prefs.getString(PreferenceStore.KEY_WIND_UNIT).first()) ?: WindSpeedUnit.KNOTS
        val tempUnit = TemperatureUnit.fromWindguruPreference(prefs.getString(PreferenceStore.KEY_TEMP_UNIT).first()) ?: TemperatureUnit.CELSIUS
        val palette = VentusPalette.from(prefs.getString(PreferenceStore.KEY_THEME_TYPE).first())

        val entry = try {
            val username = app.accountManager.getUsername()?.takeIf { it.isNotBlank() }
            val password = username?.let { app.accountManager.getPassword()() }
            val fineTune = WindguruFineTune.load(app)
            val mixMode = PrecipitationMixMode.from(prefs.getString(ForecastPrecipitationSettings.KEY_MIX_MODE).first())
            val selectedModels = prefs.getString("selected_models_$spotId").first()
                ?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()
            val forecast = repo.getForecastAllModels(spotId, username, password)
                .withMix(fineTune, mixMode)
                .restrictedTo(selectedModels, fineTune)
                .withMix(fineTune, mixMode)
            val built = ForecastWidgetEntryBuilder.build(context, forecast, ForecastUnitPreferences(temperatureUnit = tempUnit, windSpeedUnit = windUnit))
            val name = prefs.getFavoriteNames().first()[spotId]
                ?: runCatching { repo.getSpotInfo(spotId).spotName }.getOrNull()?.takeIf { it.isNotBlank() }
            if (name != null) built.copy(locationName = name, insight = built.insight.replace(built.locationName, name)) else built
        } catch (e: Exception) {
            ForecastWidgetEntry.placeholder.copy(errorMessage = context.getString(UiR.string.forecast_unavailable), spotId = spotId)
        }

        provideContent {
            GlanceTheme {
                ForecastWidgetContent(entry, WidgetColors.from(palette))
            }
        }
    }
}

@Composable
fun ForecastWidgetContent(entry: ForecastWidgetEntry, colors: WidgetColors) {
    val size = LocalSize.current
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
            size.width >= 350.dp && size.height >= 250.dp -> ExtraLargeWidget(entry, colors)
            size.height >= 250.dp -> LargeWidget(entry, colors)
            size.width >= 250.dp -> MediumWidget(entry, colors)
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
        Text(text, style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold, color = ColorProvider(Color.Black)))
    }
}

@Composable
private fun SmallWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(12.dp)
            .semantics { contentDescription = "${entry.locationName}, ${entry.temperature}, ${entry.condition}" }
    ) {
        Text(entry.locationName, maxLines = 1, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.text))
        Spacer(GlanceModifier.defaultWeight())
        ConditionImage(entry.symbolName, 30.dp, colors)
        TemperaturePill(entry.temperature, entry.temperatureCelsius, 20)
        Text(entry.condition, maxLines = 1, style = TextStyle(fontSize = 11.sp, color = colors.text))
        Text("↑${entry.high} ↓${entry.low} · ${entry.wind}", maxLines = 1, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
    }
}

@Composable
private fun Header(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(entry.locationName, maxLines = 1, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.text))
            Text("${entry.condition} · ${entry.wind} ${entry.windDirection}", maxLines = 1, style = TextStyle(fontSize = 11.sp, color = colors.secondary))
            entry.updated?.let { Text(it, maxLines = 1, style = TextStyle(fontSize = 9.sp, color = colors.secondary)) }
        }
        ConditionImage(entry.symbolName, 28.dp, colors)
        Spacer(GlanceModifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            TemperaturePill(entry.temperature, entry.temperatureCelsius, 18)
            Text("↑${entry.high} ↓${entry.low}", style = TextStyle(fontSize = 10.sp, color = colors.secondary))
        }
    }
}

@Composable
private fun HourlyRow(hours: List<ForecastWidgetHour>, colors: WidgetColors) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        hours.forEach { hour ->
            Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(hour.label, maxLines = 1, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
                ConditionImage(hour.symbolName, 20.dp, colors)
                TemperaturePill(hour.temperature, hour.temperatureCelsius, 10)
            }
        }
    }
}

@Composable
private fun DailyRows(days: List<ForecastWidgetDay>, colors: WidgetColors) {
    val low = days.minOfOrNull { it.lowValue } ?: 0.0
    val high = days.maxOfOrNull { it.highValue } ?: 1.0
    val span = (high - low).coerceAtLeast(1.0)
    val track = 70f
    days.forEach { day ->
        Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(day.label, maxLines = 1, modifier = GlanceModifier.defaultWeight(), style = TextStyle(fontSize = 12.sp, color = colors.text))
            ConditionImage(day.symbolName, 18.dp, colors)
            Spacer(GlanceModifier.width(6.dp))
            Text(day.low, modifier = GlanceModifier.width(30.dp), style = TextStyle(fontSize = 11.sp, color = colors.secondary))
            val start = ((day.lowValue - low) / span * track).toFloat()
            val width = ((day.highValue - day.lowValue) / span * track).toFloat().coerceAtLeast(6f)
            Row(modifier = GlanceModifier.width(track.dp)) {
                Spacer(GlanceModifier.width(start.dp))
                Box(
                    modifier = GlanceModifier.width(width.dp).height(6.dp).cornerRadius(3.dp)
                        .background(ColorProvider(WeatherColorScale.temperatureColor((day.lowValue + day.highValue) / 2)))
                ) {}
            }
            Text(day.high, modifier = GlanceModifier.width(30.dp).padding(start = 4.dp), style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.text))
        }
    }
}

@Composable
private fun MediumWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
        Header(entry, colors)
        Spacer(GlanceModifier.defaultWeight())
        HourlyRow(entry.hourly.take(5), colors)
    }
}

@Composable
private fun LargeWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
        Header(entry, colors)
        Spacer(GlanceModifier.height(8.dp))
        HourlyRow(entry.hourly.take(6), colors)
        Spacer(GlanceModifier.height(6.dp))
        DailyRows(entry.daily.take(4), colors)
        Spacer(GlanceModifier.height(4.dp))
        Text(entry.insight, maxLines = 2, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
        Spacer(GlanceModifier.defaultWeight())
        Attribution(colors)
    }
}

@Composable
private fun Attribution(colors: WidgetColors) {
    Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Text(
            LocalContext.current.getString(R.string.about_powered_by),
            maxLines = 1,
            style = TextStyle(fontSize = 9.sp, color = colors.secondary)
        )
    }
}

@Composable
private fun ExtraLargeWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    val context = LocalContext.current
    Column(modifier = GlanceModifier.fillMaxSize().padding(14.dp)) {
        Header(entry, colors)
        Spacer(GlanceModifier.height(8.dp))
        HourlyRow(entry.hourly.take(6), colors)
        Spacer(GlanceModifier.height(8.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Column(modifier = GlanceModifier.defaultWeight()) { DailyRows(entry.daily.take(5), colors) }
            Spacer(GlanceModifier.width(12.dp))
            Column(modifier = GlanceModifier.width(120.dp)) {
                Metric(context.getString(R.string.widget_gusts), entry.gust, colors)
                Metric(context.getString(UiR.string.humidity), entry.humidity, colors)
                Metric(context.getString(R.string.cloud_cover), entry.cloudCover, colors)
                Metric(context.getString(UiR.string.pressure), entry.pressure, colors)
                Spacer(GlanceModifier.height(4.dp))
                Text(context.getString(R.string.overview), style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.text))
                Text(entry.insight, maxLines = 4, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        Attribution(colors)
    }
}

@Composable
private fun Metric(label: String, value: String, colors: WidgetColors) {
    Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, maxLines = 1, modifier = GlanceModifier.defaultWeight(), style = TextStyle(fontSize = 10.sp, color = colors.secondary))
        Text(value, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.text))
    }
}

class ForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ForecastWidget()
}
