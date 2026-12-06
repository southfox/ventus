//
//  VentusTopBar.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.common

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import org.forescoop.ventus.ui.R as UiR
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.ViewQuilt
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.R

val LocalNavigateToOverview = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalNavigateToFavorites = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun VentusTopBar(
    currentRoute: String,
    onNavigateToDashboard: () -> Unit,
    onNavigateToGrid: () -> Unit,
    onNavigateToGraph: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCurrentLocationClick: () -> Unit,
    isFavorite: Boolean,
    isAuthenticated: Boolean
) {
    var showMenu by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showTutorial by remember { mutableStateOf(false) }
    var guideChapter by remember { mutableStateOf<org.forescoop.ventus.ui.guide.GuideChapter?>(null) }
    var showGuide by remember { mutableStateOf(false) }
    if (showGuide) {
        org.forescoop.ventus.ui.guide.VentusGuideDialog(initialChapter = guideChapter, onDismiss = { showGuide = false })
    }
    if (showTutorial) {
        VentusTutorial(onLogin = onNavigateToLogin, onDismiss = { showTutorial = false })
    }
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
    if (showHelp) {
        VentusHelpDialog(onDismiss = { showHelp = false })
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                ) {
                    Icon(imageVector = Icons.Default.Menu, contentDescription = stringResource(R.string.menu), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (currentRoute != "dashboard") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_dashboard)) },
                            onClick = { showMenu = false; onNavigateToDashboard() },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewQuilt, contentDescription = null) }
                        )
                    }
                    if (currentRoute != "grid") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_grid)) },
                            onClick = { showMenu = false; onNavigateToGrid() },
                            leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null) }
                        )
                    }
                    if (currentRoute != "graph") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_graph)) },
                            onClick = { showMenu = false; onNavigateToGraph() },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null) }
                        )
                    }
                    val navigateToOverview = LocalNavigateToOverview.current
                    val navigateToFavorites = LocalNavigateToFavorites.current
                    if (currentRoute != "overview" && navigateToOverview != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_overview)) },
                            onClick = { showMenu = false; navigateToOverview() },
                            leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null) }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_settings)) },
                        onClick = { showMenu = false; onNavigateToSettings() },
                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_tutorial)) },
                        onClick = { showMenu = false; showTutorial = true },
                        leadingIcon = { Icon(Icons.Default.School, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.guide_title)) },
                        onClick = { showMenu = false; guideChapter = null; showGuide = true },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_help)) },
                        onClick = { showMenu = false; showHelp = true },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_about)) },
                        onClick = { showMenu = false; showAbout = true },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_favorites)) },
                        onClick = { showMenu = false; (navigateToFavorites ?: onNavigateToSearch)() },
                        leadingIcon = { Icon(Icons.Default.StarBorder, contentDescription = null) }
                    )
                    if (isAuthenticated) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_profile)) },
                            onClick = { showMenu = false; onNavigateToProfile() },
                            leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_logout), color = org.forescoop.ventus.ui.theme.SystemRed) },
                            onClick = { showMenu = false; onLogout() },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = org.forescoop.ventus.ui.theme.SystemRed) }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_login)) },
                            onClick = { showMenu = false; onNavigateToLogin() },
                            leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) }
                        )
                    }
                }
            }

            IconButton(
                onClick = onNavigateToSearch,
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            ) {
                Icon(imageVector = Icons.Default.Search, contentDescription = stringResource(UiR.string.search_placeholder), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            IconButton(
                onClick = onCurrentLocationClick,
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            ) {
                Icon(imageVector = Icons.Default.MyLocation, contentDescription = stringResource(R.string.current_location), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            IconButton(
                onClick = onToggleFavorite,
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = stringResource(R.string.favorite),
                    tint = if (isFavorite) org.forescoop.ventus.ui.theme.SystemYellow else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val routeChapter = when (currentRoute) {
                "grid" -> org.forescoop.ventus.ui.guide.GuideChapter.GRID
                "graph" -> org.forescoop.ventus.ui.guide.GuideChapter.GRAPH
                "overview" -> org.forescoop.ventus.ui.guide.GuideChapter.OVERVIEW
                else -> org.forescoop.ventus.ui.guide.GuideChapter.DASHBOARD
            }
            IconButton(
                onClick = { guideChapter = routeChapter; showGuide = true },
                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = stringResource(R.string.guide_open_chapter, stringResource(routeChapter.title)),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(stringResource(R.string.launch_intro_tagline))
                TextButton(onClick = { runCatching { uriHandler.openUri(org.forescoop.ventus.data.remote.RemoteSettings.current.websiteUrl) } }) {
                    Text(stringResource(R.string.about_website))
                }
                Text(stringResource(R.string.help_also_apple_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.about_also_apple), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { runCatching { uriHandler.openUri(org.forescoop.ventus.data.remote.RemoteSettings.current.appStoreUrl) } }) {
                    Text(stringResource(R.string.store_app_store))
                }
                Text(stringResource(R.string.about_launch_video), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { uriHandler.openUri("https://www.pexels.com/video/dramatic-storm-clouds-over-torres-del-paine-37271731/") }) {
                    Text(stringResource(R.string.about_launch_video_title))
                }
                TextButton(onClick = { uriHandler.openUri("https://www.pexels.com/@marek-piwnicki-3907296/") }) {
                    Text(stringResource(R.string.about_launch_video_author))
                }
                Text(stringResource(R.string.about_launch_video_thanks), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_data_sources), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { runCatching { uriHandler.openUri("https://www.windguru.cz") } }) {
                    Text(stringResource(R.string.about_powered_by))
                }
                Text(stringResource(R.string.about_data_detail), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_independent), style = MaterialTheme.typography.bodySmall)
                Text("© 2023–2026 southfox · MIT License", style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.about_license), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        }
    )
}
