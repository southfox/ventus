//
//  SpotSearchScreen.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.search

import org.forescoop.ventus.ui.R as UiR
import androidx.compose.foundation.clickable
import org.forescoop.ventus.ui.common.ContextMenuAction
import org.forescoop.ventus.ui.common.ContextMenuArea
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.domain.repository.WindguruRepository
import org.forescoop.ventus.ui.common.LambdaViewModelFactory

@Composable
private fun rememberSpotSearchViewModel(): SpotSearchViewModel {
    val application = LocalContext.current.applicationContext as VentusApplication
    return viewModel(factory = LambdaViewModelFactory {
        SpotSearchViewModel(
            application,
            application.analytics,
            WindguruRepository(application.windguruService)
        )
    })
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun SpotSearchScreen(
    viewModel: SpotSearchViewModel = rememberSpotSearchViewModel(),
    currentSpotId: String? = null,
    onSpotSelected: (String) -> Unit,
    onCurrentLocation: (() -> Unit)? = null,
    onNavigateBack: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.state.collectAsState()
    val activeId = state.selected?.id ?: currentSpotId
    val locationPermission = rememberPermissionState(android.Manifest.permission.ACCESS_COARSE_LOCATION)
    fun pick(spot: SearchSpot) {
        keyboardController?.hide()
        viewModel.select(spot)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.search_choose_location)) },
                navigationIcon = {
                    TextButton(onClick = onNavigateBack) { Text(stringResource(R.string.cancel)) }
                },
                actions = {
                    TextButton(
                        enabled = state.selected != null,
                        onClick = { viewModel.confirm()?.let(onSpotSelected) }
                    ) { Text(stringResource(R.string.done), fontWeight = FontWeight.Bold) }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize().imePadding()) {
            TextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text(stringResource(UiR.string.search_placeholder)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.retry(); keyboardController?.hide() }),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                }
            )
            if (state.canSaveSelection) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Switch) { viewModel.setAlsoSaveToFavorites(!state.alsoSaveToFavorites) }
                        .padding(horizontal = 16.dp)
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFC107))
                    Text(
                        stringResource(R.string.search_also_favorite),
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(checked = state.alsoSaveToFavorites, onCheckedChange = null)
                }
                HorizontalDivider()
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (onCurrentLocation != null && state.query.isBlank()) {
                    item {
                        SpotRow(
                            title = stringResource(R.string.current_location),
                            subtitle = null,
                            icon = Icons.Default.MyLocation,
                            iconTint = MaterialTheme.colorScheme.primary,
                            isSelected = false,
                            onClick = {
                                keyboardController?.hide()
                                if (locationPermission.status.isGranted) onCurrentLocation() else locationPermission.launchPermissionRequest()
                            }
                        )
                    }
                }
                when (state.phase) {
                    SearchPhase.LOADING -> item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(stringResource(R.string.search_searching), modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                    SearchPhase.TOO_SHORT -> item { EmptyState(Icons.Default.Search, stringResource(R.string.search_min_chars)) }
                    SearchPhase.EMPTY -> item {
                        EmptyState(Icons.Default.SearchOff, stringResource(R.string.no_spots_found), stringResource(R.string.search_no_results_hint))
                    }
                    SearchPhase.ERROR -> item {
                        EmptyState(Icons.Default.WifiOff, stringResource(R.string.search_failed)) {
                            OutlinedButton(onClick = viewModel::retry) { Text(stringResource(UiR.string.retry)) }
                        }
                    }
                    SearchPhase.RESULTS -> {
                        item { SectionHeader(stringResource(R.string.spots_header)) }
                        items(state.results, key = { "r" + it.id }) { spot ->
                            SpotRow(
                                spot, isFavorite = spot.id in state.favoriteIds, isSelected = spot.id == activeId, onClick = { pick(spot) },
                                actions = spotActions(spot, spot.id in state.favoriteIds, { pick(spot) }, { viewModel.toggleFavorite(spot) })
                            )
                        }
                    }
                    SearchPhase.IDLE -> Unit
                }
                if (state.favorites.isNotEmpty() && state.phase != SearchPhase.RESULTS) {
                    item { SectionHeader(stringResource(R.string.favorites_header)) }
                    items(state.favorites, key = { "f" + it.id }) { spot ->
                        SpotRow(
                            spot, isFavorite = true, isSelected = spot.id == activeId, onClick = { pick(spot) },
                            actions = spotActions(spot, true, { pick(spot) }, { viewModel.toggleFavorite(spot) })
                        )
                    }
                }
                val recents = state.recents.filterNot { it.id in state.favoriteIds }
                if (recents.isNotEmpty() && state.phase == SearchPhase.IDLE) {
                    item {
                        SectionHeader(stringResource(R.string.search_recent)) {
                            TextButton(onClick = viewModel::clearRecents) { Text(stringResource(R.string.search_clear)) }
                        }
                    }
                    items(recents, key = { "h" + it.id }) { spot ->
                        SpotRow(
                            spot.name ?: "#${spot.id}", spot.country, Icons.Default.History, MaterialTheme.colorScheme.onSurfaceVariant, spot.id == activeId,
                            actions = spotActions(spot, false, { pick(spot) }, { viewModel.toggleFavorite(spot) }) + ContextMenuAction(
                                stringResource(R.string.context_remove_recent), Icons.Default.Delete, destructive = true
                            ) { viewModel.removeRecent(spot) }
                        ) { pick(spot) }
                    }
                }
                if (state.phase == SearchPhase.IDLE && state.favorites.isEmpty() && recents.isEmpty()) {
                    item { EmptyState(Icons.Default.Place, stringResource(R.string.search_hint)) }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp).heightIn(min = 36.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            trailing?.invoke()
        }
    }
}

@Composable
private fun spotActions(spot: SearchSpot, isFavorite: Boolean, onOpen: () -> Unit, onToggleFavorite: () -> Unit): List<ContextMenuAction> = listOf(
    ContextMenuAction(stringResource(R.string.context_open), Icons.Default.Check, onClick = onOpen),
    if (isFavorite) {
        ContextMenuAction(stringResource(R.string.favorites_remove), Icons.Default.StarBorder, destructive = true, onClick = onToggleFavorite)
    } else {
        ContextMenuAction(stringResource(R.string.context_add_favorite), Icons.Default.Star, enabled = spot.id.isNotBlank(), onClick = onToggleFavorite)
    }
)

@Composable
private fun SpotRow(spot: SearchSpot, isFavorite: Boolean, isSelected: Boolean, onClick: () -> Unit, actions: List<ContextMenuAction> = emptyList()) {
    SpotRow(
        title = spot.name ?: "#${spot.id}",
        subtitle = listOfNotNull(spot.country, "#${spot.id}").joinToString(" · "),
        icon = if (isFavorite) Icons.Default.Star else Icons.Default.Place,
        iconTint = if (isFavorite) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant,
        isSelected = isSelected,
        actions = actions,
        onClick = onClick
    )
}

@Composable
private fun SpotRow(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    iconTint: Color,
    isSelected: Boolean,
    actions: List<ContextMenuAction> = emptyList(),
    onClick: () -> Unit
) {
    val selectedLabel = stringResource(R.string.search_selected)
    ContextMenuArea(actions = actions, onClick = onClick) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = { Icon(icon, contentDescription = null, tint = iconTint) },
        trailingContent = if (isSelected) {
            { Icon(Icons.Default.Check, contentDescription = selectedLabel, tint = MaterialTheme.colorScheme.primary) }
        } else null,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.semantics { selected = isSelected }
    )
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    message: String,
    detail: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 32.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        action?.invoke()
    }
}
