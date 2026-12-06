//
//  SpotSearchViewModel.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.search

import android.app.Application
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.forescoop.ventus.analytics.AnalyticsEvent
import org.forescoop.ventus.analytics.AnalyticsLogging
import org.forescoop.ventus.analytics.log
import org.forescoop.ventus.data.AccountManager
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.domain.repository.WindguruRepository
import org.forescoop.ventus.ui.favorites.FavoritesOrder
import kotlin.coroutines.resume

data class SpotSearchState(
    val query: String = "",
    val filter: LocationFilter = LocationFilter.ALL,
    val spotResults: List<SearchSpot> = emptyList(),
    val spotsQuery: String = "",
    val placeResults: List<PendingLocation.Place> = emptyList(),
    val placesQuery: String = "",
    val searchingSpots: Boolean = false,
    val searchingPlaces: Boolean = false,
    val loading: Boolean = false,
    val favorites: List<SearchSpot> = emptyList(),
    val favoritesLoaded: Boolean = false,
    val savedLocations: List<SavedLocation> = emptyList(),
    val pending: PendingLocation? = null,
    val current: PendingLocation? = null,
    val saveNew: Boolean = false,
    val isPro: Boolean = false,
    val error: String? = null
) {
    val trimmedQuery: String get() = query.trim()
    val isSearching: Boolean get() = trimmedQuery.isNotEmpty()
    val favoriteIds: Set<String> get() = favorites.map { it.id }.toSet()
    val visibleSaved: List<SavedLocation> get() = LocationPickerRules.visibleSaved(savedLocations, isPro)
    val savedKeys: Set<String> get() = visibleSaved.map { it.key }.toSet()
    val shownInBar: PendingLocation? get() = pending ?: current
    val selectedKey: String? get() = (pending ?: current)?.key

    fun status(location: PendingLocation): SavedStatus = LocationPickerRules.status(location, favoriteIds, savedKeys)

    val discoveredSpots: List<SearchSpot>
        get() {
            if (spotsQuery != trimmedQuery) return emptyList()
            val known = savedKeys + favoriteIds.map { LocationKeys.spot(it) }
            return spotResults.filterNot { LocationKeys.spot(it.id) in known }
        }

    val discoveredPlaces: List<PendingLocation.Place>
        get() = if (placesQuery == trimmedQuery) placeResults else emptyList()

    val canSaveNew: Boolean
        get() {
            val location = pending ?: return false
            if (status(location) != SavedStatus.NEW) return false
            return location is PendingLocation.Result || (location is PendingLocation.Place && isPro)
        }
}

class SpotSearchViewModel(
    application: Application,
    private val analytics: AnalyticsLogging,
    private val repository: WindguruRepository,
    private val accountManager: AccountManager
) : AndroidViewModel(application) {

    private val preferenceStore = PreferenceStore(application)
    private val gson = Gson()
    private val _state = MutableStateFlow(SpotSearchState())
    val state: StateFlow<SpotSearchState> = _state.asStateFlow()
    private var searchJob: Job? = null
    private val spotNames = mutableMapOf<String, SearchSpot>()
    private val coordinates = mutableMapOf<String, Pair<Double, Double>>()

    init {
        viewModelScope.launch {
            combine(preferenceStore.getFavorites(), preferenceStore.getFavoriteOrder(), preferenceStore.getFavoriteNames()) { ids, order, names ->
                Triple(ids, order, names)
            }.collect { (ids, order, names) ->
                val favorites = FavoritesOrder.ordered(ids, order).map { id ->
                    val info = spotInfo(id)
                    SearchSpot(id, names[id] ?: info?.name, info?.country)
                }
                _state.update { it.copy(favorites = favorites, favoritesLoaded = true) }
            }
        }
        viewModelScope.launch {
            accountManager.isPro.collect { pro -> _state.update { it.copy(isPro = pro) } }
        }
        viewModelScope.launch {
            _state.update { it.copy(savedLocations = loadSavedLocations()) }
        }
    }

    fun setCurrent(spotId: String?, latitude: Double?, longitude: Double?, name: String?, country: String? = null) {
        val location = when {
            spotId != null && spotId != "0" -> {
                val saved = _state.value.savedLocations.firstOrNull { it.spotId == spotId }
                saved?.let { PendingLocation.Saved(it) }
                    ?: _state.value.favorites.firstOrNull { it.id == spotId }?.let { PendingLocation.Favorite(it) }
                    ?: PendingLocation.Saved(SavedLocation(name = name ?: "#$spotId", spotId = spotId, placeDescription = country))
            }
            latitude != null && longitude != null -> {
                val key = LocationKeys.coordinate(latitude, longitude)
                _state.value.savedLocations.firstOrNull { it.key == key }?.let { PendingLocation.Saved(it) }
                    ?: PendingLocation.Place(latitude, longitude, name ?: "", "")
            }
            else -> null
        }
        _state.update { it.copy(current = location) }
    }

    fun setFilter(filter: LocationFilter) {
        _state.update { it.copy(filter = filter) }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, error = null) }
        searchJob?.cancel()
        val term = query.trim()
        if (!LocationPickerRules.runsRemoteSearch(term)) {
            _state.update { it.copy(searchingSpots = false, searchingPlaces = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            runSearch(term)
        }
    }

    fun submit() {
        val term = _state.value.trimmedQuery
        if (LocationPickerRules.isNumeric(term)) {
            openSpotId()
            return
        }
        if (!LocationPickerRules.runsRemoteSearch(term)) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch { runSearch(term) }
    }

    private suspend fun runSearch(term: String) {
        _state.update { it.copy(searchingSpots = true, searchingPlaces = true) }
        val spots = viewModelScope.launch { searchSpots(term) }
        val places = viewModelScope.launch { searchPlaces(term) }
        spots.join()
        places.join()
    }

    private suspend fun searchSpots(term: String) {
        try {
            val spots = repository.searchSpots(term).spots.mapNotNull { owner ->
                owner.idSpot?.let { SearchSpot(it, owner.spotName, owner.country) }
            }
            analytics.log(AnalyticsEvent.SpotSearchPerformed(term, spots.size))
            _state.update { if (it.trimmedQuery == term) it.copy(spotResults = spots, spotsQuery = term, searchingSpots = false) else it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            analytics.recordException(e)
            _state.update {
                if (it.trimmedQuery == term) it.copy(spotResults = emptyList(), spotsQuery = term, searchingSpots = false, error = errorText(e)) else it
            }
        }
    }

    private suspend fun searchPlaces(term: String) {
        val places = geocode(term).map { address ->
            val name = address.featureName?.takeUnless { it.isBlank() || it.all(Char::isDigit) } ?: address.locality ?: term
            val subtitle = listOfNotNull(address.locality, address.adminArea, address.countryName)
                .filter { it != name }
                .distinct()
                .joinToString(", ")
            PendingLocation.Place(address.latitude, address.longitude, name, subtitle)
        }
        _state.update { if (it.trimmedQuery == term) it.copy(placeResults = places, placesQuery = term, searchingPlaces = false) else it }
    }

    @Suppress("DEPRECATION")
    private suspend fun geocode(term: String): List<Address> {
        val context = getApplication<Application>()
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(context)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocationName(term, LocationPickerRules.PLACE_LIMIT, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (continuation.isActive) continuation.resume(addresses.toList())
                        }

                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) continuation.resume(emptyList())
                        }
                    })
                }
            } else {
                withContext(Dispatchers.IO) { geocoder.getFromLocationName(term, LocationPickerRules.PLACE_LIMIT).orEmpty() }
            }
        }.getOrDefault(emptyList()).filter { it.hasLatitude() && it.hasLongitude() }
    }

    fun openSpotId() {
        val id = _state.value.trimmedQuery
        if (!LocationPickerRules.isNumeric(id)) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val info = spotInfo(id)
            _state.update {
                if (info == null) it.copy(loading = false, error = getApplication<Application>().getString(org.forescoop.ventus.R.string.no_spots_found))
                else it.copy(loading = false).choosing(PendingLocation.Result(info))
            }
        }
    }

    fun choose(location: PendingLocation) {
        _state.update { it.copy(error = null).choosing(location) }
    }

    private fun SpotSearchState.choosing(location: PendingLocation): SpotSearchState =
        copy(pending = location, saveNew = if (location.key != pending?.key) false else saveNew)

    fun setSaveNew(value: Boolean) {
        _state.update { it.copy(saveNew = value) }
    }

    fun confirm(): PickerResult? {
        val current = _state.value
        val location = current.pending ?: return null
        val saves = current.saveNew && current.canSaveNew
        return when (location) {
            is PendingLocation.Saved -> location.location.spotId?.let { PickerResult.Spot(it) }
                ?: PickerResult.Coordinate(location.location.latitude ?: 0.0, location.location.longitude ?: 0.0, location.location.name)
            is PendingLocation.Favorite -> PickerResult.Spot(location.spot.id)
            is PendingLocation.Result -> {
                if (saves) persist { preferenceStore.addFavorite(location.spot.id) }
                PickerResult.Spot(location.spot.id)
            }
            is PendingLocation.Place -> {
                if (saves) {
                    val saved = SavedLocation(location.name, location.latitude, location.longitude, placeDescription = location.detail.ifBlank { null })
                    updateSaved(LocationPickerRules.adding(current.savedLocations, saved))
                }
                PickerResult.Coordinate(location.latitude, location.longitude, location.name)
            }
            PendingLocation.CurrentLocation -> PickerResult.CurrentLocation
        }
    }

    fun removeFavorite(spot: SearchSpot) {
        persist { preferenceStore.removeFavorite(spot.id) }
    }

    fun moveToFavorites(location: SavedLocation) {
        val id = location.spotId ?: return
        persist { preferenceStore.addFavorite(id) }
        updateSaved(_state.value.savedLocations.filterNot { it.key == location.key })
    }

    fun rename(location: SavedLocation, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        updateSaved(_state.value.savedLocations.map { if (it.key == location.key) it.copy(name = trimmed) else it })
    }

    fun delete(location: SavedLocation) {
        updateSaved(_state.value.savedLocations.filterNot { it.key == location.key })
        _state.update { if (it.pending?.key == location.key) it.copy(pending = null) else it }
    }

    fun move(location: SavedLocation, offset: Int) {
        val list = _state.value.savedLocations
        val from = list.indexOfFirst { it.key == location.key }
        updateSaved(LocationPickerRules.moving(list, from, from + offset))
    }

    suspend fun coordinate(location: PendingLocation): Pair<Double, Double>? = when (location) {
        is PendingLocation.Place -> location.latitude to location.longitude
        is PendingLocation.Saved -> location.location.latitude?.let { lat -> location.location.longitude?.let { lat to it } }
            ?: location.location.spotId?.let { spotCoordinate(it) }
        else -> location.spotId?.let { spotCoordinate(it) }
    }

    private suspend fun spotCoordinate(id: String): Pair<Double, Double>? {
        coordinates[id]?.let { return it }
        spotInfo(id)
        return coordinates[id]
    }

    private suspend fun spotInfo(id: String): SearchSpot? {
        spotNames[id]?.let { return it }
        val info = runCatching { repository.getSpotInfo(id) }.getOrNull() ?: return null
        if (info.latitude != 0.0 || info.longitude != 0.0) coordinates[id] = info.latitude to info.longitude
        return SearchSpot(id, info.spotName, info.country).also { spotNames[id] = it }
    }

    private fun updateSaved(locations: List<SavedLocation>) {
        _state.update { it.copy(savedLocations = locations) }
        persist { preferenceStore.saveString(KEY_SAVED_LOCATIONS, gson.toJson(locations)) }
    }

    private fun persist(block: suspend () -> Unit) {
        viewModelScope.launch(NonCancellable) { block() }
    }

    private suspend fun loadSavedLocations(): List<SavedLocation> {
        val saved = preferenceStore.getString(KEY_SAVED_LOCATIONS).first()?.let { raw ->
            runCatching { gson.fromJson<List<SavedLocation>>(raw, object : TypeToken<List<SavedLocation>>() {}.type) }.getOrNull()
        }.orEmpty().filter { it.spotId != null || (it.latitude != null && it.longitude != null) }
        val recentsRaw = preferenceStore.getString(KEY_RECENTS).first() ?: return saved
        val recents = runCatching {
            gson.fromJson<List<SearchSpot>>(recentsRaw, object : TypeToken<List<SearchSpot>>() {}.type)
        }.getOrNull().orEmpty().filter { it.id.isNotBlank() }
        val migrated = LocationPickerRules.migratingRecents(saved, recents)
        preferenceStore.saveString(KEY_SAVED_LOCATIONS, gson.toJson(migrated))
        preferenceStore.remove(KEY_RECENTS)
        return migrated
    }

    private fun errorText(e: Exception): String =
        getApplication<Application>().getString(org.forescoop.ventus.R.string.search_failed)

    companion object {
        const val KEY_RECENTS = "recent_spot_searches"
        const val KEY_SAVED_LOCATIONS = "saved_map_locations"
    }
}
