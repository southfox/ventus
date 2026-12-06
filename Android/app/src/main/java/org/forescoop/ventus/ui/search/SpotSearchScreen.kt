//
//  SpotSearchScreen.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.search

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.domain.repository.WindguruRepository
import org.forescoop.ventus.ui.common.ContextMenuAction
import org.forescoop.ventus.ui.common.ContextMenuArea
import org.forescoop.ventus.ui.common.LambdaViewModelFactory

private val FavoriteTint = Color(0xFFFF9500)

@Composable
private fun rememberSpotSearchViewModel(): SpotSearchViewModel {
    val application = LocalContext.current.applicationContext as VentusApplication
    return viewModel(factory = LambdaViewModelFactory {
        SpotSearchViewModel(
            application,
            application.analytics,
            WindguruRepository(application.windguruService),
            application.accountManager
        )
    })
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun SpotSearchScreen(
    viewModel: SpotSearchViewModel = rememberSpotSearchViewModel(),
    currentForecast: SpotForecast? = null,
    onResult: (PickerResult) -> Unit,
    onNavigateBack: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsState()
    var showsManage by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SavedLocation?>(null) }
    var wantsCurrentLocation by remember { mutableStateOf(false) }
    val currentLocationTitle = stringResource(R.string.picker_current_location)
    val noMapPosition = stringResource(R.string.picker_no_map_position)
    val locationPermission = rememberPermissionState(android.Manifest.permission.ACCESS_COARSE_LOCATION)

    LaunchedEffect(currentForecast?.idSpot, currentForecast?.latitude, currentForecast?.longitude, state.favoritesLoaded, state.savedLocations.size) {
        val forecast = currentForecast ?: return@LaunchedEffect
        val isCoordinate = forecast.idSpot.isNullOrBlank() || forecast.idSpot == "0"
        viewModel.setCurrent(
            spotId = forecast.idSpot.takeUnless { isCoordinate },
            latitude = forecast.latitude.takeIf { isCoordinate },
            longitude = forecast.longitude.takeIf { isCoordinate },
            name = forecast.locationDisplayName(),
            country = forecast.country
        )
    }
    LaunchedEffect(locationPermission.status.isGranted, wantsCurrentLocation) {
        if (wantsCurrentLocation && locationPermission.status.isGranted) {
            wantsCurrentLocation = false
            viewModel.choose(PendingLocation.CurrentLocation)
        }
    }

    fun choose(location: PendingLocation) {
        keyboardController?.hide()
        viewModel.choose(location)
    }

    fun showOnMap(location: PendingLocation) {
        scope.launch {
            val coordinate = viewModel.coordinate(location)
            if (coordinate == null) {
                android.widget.Toast.makeText(context, noMapPosition, android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            val label = Uri.encode(location.title(currentLocationTitle))
            val uri = "geo:${coordinate.first},${coordinate.second}?q=${coordinate.first},${coordinate.second}($label)".toUri()
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        }
    }

    fun useCurrentLocation() {
        if (locationPermission.status.isGranted) {
            choose(PendingLocation.CurrentLocation)
        } else {
            wantsCurrentLocation = true
            locationPermission.launchPermissionRequest()
        }
    }

    fun commit() {
        val result = viewModel.confirm()
        if (result == null) onNavigateBack() else onResult(result)
    }

    val actions = RowActions(
        isSelected = { it.key == state.selectedKey },
        isFavorite = { state.status(it) == SavedStatus.FAVORITE },
        onChoose = ::choose,
        onMap = ::showOnMap,
        currentLocationTitle = currentLocationTitle
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.picker_choose_location)) },
                navigationIcon = {
                    TextButton(onClick = onNavigateBack) { Text(stringResource(R.string.picker_cancel)) }
                },
                actions = {
                    org.forescoop.ventus.ui.guide.GuideButton(org.forescoop.ventus.ui.guide.GuideChapter.LOCATIONS)
                }
            )
        },
        bottomBar = {
            AnimatedVisibility(visible = state.shownInBar != null) {
                state.shownInBar?.let { shown ->
                    ConfirmationBar(state, shown, currentLocationTitle, viewModel::setSaveNew, ::commit)
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize().imePadding()) {
            TextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text(stringResource(R.string.picker_search_prompt)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.submit(); keyboardController?.hide() }),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                }
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { FilterRow(state.filter, viewModel::setFilter) }
                if (state.isSearching) {
                    searchResults(state, actions, viewModel)
                } else {
                    browseContent(state, actions, viewModel, ::useCurrentLocation, onManage = { showsManage = true }, onRename = { renaming = it })
                }
                if (state.loading) {
                    item {
                        ProgressLabel(stringResource(if (state.isSearching) R.string.picker_searching_spots else R.string.picker_finding_location))
                    }
                }
                val error = state.error
                if (error != null && state.shownInBar == null) {
                    item { ErrorLabel(error) }
                }
            }
        }
    }

    if (showsManage) {
        ManageSheet(state, viewModel, onRename = { renaming = it }, onDismiss = { showsManage = false })
    }
    renaming?.let { location ->
        RenameDialog(location, onSave = { viewModel.rename(location, it); renaming = null }, onDismiss = { renaming = null })
    }
}

private class RowActions(
    val isSelected: (PendingLocation) -> Boolean,
    val isFavorite: (PendingLocation) -> Boolean,
    val onChoose: (PendingLocation) -> Unit,
    val onMap: (PendingLocation) -> Unit,
    val currentLocationTitle: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterRow(filter: LocationFilter, onChange: (LocationFilter) -> Unit) {
    val labels = listOf(
        LocationFilter.ALL to R.string.picker_filter_all,
        LocationFilter.FAVORITES to R.string.picker_filter_favorites,
        LocationFilter.MAP_SPOTS to R.string.picker_filter_map_spots,
        LocationFilter.DISCOVER to R.string.picker_filter_discover
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = filter == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                icon = {}
            ) { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

private fun LazyListScope.browseContent(
    state: SpotSearchState,
    actions: RowActions,
    viewModel: SpotSearchViewModel,
    onCurrentLocation: () -> Unit,
    onManage: () -> Unit,
    onRename: (SavedLocation) -> Unit
) {
    when (state.filter) {
        LocationFilter.DISCOVER -> {
            item { QuickActions(state.isPro, onCurrentLocation) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Public, contentDescription = null)
                        Text(stringResource(R.string.picker_discover_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        stringResource(R.string.picker_discover_detail),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        LocationFilter.ALL -> {
            item { QuickActions(state.isPro, onCurrentLocation) }
            savedContent(state, actions, viewModel, onManage, onRename)
        }
        LocationFilter.FAVORITES, LocationFilter.MAP_SPOTS -> savedContent(state, actions, viewModel, onManage, onRename)
    }
}

private fun LazyListScope.savedContent(
    state: SpotSearchState,
    actions: RowActions,
    viewModel: SpotSearchViewModel,
    onManage: () -> Unit,
    onRename: (SavedLocation) -> Unit
) {
    val locations = if (state.filter == LocationFilter.FAVORITES) emptyList() else state.visibleSaved
    val favorites = if (state.filter == LocationFilter.MAP_SPOTS) emptyList() else state.favorites
    item {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            val count = locations.size + favorites.size
            Text(
                pluralStringResource(R.plurals.picker_saved_count, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onManage) { Text(stringResource(R.string.picker_manage), fontWeight = FontWeight.SemiBold) }
        }
    }
    if (locations.isNotEmpty()) {
        item { PickerSectionHeader(stringResource(R.string.picker_map_locations), Icons.Outlined.Place, locations.size) }
        items(locations, key = { "saved:" + it.key }) { location ->
            val pending = PendingLocation.Saved(location)
            LocationRow(
                pending, Icons.Outlined.Place, actions, grouped = false,
                menu = savedLocationMenu(location, viewModel, onRename)
            )
        }
    }
    if (state.filter != LocationFilter.MAP_SPOTS && !state.favoritesLoaded) {
        item { ProgressLabel(stringResource(R.string.picker_loading_favorites)) }
    } else if (favorites.isNotEmpty()) {
        item { PickerSectionHeader(stringResource(R.string.picker_favorites), Icons.Outlined.StarOutline, favorites.size) }
        items(favorites, key = { "favorite:" + it.id }) { spot ->
            LocationRow(
                PendingLocation.Favorite(spot), Icons.Outlined.StarOutline, actions, grouped = false,
                menu = listOf(removeFavoriteAction(spot, viewModel))
            )
        }
    } else if (locations.isEmpty()) {
        item { NoMatches() }
    }
}

private fun LazyListScope.searchResults(state: SpotSearchState, actions: RowActions, viewModel: SpotSearchViewModel) {
    val query = state.trimmedQuery
    val includesLocal = state.filter != LocationFilter.DISCOVER
    val includesRemote = state.filter == LocationFilter.ALL || state.filter == LocationFilter.DISCOVER
    val saved = if (includesLocal && state.filter != LocationFilter.FAVORITES) {
        state.visibleSaved.filter { LocationPickerRules.matches(it, query) }.map { PendingLocation.Saved(it) }
    } else emptyList()
    val favorites = if (includesLocal && state.filter != LocationFilter.MAP_SPOTS) {
        state.favorites.filter { LocationPickerRules.matches(it, query) }.map { PendingLocation.Favorite(it) }
    } else emptyList()
    val local: List<PendingLocation> = saved + favorites
    val remoteSpots = if (includesRemote) state.discoveredSpots.map { PendingLocation.Result(it) } else emptyList()
    val places = if (includesRemote) state.discoveredPlaces else emptyList()
    val loadsSpots = includesRemote && state.searchingSpots
    val loadsPlaces = includesRemote && state.searchingPlaces
    val numeric = includesRemote && LocationPickerRules.isNumeric(query)

    if (numeric) {
        item { PickerSectionHeader(stringResource(R.string.picker_spot_id), Icons.Outlined.Tag, null) }
        item {
            Surface(
                onClick = viewModel::openSpotId,
                enabled = !state.loading,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp)) {
                    Icon(Icons.Outlined.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.picker_open_spot, query), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    if (local.isNotEmpty()) {
        val title = when (state.filter) {
            LocationFilter.FAVORITES -> R.string.picker_favorites
            LocationFilter.MAP_SPOTS -> R.string.picker_map_locations
            else -> R.string.picker_your_locations
        }
        item { PickerSectionHeader(stringResource(title), Icons.Outlined.BookmarkBorder, local.size) }
        item { GroupedRows(local, actions) }
    }
    if (loadsSpots || remoteSpots.isNotEmpty()) {
        item { PickerSectionHeader(stringResource(R.string.picker_windguru_spots), Icons.Outlined.Public, remoteSpots.size, loadsSpots) }
        if (remoteSpots.isNotEmpty()) item { GroupedRows(remoteSpots, actions) }
    }
    if (loadsPlaces || places.isNotEmpty()) {
        item { PickerSectionHeader(stringResource(R.string.picker_geographic_places), Icons.Outlined.PinDrop, places.size, loadsPlaces) }
        if (places.isNotEmpty()) item { GroupedRows(places, actions) }
    }
    if (local.isEmpty() && remoteSpots.isEmpty() && places.isEmpty() && !loadsSpots && !loadsPlaces && !state.loading && !numeric) {
        item { NoMatches() }
    }
}

@Composable
private fun QuickActions(isPro: Boolean, onCurrentLocation: () -> Unit) {
    if (isPro) {
        Surface(
            onClick = onCurrentLocation,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
                Icon(Icons.Outlined.MyLocation, contentDescription = null)
                Text(stringResource(R.string.picker_current_location), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    stringResource(R.string.picker_use_gps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Text(
            stringResource(R.string.picker_free_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PickerSectionHeader(title: String, icon: ImageVector, count: Int?, isLoading: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else if (count != null) {
            Text("$count", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun symbolFor(location: PendingLocation): ImageVector = when (location) {
    is PendingLocation.Saved -> Icons.Outlined.Place
    is PendingLocation.Favorite -> Icons.Outlined.StarOutline
    is PendingLocation.Result -> Icons.Outlined.Public
    is PendingLocation.Place -> Icons.Outlined.PinDrop
    PendingLocation.CurrentLocation -> Icons.Outlined.MyLocation
}

@Composable
private fun GroupedRows(locations: List<PendingLocation>, actions: RowActions) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f), shape)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), shape)
            .clip(shape)
    ) {
        locations.forEachIndexed { index, location ->
            LocationRow(location, symbolFor(location), actions, grouped = true)
            if (index < locations.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 48.dp))
        }
    }
}

@Composable
private fun LocationRow(
    location: PendingLocation,
    symbol: ImageVector,
    actions: RowActions,
    grouped: Boolean,
    menu: List<ContextMenuAction> = emptyList()
) {
    val isSelected = actions.isSelected(location)
    val isFavorite = actions.isFavorite(location)
    val title = location.title(actions.currentLocationTitle)
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(14.dp)
    val container = when {
        grouped && isSelected -> Modifier.background(accent.copy(alpha = 0.14f))
        grouped -> Modifier
        else -> Modifier
            .background(if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f), shape)
            .border(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), shape)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().then(container).heightIn(min = 60.dp)
    ) {
        ContextMenuArea(actions = menu, onClick = { actions.onChoose(location) }, modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = 12.dp)
                    .semantics(mergeDescendants = true) { selected = isSelected }
            ) {
                Icon(
                    if (isFavorite) Icons.Outlined.StarOutline else symbol,
                    contentDescription = null,
                    tint = if (isFavorite) FavoriteTint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        location.subtitle.ifEmpty { " " },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSelected) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (location != PendingLocation.CurrentLocation) {
            IconButton(onClick = { actions.onMap(location) }) {
                Icon(Icons.Outlined.Map, contentDescription = stringResource(R.string.picker_show_on_map, title), tint = accent)
            }
        }
    }
}

@Composable
private fun savedLocationMenu(location: SavedLocation, viewModel: SpotSearchViewModel, onRename: (SavedLocation) -> Unit): List<ContextMenuAction> =
    listOfNotNull(
        ContextMenuAction(stringResource(R.string.picker_rename), Icons.Outlined.Edit) { onRename(location) },
        if (location.spotId != null) ContextMenuAction(stringResource(R.string.picker_move_to_favorites), Icons.Outlined.StarOutline) {
            viewModel.moveToFavorites(location)
        } else null,
        ContextMenuAction(stringResource(R.string.picker_delete), Icons.Outlined.Delete, destructive = true) { viewModel.delete(location) }
    )

@Composable
private fun removeFavoriteAction(spot: SearchSpot, viewModel: SpotSearchViewModel) =
    ContextMenuAction(stringResource(R.string.picker_remove_favorite), Icons.Outlined.StarOutline, destructive = true) {
        viewModel.removeFavorite(spot)
    }

@Composable
private fun ConfirmationBar(
    state: SpotSearchState,
    location: PendingLocation,
    currentLocationTitle: String,
    onSaveNew: (Boolean) -> Unit,
    onDone: () -> Unit
) {
    val status = state.status(location)
    val caption = when {
        status != SavedStatus.NEW -> R.string.picker_selected_location
        location is PendingLocation.Result -> R.string.picker_new_spot
        location is PendingLocation.Place -> R.string.picker_geographic_place
        location is PendingLocation.CurrentLocation -> R.string.picker_current_location
        else -> R.string.picker_selected_location
    }
    val saveOption = if (state.canSaveNew && location.key == state.pending?.key) {
        if (location is PendingLocation.Result) {
            Triple(R.string.picker_save_favorite, Icons.Outlined.StarOutline, R.string.picker_save_favorite_footnote)
        } else {
            Triple(R.string.picker_save_map_location, Icons.Outlined.BookmarkBorder, R.string.picker_save_map_location_footnote)
        }
    } else null
    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
            Text(
                stringResource(caption).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(location.title(currentLocationTitle), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (location.subtitle.isNotEmpty()) {
                        Text(
                            location.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusLabel(status)
                }
                Button(
                    onClick = onDone,
                    shape = CircleShape,
                    contentPadding = ButtonDefaults.ContentPadding
                ) { Text(stringResource(R.string.picker_done), fontWeight = FontWeight.SemiBold) }
            }
            if (saveOption != null) {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(saveOption.second, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(saveOption.first), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = state.saveNew, onCheckedChange = onSaveNew)
                }
                Text(
                    stringResource(saveOption.third),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            state.error?.let { ErrorLabel(it) }
        }
    }
}

@Composable
private fun StatusLabel(status: SavedStatus) {
    when (status) {
        SavedStatus.FAVORITE -> StatusText(Icons.Filled.Star, stringResource(R.string.picker_saved_favorite))
        SavedStatus.MAP_LOCATION -> StatusText(Icons.Outlined.Bookmark, stringResource(R.string.picker_saved_location))
        SavedStatus.NEW -> Text(
            stringResource(R.string.picker_not_saved),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun StatusText(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProgressLabel(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().padding(8.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NoMatches() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
        Text(stringResource(R.string.picker_no_matches), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.picker_no_matches_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageSheet(state: SpotSearchState, viewModel: SpotSearchViewModel, onRename: (SavedLocation) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.picker_manage_locations), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.picker_done), fontWeight = FontWeight.SemiBold) }
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().navigationBarsPadding(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            val saved = state.visibleSaved
            if (saved.isNotEmpty()) {
                item { ManageHeader(stringResource(R.string.picker_map_locations)) }
                items(saved, key = { "m:" + it.key }) { location ->
                    val index = saved.indexOf(location)
                    ManageRow(location.name, PendingLocation.Saved(location).subtitle) {
                        IconButton(onClick = { onRename(location) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.picker_rename))
                        }
                        if (location.spotId != null) {
                            IconButton(onClick = { viewModel.moveToFavorites(location) }) {
                                Icon(Icons.Outlined.StarOutline, contentDescription = stringResource(R.string.picker_move_to_favorites))
                            }
                        }
                        IconButton(onClick = { viewModel.move(location, -1) }, enabled = index > 0) {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = null)
                        }
                        IconButton(onClick = { viewModel.move(location, 1) }, enabled = index < saved.lastIndex) {
                            Icon(Icons.Outlined.ArrowDownward, contentDescription = null)
                        }
                        IconButton(onClick = { viewModel.delete(location) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.picker_delete), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (state.favorites.isNotEmpty()) {
                item { ManageHeader(stringResource(R.string.picker_favorites)) }
                items(state.favorites, key = { "f:" + it.id }) { spot ->
                    ManageRow(spot.name ?: "#${spot.id}", PendingLocation.Favorite(spot).subtitle) {
                        IconButton(onClick = { viewModel.removeFavorite(spot) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.picker_remove_favorite), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (saved.isEmpty() && state.favorites.isEmpty()) {
                item { NoMatches() }
            }
        }
    }
}

@Composable
private fun ManageHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() }
    )
}

@Composable
private fun ManageRow(title: String, subtitle: String, trailing: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
    HorizontalDivider()
}

@Composable
private fun RenameDialog(location: SavedLocation, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(location.key) { mutableStateOf(location.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.picker_rename_location)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.picker_location_name)) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.picker_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.picker_cancel)) }
        }
    )
}
