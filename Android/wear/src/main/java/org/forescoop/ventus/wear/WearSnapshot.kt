package org.forescoop.ventus.wear

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.withMix
import org.forescoop.ventus.data.remote.openmeteo.ForecastLocations
import org.forescoop.ventus.data.remote.openmeteo.OpenMeteoException
import org.forescoop.ventus.data.remote.openmeteo.OpenMeteoModel
import org.forescoop.ventus.data.remote.openmeteo.OpenMeteoRepository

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
    val hours: List<WearSnapshotHour>,
    val account: String? = null
) {
    fun belongsTo(accountKey: String): Boolean = (account ?: "") == accountKey

    val current: WearSnapshotHour? get() = hours.firstOrNull()

    fun isFresh(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - fetchedAtMillis in 0 until MAX_AGE_MILLIS

    companion object {
        const val MAX_AGE_MILLIS = 30 * 60 * 1000L

        fun from(
            forecast: SpotForecast,
            spotId: String,
            fetchedAtMillis: Long = System.currentTimeMillis(),
            account: String = "",
            limit: Int = 8
        ): WearSnapshot =
            WearSnapshot(
                account = account,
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
    private val repository by lazy { OpenMeteoRepository() }

    fun accountKey(context: Context): String = WearAccount.credentials(context)?.first.orEmpty()

    suspend fun forecast(
        context: Context,
        spotId: String,
        account: Pair<String, String>? = WearAccount.credentials(context)
    ): SpotForecast = withContext(Dispatchers.IO) {
        val city = ForecastLocations.city(spotId)
        val (latitude, longitude) = ForecastLocations.coordinate(spotId)
            ?: city?.let { it.latitude to it.longitude }
            ?: throw OpenMeteoException(null, "No coordinates for $spotId")
        val name = city?.name ?: WearStore(context).spots.firstOrNull { it.id == spotId }?.name?.takeIf { it.isNotBlank() }
        repository.forecast(latitude, longitude, name, city?.region, spotId, OpenMeteoModel.defaultModels).withMix()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(WearStore.PREFS, Context.MODE_PRIVATE).edit { remove(KEY_SNAPSHOT) }
        WearSurfaces.requestUpdate(context)
    }

    suspend fun searchPlaces(query: String) = repository.searchPlaces(query, java.util.Locale.getDefault().language)

    fun snapshot(context: Context): WearSnapshot? =
        context.getSharedPreferences(WearStore.PREFS, Context.MODE_PRIVATE).getString(KEY_SNAPSHOT, null)
            ?.let { runCatching { gson.fromJson(it, WearSnapshot::class.java) }.getOrNull() }
            ?.takeIf { it.belongsTo(accountKey(context)) }

    @Synchronized
    fun save(context: Context, snapshot: WearSnapshot) {
        if (!isCurrent(context, snapshot)) return
        context.getSharedPreferences(WearStore.PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_SNAPSHOT, gson.toJson(snapshot))
        }
        WearSurfaces.requestUpdate(context)
    }

    fun isCurrent(context: Context, snapshot: WearSnapshot): Boolean =
        snapshot.belongsTo(accountKey(context)) && snapshot.spotId == WearStore(context).selectedId

    fun selectedSnapshot(context: Context): WearSnapshot? =
        snapshot(context)?.takeIf { it.spotId == WearStore(context).selectedId }

    suspend fun freshSnapshot(context: Context): WearSnapshot? {
        val spotId = WearStore(context).selectedId
        val stored = snapshot(context)
        if (stored != null && stored.spotId == spotId && stored.isFresh()) return stored
        val account = WearAccount.credentials(context)
        val accountKey = account?.first.orEmpty()
        return try {
            val fresh = WearSnapshot.from(forecast(context, spotId, account), spotId, account = accountKey)
            if (!isCurrent(context, fresh)) return selectedSnapshot(context)
            fresh.also { save(context, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            selectedSnapshot(context)
        }
    }
}
