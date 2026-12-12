package org.forescoop.ventus.wear

import androidx.compose.ui.graphics.toArgb
import org.forescoop.ventus.ui.common.WeatherColorScale
import org.forescoop.ventus.ui.common.formatWindDirection

import android.content.Context
import androidx.concurrent.futures.SuspendToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture

class ForecastTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        SuspendToFutureAdapter.launchFuture {
            val snapshot = WearForecastSource.freshSnapshot(this@ForecastTileService)
            val layout = layout(this@ForecastTileService, snapshot)
            TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setFreshnessIntervalMillis(WearSnapshot.MAX_AGE_MILLIS)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
                .build()
        }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        SuspendToFutureAdapter.launchFuture {
            ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build()
        }

    companion object {
        private const val RESOURCES_VERSION = "1"
        private const val PRIMARY = 0xFF8AB4F8.toInt()
        private const val ON_SURFACE = 0xFFFFFFFF.toInt()
        private const val SECONDARY = 0xFFBDC1C6.toInt()

        fun layout(context: Context, snapshot: WearSnapshot?): LayoutElementBuilders.LayoutElement {
            val store = WearStore(context)
            val windUnit = store.windUnit
            val temperatureUnit = store.temperatureUnit
            val column = LayoutElementBuilders.Column.Builder()
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            val current = snapshot?.current
            if (snapshot == null || current == null) {
                column.addContent(text(context.getString(R.string.app_name), 16f, PRIMARY, bold = true))
                column.addContent(spacer(6f))
                column.addContent(text(context.getString(R.string.wear_tile_empty), 13f, SECONDARY, maxLines = 3))
            } else {
                column.addContent(text(snapshot.spotName, 13f, SECONDARY))
                column.addContent(
                    LayoutElementBuilders.Row.Builder()
                        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                        .addContent(text(temperatureText(current.temperatureCelsius, temperatureUnit), 30f, temperatureColor(current.temperatureCelsius), bold = true))
                        .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(8f)).build())
                        .addContent(
                            LayoutElementBuilders.Column.Builder()
                                .addContent(text("${formatWindDirection(current.directionDegrees, false)} ${windText(current.windKnots, windUnit)} ${windUnit.label}", 13f, ON_SURFACE, bold = true))
                                .addContent(text(context.getString(R.string.wear_tile_gusts, windText(current.gustKnots, windUnit)), 11f, SECONDARY))
                                .build()
                        )
                        .build()
                )
                column.addContent(spacer(8f))
                val next = LayoutElementBuilders.Row.Builder()
                snapshot.hours.drop(1).take(4).forEachIndexed { index, hour ->
                    if (index > 0) next.addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(8f)).build())
                    next.addContent(
                        LayoutElementBuilders.Column.Builder()
                            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                            .addContent(text(hour.time, 10f, SECONDARY))
                            .addContent(text(temperatureText(hour.temperatureCelsius, temperatureUnit), 14f, temperatureColor(hour.temperatureCelsius), bold = true))
                            .addContent(text(windText(hour.windKnots, windUnit), 10f, SECONDARY))
                            .build()
                    )
                }
                column.addContent(next.build())
                column.addContent(spacer(4f))
                column.addContent(text(context.getString(R.string.wear_attribution), 10f, SECONDARY))
            }
            val open = ActionBuilders.LaunchAction.Builder()
                .setAndroidActivity(
                    ActionBuilders.AndroidActivity.Builder()
                        .setPackageName(context.packageName)
                        .setClassName(WearActivity::class.java.name)
                        .build()
                )
                .build()
            return LayoutElementBuilders.Box.Builder()
                .setWidth(expand())
                .setHeight(expand())
                .setModifiers(
                    ModifiersBuilders.Modifiers.Builder()
                        .setClickable(ModifiersBuilders.Clickable.Builder().setId("open").setOnClick(open).build())
                        .setSemantics(
                            ModifiersBuilders.Semantics.Builder()
                                .setContentDescription(description(context, snapshot))
                                .build()
                        )
                        .build()
                )
                .addContent(column.build())
                .build()
        }

        private fun description(context: Context, snapshot: WearSnapshot?): String {
            val current = snapshot?.current ?: return context.getString(R.string.wear_tile_empty)
            val store = WearStore(context)
            return snapshot.spotName + ". " + context.getString(
                R.string.wear_wind_description,
                windText(current.windKnots, store.windUnit),
                store.windUnit.label,
                windText(current.gustKnots, store.windUnit),
                current.directionName ?: "--"
            ) + ". " + temperatureText(current.temperatureCelsius, store.temperatureUnit)
        }

        private fun temperatureColor(celsius: Double?): Int =
            celsius?.let { WeatherColorScale.temperatureColor(it).toArgb() } ?: ON_SURFACE

        private fun spacer(height: Float) = LayoutElementBuilders.Spacer.Builder().setHeight(dp(height)).build()

        private fun text(value: String, size: Float, color: Int, bold: Boolean = false, maxLines: Int = 1) =
            LayoutElementBuilders.Text.Builder()
                .setText(value)
                .setMaxLines(maxLines)
                .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
                .setFontStyle(
                    LayoutElementBuilders.FontStyle.Builder()
                        .setSize(sp(size))
                        .setColor(argb(color))
                        .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL)
                        .build()
                )
                .build()
    }
}
