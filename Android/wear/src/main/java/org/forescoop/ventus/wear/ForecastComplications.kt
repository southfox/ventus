package org.forescoop.ventus.wear

import android.content.Context
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.common.conditionDrawable

private fun plain(text: String) = PlainComplicationText.Builder(text).build()

private val sampleSnapshot = WearSnapshot(
    spotId = WearStore.DEFAULT_SPOT.id,
    spotName = "Tarifa",
    fetchedAtMillis = 0,
    hours = listOf(WearSnapshotHour("Sat 14:00", "14:00", 14.0, 20.0, 270.0, "W", 18.0, "cloud.sun.fill"))
)

object ComplicationContent {
    const val MAX_WIND_KNOTS = 40f

    fun wind(context: Context, type: ComplicationType, snapshot: WearSnapshot, unit: WindSpeedUnit): ComplicationData? {
        val hour = snapshot.current ?: return null
        val wind = windText(hour.windKnots, unit)
        val gust = windText(hour.gustKnots, unit)
        val direction = hour.directionName ?: "--"
        val description = plain(
            snapshot.spotName + ". " + context.getString(R.string.wear_wind_description, wind, unit.label, gust, direction)
        )
        val image = MonochromaticImage.Builder(Icon.createWithResource(context, org.forescoop.ventus.core.R.drawable.ic_cond_wind)).build()
        val tap = WearSurfaces.openApp(context)
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(plain(wind), description)
                .setTitle(plain(direction))
                .setMonochromaticImage(image)
                .setTapAction(tap)
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                plain(context.getString(R.string.wear_complication_wind_long, wind, unit.label, direction, gust)),
                description
            )
                .setTitle(plain(snapshot.spotName))
                .setMonochromaticImage(image)
                .setTapAction(tap)
                .build()
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = (hour.windKnots ?: 0.0).toFloat().coerceIn(0f, MAX_WIND_KNOTS),
                min = 0f,
                max = MAX_WIND_KNOTS,
                contentDescription = description
            )
                .setText(plain(wind))
                .setTitle(plain(direction))
                .setMonochromaticImage(image)
                .setTapAction(tap)
                .build()
            else -> null
        }
    }

    fun temperature(context: Context, type: ComplicationType, snapshot: WearSnapshot, unit: TemperatureUnit): ComplicationData? {
        val hour = snapshot.current ?: return null
        val value = temperatureText(hour.temperatureCelsius, unit)
        val description = plain("${snapshot.spotName}. $value")
        val image = MonochromaticImage.Builder(Icon.createWithResource(context, conditionDrawable(hour.symbolName))).build()
        val tap = WearSurfaces.openApp(context)
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(plain(value), description)
                .setMonochromaticImage(image)
                .setTapAction(tap)
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(plain("${snapshot.spotName} $value"), description)
                .setMonochromaticImage(image)
                .setTapAction(tap)
                .build()
            else -> null
        }
    }
}

class WindComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        ComplicationContent.wind(this, type, sampleSnapshot, WearStore(this).windUnit)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val snapshot = WearForecastSource.freshSnapshot(this) ?: return NoDataComplicationData()
        return ComplicationContent.wind(this, request.complicationType, snapshot, WearStore(this).windUnit) ?: NoDataComplicationData()
    }
}

class TemperatureComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        ComplicationContent.temperature(this, type, sampleSnapshot, WearStore(this).temperatureUnit)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val snapshot = WearForecastSource.freshSnapshot(this) ?: return NoDataComplicationData()
        return ComplicationContent.temperature(this, request.complicationType, snapshot, WearStore(this).temperatureUnit) ?: NoDataComplicationData()
    }
}
