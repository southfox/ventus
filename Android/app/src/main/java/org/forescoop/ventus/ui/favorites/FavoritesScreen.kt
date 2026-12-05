package org.forescoop.ventus.ui.favorites

import androidx.compose.foundation.clickable
import org.forescoop.ventus.ui.common.ContextMenuAction
import org.forescoop.ventus.ui.common.ContextMenuArea
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.domain.repository.WindguruRepository
import org.forescoop.ventus.ui.common.LambdaViewModelFactory
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing
import androidx.compose.foundation.background

@Composable
private fun rememberFavoritesViewModel(): FavoritesViewModel {
    val application = LocalContext.current.applicationContext as VentusApplication
    return viewModel(factory = LambdaViewModelFactory {
        FavoritesViewModel(application, WindguruRepository(application.windguruService))
    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onSpotSelected: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: FavoritesViewModel = rememberFavoritesViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var managing by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }

    renaming?.let { id ->
        state.items.firstOrNull { it.id == id }?.let { item ->
            RenameDialog(
                item = item,
                onSave = { viewModel.rename(id, it); renaming = null },
                onDismiss = { renaming = null }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.favorites_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state.items.isNotEmpty()) {
                        TextButton(onClick = { managing = !managing }) {
                            Text(stringResource(if (managing) R.string.done else R.string.favorites_manage))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when {
                state.items.isEmpty() && state.isLoading -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 48.dp)
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.size(VentusSpacing.m))
                    Text(stringResource(R.string.favorites_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.items.isEmpty() -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(VentusSpacing.s),
                    modifier = Modifier.padding(horizontal = VentusSpacing.xxl, vertical = 48.dp)
                ) {
                    Icon(Icons.Outlined.StarBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                    Text(stringResource(R.string.favorites_empty_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.favorites_empty_detail), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                else -> LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(horizontal = VentusSpacing.screenHorizontal)
                ) {
                    item {
                        Column(Modifier.background(MaterialTheme.colorScheme.surface, VentusShapes.card)) {
                            state.items.forEachIndexed { index, item ->
                                FavoriteRow(
                                    item = item,
                                    isSelected = item.id == state.selectedId,
                                    managing = managing,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < state.items.lastIndex,
                                    onSelect = { onSpotSelected(item.id) },
                                    onRename = { renaming = item.id },
                                    onMoveUp = { viewModel.move(index, index - 1) },
                                    onMoveDown = { viewModel.move(index, index + 1) },
                                    onRemove = { viewModel.remove(item.id) }
                                )
                                if (index < state.items.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), modifier = Modifier.padding(start = 52.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteRow(
    item: FavoriteItem,
    isSelected: Boolean,
    managing: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val selectedLabel = stringResource(R.string.favorites_selected)
    val actions = if (managing) emptyList() else listOf(
        ContextMenuAction(stringResource(R.string.context_open), Icons.Outlined.Check, onClick = onSelect),
        ContextMenuAction(stringResource(R.string.favorites_rename), Icons.Outlined.Edit, onClick = onRename),
        ContextMenuAction(stringResource(R.string.favorites_move_up), Icons.Outlined.KeyboardArrowUp, enabled = canMoveUp, onClick = onMoveUp),
        ContextMenuAction(stringResource(R.string.favorites_move_down), Icons.Outlined.KeyboardArrowDown, enabled = canMoveDown, onClick = onMoveDown),
        ContextMenuAction(stringResource(R.string.favorites_remove), Icons.Outlined.Delete, destructive = true, onClick = onRemove)
    )
    ContextMenuArea(actions = actions, onClick = if (managing) null else onSelect) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { selected = isSelected }
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
    ) {
        Icon(Icons.Outlined.Star, contentDescription = null, tint = org.forescoop.ventus.ui.theme.SystemYellow, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(VentusSpacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.displayName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = listOfNotNull(
                item.customName?.let { item.spotName },
                item.country,
                "#${item.id}"
            ).joinToString(" · ")
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (managing) {
            IconButton(onClick = onRename) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.favorites_rename)) }
            IconButton(onClick = onMoveUp, enabled = canMoveUp) { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = stringResource(R.string.favorites_move_up)) }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = stringResource(R.string.favorites_move_down)) }
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.favorites_remove), tint = org.forescoop.ventus.ui.theme.SystemRed)
            }
        } else if (isSelected) {
            Icon(Icons.Outlined.Check, contentDescription = selectedLabel, tint = MaterialTheme.colorScheme.primary)
        }
    }
    }
}

@Composable
private fun RenameDialog(item: FavoriteItem, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(item.customName ?: item.spotName.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.favorites_rename_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.favorites_name)) },
                    singleLine = true
                )
                if (item.customName != null) {
                    TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.favorites_reset_name)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.takeIf { it.trim() != item.spotName }) }) { Text(stringResource(R.string.favorites_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
