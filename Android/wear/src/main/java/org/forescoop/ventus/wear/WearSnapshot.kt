package org.forescoop.ventus.wear

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.WindguruFineTune
import org.forescoop.ventus.data.model.withMix
import org.forescoop.ventus.data.remote.RetrofitClient
import org.forescoop.ventus.domain.repository.WindguruRepository

data class WearSnapshotHour(
    val label: String,
    val time: String,
    val windKnots: Double?,
    val gustKnots: Double?,
    val directionDegrees: Double?,
    val directionName: String?,
    val temperatureCelsius: Double?,
    val symbolName: String
)

data class WearSnapshot(
    val spotId: String,
    val spotName: String,
    val fetchedAtMillis: Long,
    val hours: List<WearSnapshotHour>
) {
    val current: WearSnapshotHour? get() = hours.firstOrNull()

    fun isFresh(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - fetchedAtMillis in 0 until MAX_AGE_MILLIS

    companion object {
        const val MAX_AGE_MILLIS = 30 * 60 * 1000L

        fun from(forecast: SpotForecast, spotId: String, fetchedAtMillis: Long = System.currentTimeMillis(), limit: Int = 8): WearSnapshot =
            WearSnapshot(
                spotId = spotId,
                spotName = forecast.locationDisplayName(),
                fetchedAtMillis = fetchedAtMillis,
                hours = forecast.upcomingHours(limit).map {
                    WearSnapshotHour(
                        label = forecast.hourLabel(it.hour),
                        time = forecast.hourLabel(it.hour, skeleton = "jm"),
                        windKnots = it.windKnots,
                        gustKnots = it.gustKnots,
                        directionDegrees = it.directionDegrees,
                        directionName = it.directionName,
                        temperatureCelsius = it.temperatureCelsius,
                        symbolName = it.symbolName
                    )
                }
            )
    }
}

object WearForecastSource {
    private const val KEY_SNAPSHOT = "snapshot"
    private val gson = Gson()
    private val repository by lazy { WindguruRepository(RetrofitClient().windguruService) }

    suspend fun forecast(context: Context, spotId: String): SpotForecast = withContext(Dispatchers.IO) {
        val account = WearAccount.credentials(context)
        repository.getForecastAllModels(spotId, account?.first, account?.second).withMix(WindguruFineTune.load(context.applicationContext))
    }

    fun clear(context: Context) {
        context.getSharedPreferences(WearStore.PREFS, Context.MODE_PRIVATE).edit { remove(KEY_SNAPSHOT) }
        WearSurfaces.requestUpdate(context)
    }

    suspend fun searchSpots(query: String) = withContext(Dispatchers.IO) { repository.searchSpots(query) }

    fun snapshot(context: Context): WearSnapshot? =
        context.getSharedPreferences(WearStore.PREFS, Context.MODE_PRIVATE).getString(KEY_SNAPSHOT, null)
            ?.let { runCatching { gson.fromJson(it, WearSnapshot::class.java) }.getOrNull() }

    fun save(context: Context, snapshot: WearSnapshot) {
        context.getSharedPreferences(WearStore.PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_SNAPSHOT, gson.toJson(snapshot))
        }
        WearSurfaces.requestUpdate(context)
    }

    suspend fun freshSnapshot(context: Context): WearSnapshot? {
        val spotId = WearStore(context).selectedId
        val stored = snapshot(context)
        if (stored != null && stored.spotId == spotId && stored.isFresh()) return stored
        return try {
            WearSnapshot.from(forecast(context, spotId), spotId).also { save(context, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            stored?.takeIf { it.spotId == spotId }
        }
    }
}
