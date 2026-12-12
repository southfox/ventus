package org.forescoop.ventus.wear

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

object WearSurfaces {
    fun requestUpdate(context: Context) {
        runCatching { TileService.getUpdater(context).requestUpdate(ForecastTileService::class.java) }
        listOf(WindComplicationService::class.java, TemperatureComplicationService::class.java, ForecastComplicationService::class.java).forEach { service ->
            runCatching {
                ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, service)).requestUpdateAll()
            }
        }
    }

    fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, WearActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
