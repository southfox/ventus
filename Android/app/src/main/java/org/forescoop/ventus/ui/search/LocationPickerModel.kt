package org.forescoop.ventus.ui.search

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

enum class LocationFilter { ALL, FAVORITES, MAP_SPOTS, DISCOVER }

sealed class PendingLocation {
    data class Saved(val location: SavedLocation) : PendingLocation()
    data class Favorite(val spot: SearchSpot) : PendingLocation()
    data class Result(val spot: SearchSpot) : PendingLocation()
    data class Place(val latitude: Double, val longitude: Double, val name: String, val detail: String) : PendingLocation()
    data object CurrentLocation : PendingLocation()

    val key: String
        get() = when (this) {
            is Saved -> location.key
            is Favorite -> LocationKeys.spot(spot.id)
            is Result -> LocationKeys.spot(spot.id)
            is Place -> LocationKeys.coordinate(latitude, longitude)
            CurrentLocation -> LocationKeys.CURRENT
        }

    val spotId: String?
        get() = when (this) {
            is Saved -> location.spotId
            is Favorite -> spot.id
            is Result -> spot.id
            else -> null
        }

    fun title(currentLocationTitle: String): String = when (this) {
        is Saved -> location.name
        is Favorite -> spot.name ?: "#${spot.id}"
        is Result -> spot.name ?: "#${spot.id}"
        is Place -> name
        CurrentLocation -> currentLocationTitle
    }

    val subtitle: String
        get() = when (this) {
            is Saved -> location.spotId?.let { id -> listOfNotNull(location.placeDescription, "#$id").joinToString(" · ") }
                ?: location.placeDescription
                ?: LocationKeys.coordinateText(location.latitude ?: 0.0, location.longitude ?: 0.0)
            is Favorite -> listOfNotNull(spot.country, "#${spot.id}").joinToString(" · ")
            is Result -> listOfNotNull(spot.country, "#${spot.id}").joinToString(" · ")
            is Place -> detail
            CurrentLocation -> ""
        }
}

sealed class PickerResult {
    data class Spot(val spotId: String) : PickerResult()
    data class Coordinate(val latitude: Double, val longitude: Double, val name: String?) : PickerResult()
    data object CurrentLocation : PickerResult()
}

enum class SavedStatus { FAVORITE, MAP_LOCATION, NEW }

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

    fun status(location: PendingLocation, favoriteIds: Set<String>, savedKeys: Set<String>): SavedStatus = when {
        location.spotId?.let { it in favoriteIds } == true -> SavedStatus.FAVORITE
        location.key in savedKeys -> SavedStatus.MAP_LOCATION
        else -> SavedStatus.NEW
    }

    fun matches(location: SavedLocation, query: String): Boolean =
        location.name.contains(query, ignoreCase = true) ||
            location.placeDescription.orEmpty().contains(query, ignoreCase = true) ||
            location.spotId == query

    fun matches(spot: SearchSpot, query: String): Boolean =
        spot.name.orEmpty().contains(query, ignoreCase = true) ||
            spot.country.orEmpty().contains(query, ignoreCase = true) ||
            spot.id == query

    fun visibleSaved(locations: List<SavedLocation>, isPro: Boolean): List<SavedLocation> =
        if (isPro) locations else locations.filter { it.spotId != null }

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
}
