package org.forescoop.ventus.ui.favorites

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.domain.repository.WindguruRepository

data class FavoriteItem(
    val id: String,
    val spotName: String?,
    val country: String?,
    val customName: String?
) {
    val displayName: String get() = customName ?: spotName ?: "#$id"
}

data class FavoritesUiState(
    val items: List<FavoriteItem> = emptyList(),
    val selectedId: String? = null,
    val isLoading: Boolean = true
)

class FavoritesViewModel(
    application: Application,
    private val repository: WindguruRepository
) : AndroidViewModel(application) {

    private val store = PreferenceStore(application)
    private val spotInfo = MutableStateFlow<Map<String, Pair<String?, String?>>>(emptyMap())
    private val loading = MutableStateFlow(true)

    val uiState: StateFlow<FavoritesUiState> = combine(
        combine(store.getFavorites(), store.getFavoriteOrder(), store.getFavoriteNames()) { ids, order, names -> Triple(ids, order, names) },
        spotInfo,
        store.getString(LAST_SPOT_KEY),
        loading
    ) { (ids, order, names), info, selected, isLoading ->
        FavoritesUiState(
            items = FavoritesOrder.ordered(ids, order).map { id ->
                FavoriteItem(id, info[id]?.first, info[id]?.second, names[id])
            },
            selectedId = selected,
            isLoading = isLoading && ids.any { it !in info }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FavoritesUiState())

    init {
        viewModelScope.launch {
            store.getFavorites().collect { ids ->
                ids.filterNot { it in spotInfo.value }.forEach { id ->
                    val info = runCatching { repository.getSpotInfo(id) }.getOrNull()
                    spotInfo.value = spotInfo.value + (id to (info?.spotName to info?.country))
                }
                loading.value = false
            }
        }
    }

    fun move(from: Int, to: Int) {
        val ids = uiState.value.items.map { it.id }
        viewModelScope.launch { store.saveFavoriteOrder(FavoritesOrder.move(ids, from, to)) }
    }

    fun rename(id: String, name: String?) {
        viewModelScope.launch {
            store.saveFavoriteNames(FavoritesOrder.rename(store.getFavoriteNames().first(), id, name))
        }
    }

    fun remove(id: String) {
        viewModelScope.launch {
            store.removeFavorite(id)
            store.saveFavoriteNames(store.getFavoriteNames().first() - id)
        }
    }

    companion object {
        const val LAST_SPOT_KEY = "last_spot_id"
    }
}
