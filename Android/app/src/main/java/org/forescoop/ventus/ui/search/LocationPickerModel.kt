package org.forescoop.ventus.ui.search

import org.forescoop.ventus.data.remote.openmeteo.ForecastLocations
import java.util.Locale

data class SearchSpot(val id: String, val name: String?, val country: String?)

data class SavedLocation(
    val name: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val spotId: String? = null,
    val placeDescription: String? = null
) {
    val key: String
        get() = spotId?.let { LocationKeys.spot(it) }
            ?: LocationKeys.coordinate(latitude ?: 0.0, longitude ?: 0.0)
}

enum class LocationFilter { ALL, MAP_SPOTS, DISCOVER }

sealed class PendingLocation {
    data class Saved(val location: SavedLocation) : PendingLocation()
    data class Place(val latitude: Double, val longitude: Double, val name: String, val detail: String) : PendingLocation()
    data object CurrentLocation : PendingLocation()

    val key: String
        get() = when (this) {
            is Saved -> location.key
            is Place -> LocationKeys.coordinate(latitude, longitude)
            CurrentLocation -> LocationKeys.CURRENT
        }

    val spotId: String?
        get() = when (this) {
            is Saved -> location.spotId
            else -> null
        }

    fun title(currentLocationTitle: String): String = when (this) {
        is Saved -> location.name
        is Place -> name
        CurrentLocation -> currentLocationTitle
    }

    val subtitle: String
        get() = when (this) {
            is Saved -> location.spotId?.let { id -> listOfNotNull(location.placeDescription, "#$id").joinToString(" · ") }
                ?: location.placeDescription
                ?: LocationKeys.coordinateText(location.latitude ?: 0.0, location.longitude ?: 0.0)
            is Place -> detail
            CurrentLocation -> ""
        }
}

sealed class PickerResult {
    data class Spot(val spotId: String) : PickerResult()
    data class Coordinate(val latitude: Double, val longitude: Double, val name: String?) : PickerResult()
    data object CurrentLocation : PickerResult()
}

enum class SavedStatus { MAP_LOCATION, NEW }

object LocationKeys {
    const val CURRENT = "current"

    fun spot(id: String) = "spot:$id"

    fun coordinate(latitude: Double, longitude: Double) =
        "coord:" + String.format(Locale.US, "%.4f,%.4f", latitude, longitude)

    fun coordinateText(latitude: Double, longitude: Double) =
        String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
}

object LocationPickerRules {
    const val MIN_REMOTE_QUERY = 2
    const val PLACE_LIMIT = 5

    fun isNumeric(query: String) = query.isNotEmpty() && query.all { it.isDigit() }

    fun runsRemoteSearch(query: String) = query.length >= MIN_REMOTE_QUERY && !isNumeric(query)

    fun status(location: PendingLocation, savedKeys: Set<String>): SavedStatus = when {
        location.key in savedKeys -> SavedStatus.MAP_LOCATION
        else -> SavedStatus.NEW
    }

    fun matches(location: SavedLocation, query: String): Boolean =
        location.name.contains(query, ignoreCase = true) ||
            location.placeDescription.orEmpty().contains(query, ignoreCase = true) ||
            location.spotId == query

    fun adding(locations: List<SavedLocation>, location: SavedLocation): List<SavedLocation> =
        locations.filterNot { it.key == location.key } + location

    fun moving(locations: List<SavedLocation>, from: Int, to: Int): List<SavedLocation> {
        if (from !in locations.indices || to !in locations.indices) return locations
        val list = locations.toMutableList()
        list.add(to, list.removeAt(from))
        return list
    }

    fun migratingRecents(saved: List<SavedLocation>, recents: List<SearchSpot>): List<SavedLocation> =
        recents.fold(saved) { list, spot ->
            if (list.any { it.spotId == spot.id }) list
            else list + SavedLocation(name = spot.name ?: "#${spot.id}", spotId = spot.id, placeDescription = spot.country)
        }

    fun migratingFavorites(saved: List<SavedLocation>, ids: List<String>, names: Map<String, String>): List<SavedLocation> =
        ids.fold(saved) { list, id ->
            if (list.any { it.spotId == id }) return@fold list
            val city = ForecastLocations.city(id)
            list + SavedLocation(
                name = names[id] ?: city?.name ?: "#$id",
                latitude = city?.latitude,
                longitude = city?.longitude,
                spotId = id,
                placeDescription = city?.region
            )
        }
}
