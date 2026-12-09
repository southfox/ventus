package org.forescoop.ventus.wear

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.forescoop.ventus.data.remote.openmeteo.ForecastLocations
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit

data class WearSpot(val id: String, val name: String)

internal data class WearLocationSelection(val spots: List<WearSpot>, val selectedId: String) {
    companion object {
        fun restore(spots: List<WearSpot>, selectedId: String?): WearLocationSelection {
            val known = spots.filter {
                ForecastLocations.city(it.id) != null || ForecastLocations.coordinate(it.id) != null
            }.ifEmpty { listOf(WearStore.DEFAULT_SPOT) }
            return WearLocationSelection(known, selectedId?.takeIf { id -> known.any { it.id == id } } ?: known.first().id)
        }
    }
}

class WearStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val locationSelection: WearLocationSelection
        get() {
            val spots = prefs.getString(KEY_SPOTS, null)
                ?.let { runCatching { gson.fromJson<List<WearSpot>>(it, object : TypeToken<List<WearSpot>>() {}.type) }.getOrNull() }
                .orEmpty()
            return WearLocationSelection.restore(spots, prefs.getString(KEY_SELECTED, null))
        }

    var spots: List<WearSpot>
        get() = locationSelection.spots
        set(value) = prefs.edit { putString(KEY_SPOTS, gson.toJson(value)) }

    var selectedId: String
        get() = locationSelection.selectedId
        set(value) = prefs.edit { putString(KEY_SELECTED, value) }

    var windUnit: WindSpeedUnit
        get() = prefs.getString(KEY_WIND, null)?.let { name -> WindSpeedUnit.entries.firstOrNull { it.name == name } } ?: WindSpeedUnit.KNOTS
        set(value) = prefs.edit { putString(KEY_WIND, value.name) }

    var temperatureUnit: TemperatureUnit
        get() = prefs.getString(KEY_TEMPERATURE, null)?.let { name -> TemperatureUnit.entries.firstOrNull { it.name == name } } ?: TemperatureUnit.CELSIUS
        set(value) = prefs.edit { putString(KEY_TEMPERATURE, value.name) }

    companion object {
        const val PREFS = "wear_forecast"
        private const val KEY_SPOTS = "spots"
        private const val KEY_SELECTED = "selected_spot"
        private const val KEY_WIND = "wind_unit"
        private const val KEY_TEMPERATURE = "temperature_unit"
        val DEFAULT_SPOT = WearSpot("bariloche", "Bariloche")
    }
}
