//
//  SpotSearchViewModel.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.forescoop.ventus.analytics.AnalyticsEvent
import org.forescoop.ventus.analytics.AnalyticsLogging
import org.forescoop.ventus.analytics.log
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.domain.repository.WindguruRepository
import org.forescoop.ventus.ui.favorites.FavoritesOrder

data class SearchSpot(val id: String, val name: String?, val country: String?)

enum class SearchPhase { IDLE, TOO_SHORT, LOADING, RESULTS, EMPTY, ERROR }

data class SpotSearchState(
    val query: String = "",
    val phase: SearchPhase = SearchPhase.IDLE,
    val results: List<SearchSpot> = emptyList(),
    val favorites: List<SearchSpot> = emptyList(),
    val recents: List<SearchSpot> = emptyList(),
    val selected: SearchSpot? = null,
    val alsoSaveToFavorites: Boolean = false
) {
    val favoriteIds: Set<String> get() = favorites.map { it.id }.toSet()
    val canSaveSelection: Boolean get() = selected != null && selected.id !in favoriteIds
}

object SpotSearchRules {
    const val MIN_QUERY_LENGTH = 3
    const val RECENT_LIMIT = 8

    fun phaseFor(query: String): SearchPhase? = when {
        query.isBlank() -> SearchPhase.IDLE
        query.trim().length < MIN_QUERY_LENGTH && query.trim().toIntOrNull() == null -> SearchPhase.TOO_SHORT
        else -> null
    }

    fun addRecent(recents: List<SearchSpot>, spot: SearchSpot): List<SearchSpot> =
        (listOf(spot) + recents.filterNot { it.id == spot.id }).take(RECENT_LIMIT)
}

class SpotSearchViewModel(
    application: Application,
    private val analytics: AnalyticsLogging,
    private val repository: WindguruRepository
) : AndroidViewModel(application) {

    private val preferenceStore = PreferenceStore(application)
    private val gson = Gson()
    private val _state = MutableStateFlow(SpotSearchState())
    val state: StateFlow<SpotSearchState> = _state.asStateFlow()
    private var searchJob: Job? = null
    private val spotNames = mutableMapOf<String, SearchSpot>()

    init {
        viewModelScope.launch {
            combine(preferenceStore.getFavorites(), preferenceStore.getFavoriteOrder(), preferenceStore.getFavoriteNames()) { ids, order, names ->
                Triple(ids, order, names)
            }.collect { (ids, order, names) ->
                val favorites = FavoritesOrder.ordered(ids, order).map { id ->
                    val info = spotNames[id] ?: runCatching { repository.getSpotInfo(id) }.getOrNull()
                        ?.let { SearchSpot(id, it.spotName, it.country) }
                        ?.also { spotNames[id] = it }
                    SearchSpot(id, names[id] ?: info?.name, info?.country)
                }
                _state.update { it.copy(favorites = favorites) }
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(recents = readRecents()) }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        searchJob?.cancel()
        SpotSearchRules.phaseFor(query)?.let { phase ->
            _state.update { it.copy(phase = phase, results = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            runSearch(query.trim())
        }
    }

    fun retry() {
        val query = _state.value.query.trim()
        if (SpotSearchRules.phaseFor(query) != null) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch { runSearch(query) }
    }

    private suspend fun runSearch(query: String) {
        _state.update { it.copy(phase = SearchPhase.LOADING) }
        try {
            val spots = repository.searchSpots(query).spots.mapNotNull { owner ->
                owner.idSpot?.let { SearchSpot(it, owner.spotName, owner.country) }
            }
            analytics.log(AnalyticsEvent.SpotSearchPerformed(query, spots.size))
            _state.update { it.copy(phase = if (spots.isEmpty()) SearchPhase.EMPTY else SearchPhase.RESULTS, results = spots) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            analytics.recordException(e)
            _state.update { it.copy(phase = SearchPhase.ERROR, results = emptyList()) }
        }
    }

    fun select(spot: SearchSpot) {
        _state.update { it.copy(selected = if (it.selected?.id == spot.id) null else spot) }
    }

    fun setAlsoSaveToFavorites(value: Boolean) {
        _state.update { it.copy(alsoSaveToFavorites = value) }
    }

    fun toggleFavorite(spot: SearchSpot) {
        val isFavorite = spot.id in _state.value.favoriteIds
        viewModelScope.launch {
            if (isFavorite) preferenceStore.removeFavorite(spot.id) else preferenceStore.addFavorite(spot.id)
        }
    }

    fun removeRecent(spot: SearchSpot) {
        val recents = _state.value.recents.filterNot { it.id == spot.id }
        _state.update { it.copy(recents = recents) }
        viewModelScope.launch { preferenceStore.saveString(KEY_RECENTS, gson.toJson(recents)) }
    }

    fun clearRecents() {
        _state.update { it.copy(recents = emptyList()) }
        viewModelScope.launch { preferenceStore.saveString(KEY_RECENTS, "[]") }
    }

    fun confirm(): String? {
        val current = _state.value
        val spot = current.selected ?: return null
        viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
            if (current.alsoSaveToFavorites && current.canSaveSelection) preferenceStore.addFavorite(spot.id)
            val recents = SpotSearchRules.addRecent(readRecents(), spot)
            preferenceStore.saveString(KEY_RECENTS, gson.toJson(recents))
        }
        return spot.id
    }

    private suspend fun readRecents(): List<SearchSpot> {
        val raw = preferenceStore.getString(KEY_RECENTS).first() ?: return emptyList()
        return runCatching {
            gson.fromJson<List<SearchSpot>>(raw, object : TypeToken<List<SearchSpot>>() {}.type)
        }.getOrNull().orEmpty()
    }

    companion object {
        const val KEY_RECENTS = "recent_spot_searches"
    }
}
