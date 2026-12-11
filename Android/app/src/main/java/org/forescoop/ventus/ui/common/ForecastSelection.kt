package org.forescoop.ventus.ui.common

import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.data.location.ForecastLocations
import org.forescoop.ventus.ui.dashboard.SelectedCoordinate
import org.forescoop.ventus.ui.search.SavedLocation
import org.forescoop.ventus.ui.search.SpotSearchViewModel

data class SelectedPlace(
    val latitude: Double,
    val longitude: Double,
    val name: String?,
    val country: String?,
    val spotId: String
) {
    val modelSelectionKey: String
        get() = "selected_models_${spotId.ifBlank { "coordinate" }}"
}

object ForecastSelection {
    const val KEY_LAST_SPOT = "last_spot_id"
    const val KEY_LAST_COORDINATE = "last_coordinate"
    const val DEFAULT_SPOT = "bariloche"
    private val gson = Gson()

    suspend fun spot(store: PreferenceStore, spotId: String): SelectedPlace? {
        ForecastLocations.coordinate(spotId)?.let { (lat, lon) -> return SelectedPlace(lat, lon, null, null, spotId) }
        val saved = store.getString(SpotSearchViewModel.KEY_SAVED_LOCATIONS).first()?.let { raw ->
            runCatching { gson.fromJson(raw, Array<SavedLocation>::class.java).toList() }.getOrNull()
        }.orEmpty().firstOrNull { it.spotId == spotId && it.latitude != null && it.longitude != null }
        if (saved != null) return SelectedPlace(saved.latitude!!, saved.longitude!!, saved.name, saved.placeDescription, spotId)
        return ForecastLocations.city(spotId)?.let { SelectedPlace(it.latitude, it.longitude, it.name, it.localizedRegion, spotId) }
    }

    suspend fun knownSpotId(store: PreferenceStore, spotId: String?): String =
        spotId?.takeIf { spot(store, it) != null } ?: DEFAULT_SPOT

    suspend fun lastCoordinate(store: PreferenceStore): SelectedCoordinate? =
        store.getString(KEY_LAST_COORDINATE).first()
            ?.let { runCatching { gson.fromJson(it, SelectedCoordinate::class.java) }.getOrNull() }

    suspend fun current(store: PreferenceStore): Pair<String, SelectedPlace?> {
        lastCoordinate(store)?.let {
            val id = ForecastLocations.coordinateId(it.latitude, it.longitude)
            return id to SelectedPlace(it.latitude, it.longitude, it.name, null, id)
        }
        val stored = store.getString(KEY_LAST_SPOT).first()
        stored?.let { id -> spot(store, id)?.let { return id to it } }
        return DEFAULT_SPOT to spot(store, DEFAULT_SPOT)
    }
}
