//
//  MainActivity.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import androidx.navigation.NavHostController
import org.forescoop.ventus.ui.common.VentusShortcut
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import org.forescoop.ventus.ui.dashboard.DashboardScreen
import org.forescoop.ventus.ui.forecast.ForecastGridScreen
import org.forescoop.ventus.ui.theme.VentusTheme
import org.forescoop.ventus.ui.dashboard.DashboardViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import org.forescoop.ventus.ui.dashboard.DashboardUiState
import org.forescoop.ventus.ui.settings.SettingsScreen
import org.forescoop.ventus.ui.search.SpotSearchScreen
import org.forescoop.ventus.ui.forecast.ForecastGraphScreen
import org.forescoop.ventus.ui.login.LoginScreen
import org.forescoop.ventus.ui.profile.ProfileScreen
import org.forescoop.ventus.domain.repository.WindguruRepository
import androidx.appcompat.app.AppCompatActivity
import org.forescoop.ventus.ui.common.LambdaViewModelFactory
import org.forescoop.ventus.ui.search.PickerResult
import org.forescoop.ventus.util.LocationTracker

class MainActivity : AppCompatActivity() {
    private val widgetSpotId = androidx.compose.runtime.mutableStateOf<String?>(null)
    private var shortcutHandler: ((VentusShortcut) -> Boolean)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val shortcut = VentusShortcut.match(
                event.keyCode,
                command = event.isCtrlPressed || event.isMetaPressed,
                shift = event.isShiftPressed,
                alt = event.isAltPressed
            )
            val repeats = shortcut == VentusShortcut.PREVIOUS_HOUR || shortcut == VentusShortcut.NEXT_HOUR
            if (shortcut != null && (event.repeatCount == 0 || repeats) && shortcutHandler?.invoke(shortcut) == true) return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data.add(KeyboardShortcutGroup(getString(R.string.app_name), VentusShortcut.entries.map {
            KeyboardShortcutInfo(getString(it.label), it.keyCode, if (it.needsCommand) VentusShortcut.COMMAND_MODIFIER else 0)
        } + KeyboardShortcutInfo(getString(R.string.shortcut_refresh), KeyEvent.KEYCODE_F5, 0)))
    }

    private fun handleShortcut(shortcut: VentusShortcut, navController: NavHostController, viewModel: DashboardViewModel): Boolean {
        val route = navController.currentDestination?.route
        if (!VentusShortcut.isAvailable(shortcut, route)) return false
        fun openForecastView(destination: String) {
            if (route == destination) return
            navController.navigate(destination) {
                popUpTo("dashboard") { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        when (shortcut) {
            VentusShortcut.REFRESH -> viewModel.retry()
            VentusShortcut.SEARCH -> navController.navigate("search") { launchSingleTop = true }
            VentusShortcut.DASHBOARD -> if (route != "dashboard") {
                navController.navigate("dashboard") { popUpTo("dashboard") { inclusive = true } }
            }
            VentusShortcut.GRID -> openForecastView("grid")
            VentusShortcut.GRAPH -> openForecastView("graph")
            VentusShortcut.OVERVIEW -> openForecastView("overview")
            VentusShortcut.FAVORITES -> navController.navigate("favorites") { launchSingleTop = true }
            VentusShortcut.SETTINGS -> navController.navigate("settings") { launchSingleTop = true }
            VentusShortcut.TOGGLE_FAVORITE -> viewModel.toggleFavorite()
            VentusShortcut.CURRENT_LOCATION -> {
                val permission = android.Manifest.permission.ACCESS_COARSE_LOCATION
                if (androidx.core.content.ContextCompat.checkSelfPermission(this, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    viewModel.loadForecastForCurrentLocation()
                } else {
                    requestPermissions(arrayOf(permission), 0)
                }
            }
            VentusShortcut.PREVIOUS_HOUR -> viewModel.previousHour()
            VentusShortcut.NEXT_HOUR -> viewModel.nextHour()
        }
        return true
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        spotIdFrom(intent)?.let { widgetSpotId.value = it }
    }

    private fun spotIdFrom(intent: android.content.Intent?): String? =
        intent?.getStringExtra(org.forescoop.ventus.ui.widget.ForecastWidgetUpdater.EXTRA_SPOT_ID)
            ?: intent?.takeIf { it.action == android.content.Intent.ACTION_VIEW }
                ?.let { org.forescoop.ventus.domain.link.VentusForecastLink.parse(it.dataString)?.spotId }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            widgetSpotId.value = spotIdFrom(intent)
        }
        val app = application as VentusApplication
        val analytics = app.analytics
        val locationTracker = LocationTracker(app)
        enableEdgeToEdge()
        val preferenceStore = org.forescoop.ventus.data.local.PreferenceStore(app)
        setContent {
            val themeKey by preferenceStore.getString(org.forescoop.ventus.data.local.PreferenceStore.KEY_THEME_TYPE).collectAsState(initial = null)
            VentusTheme(palette = org.forescoop.ventus.ui.theme.VentusPalette.from(themeKey)) {
                val navController = rememberNavController()
                val dashboardViewModel: DashboardViewModel = viewModel(
                    factory = LambdaViewModelFactory { 
                        DashboardViewModel(
                            app, 
                            analytics, 
                            WindguruRepository(app.windguruService),
                            locationTracker
                        ) 
                    }
                )

                androidx.compose.runtime.DisposableEffect(navController, dashboardViewModel) {
                    shortcutHandler = { handleShortcut(it, navController, dashboardViewModel) }
                    onDispose { shortcutHandler = null }
                }

                var appliedDefaultView by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    if (appliedDefaultView) return@LaunchedEffect
                    appliedDefaultView = true
                    val mode = org.forescoop.ventus.data.local.PreferenceStore(applicationContext)
                        .getString(org.forescoop.ventus.data.local.PreferenceStore.KEY_FORECAST_VIEW).first()
                    if (mode in setOf("grid", "graph", "overview")) {
                        navController.navigate(mode!!) {
                            popUpTo("dashboard") { saveState = true }
                            launchSingleTop = true
                        }
                    }
                }

                val widgetSpot by widgetSpotId
                LaunchedEffect(widgetSpot) {
                    val spot = widgetSpot ?: return@LaunchedEffect
                    widgetSpotId.value = null
                    dashboardViewModel.openSpot(spot)
                }

                LaunchedEffect(navController) {
                    navController.currentBackStackEntryFlow.collect { entry ->
                        entry.destination.route?.let { analytics.logScreenView(it) }
                    }
                }

                androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                val windowLayoutInfo by androidx.compose.runtime.remember {
                    androidx.window.layout.WindowInfoTracker.getOrCreate(this@MainActivity).windowLayoutInfo(this@MainActivity)
                }.collectAsState(initial = null)
                val density = androidx.compose.ui.platform.LocalDensity.current.density
                val foldLayout = windowLayoutInfo?.displayFeatures
                    ?.filterIsInstance<androidx.window.layout.FoldingFeature>()
                    ?.firstOrNull()
                    ?.let { feature ->
                        org.forescoop.ventus.ui.common.FoldLayout.from(
                            isSeparating = feature.isSeparating,
                            vertical = feature.orientation == androidx.window.layout.FoldingFeature.Orientation.VERTICAL,
                            halfOpened = feature.state == androidx.window.layout.FoldingFeature.State.HALF_OPENED,
                            left = feature.bounds.left,
                            top = feature.bounds.top,
                            right = feature.bounds.right,
                            bottom = feature.bounds.bottom,
                            density = density
                        )
                    } ?: org.forescoop.ventus.ui.common.FoldLayout.Flat
                androidx.compose.runtime.CompositionLocalProvider(
                    org.forescoop.ventus.ui.common.LocalFoldLayout provides foldLayout,
                    org.forescoop.ventus.ui.common.LocalNavigateToFavorites provides { navController.navigate("favorites") },
                    org.forescoop.ventus.ui.common.LocalNavigateToOverview provides {
                        navController.navigate("overview") {
                            popUpTo("dashboard") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                ) {
                val isTelevision = androidx.compose.runtime.remember {
                    packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
                }
                NavHost(
                    navController = navController,
                    startDestination = "dashboard",
                    modifier = if (isTelevision) {
                        androidx.compose.ui.Modifier.padding(horizontal = 48.dp, vertical = 27.dp)
                    } else {
                        androidx.compose.ui.Modifier
                    }
                ) {
                    composable("dashboard") {
                        DashboardScreen(
                            viewModel = dashboardViewModel,
                            onNavigateToDashboard = {},
                            onNavigateToGrid = {
                                navController.navigate("grid") {
                                    popUpTo("dashboard") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onNavigateToGraph = {
                                navController.navigate("graph") {
                                    popUpTo("dashboard") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onNavigateToSettings = {
                                navController.navigate("settings")
                            },
                            onNavigateToSearch = {
                                navController.navigate("search")
                            },
                            onNavigateToLogin = {
                                navController.navigate("login")
                            },
                            onNavigateToProfile = {
                                navController.navigate("profile")
                            }
                        )
                    }
                    composable("grid") {
                        val state by dashboardViewModel.uiState.collectAsState()
                        if (state is DashboardUiState.Success) {
                            val success = state as DashboardUiState.Success
                            val gridLastUpdated by dashboardViewModel.lastUpdatedAt.collectAsState()
                            val gridModels by dashboardViewModel.availableModels.collectAsState()
                            val gridSelectedModels by dashboardViewModel.selectedModelIds.collectAsState()
                            ForecastGridScreen(
                                spotForecast = success.spotForecast,
                                lastUpdatedAt = gridLastUpdated,
                                onRefresh = { dashboardViewModel.retry() },
                                selectedHour = success.selectedHour,
                                onSelectHour = { dashboardViewModel.selectHour(it) },
                                onOpenHourInDashboard = { hour ->
                                    dashboardViewModel.selectHour(hour)
                                    navController.navigate("dashboard") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                },
                                availableModels = gridModels,
                                selectedModelIds = gridSelectedModels,
                                onModelSelectionChange = { dashboardViewModel.setModelSelection(it) },
                                onNavigateToDashboard = {
                                    navController.navigate("dashboard") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                },
                                onNavigateToGrid = {},
                                onNavigateToGraph = {
                                    navController.navigate("graph") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToSettings = {
                                    navController.navigate("settings")
                                },
                                onNavigateToSearch = {
                                    navController.navigate("search")
                                },
                                onNavigateToLogin = {
                                    navController.navigate("login")
                                },
                                onNavigateToProfile = {
                                    navController.navigate("profile")
                                },
                                onLogout = { dashboardViewModel.logout() },
                                onToggleFavorite = { dashboardViewModel.toggleFavorite() },
                                onCurrentLocationClick = { dashboardViewModel.loadForecastForCurrentLocation() },
                                isFavorite = success.isFavorite,
                                isAuthenticated = success.isAuthenticated,
                                onNavigateBack = {
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                    composable("settings") {
                        SettingsScreen(
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                    composable("favorites") {
                        org.forescoop.ventus.ui.favorites.FavoritesScreen(
                            onSpotSelected = { spotId ->
                                dashboardViewModel.loadForecast(spotId)
                                navController.popBackStack()
                            },
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                    composable("search") {
                        val searchState by dashboardViewModel.uiState.collectAsState()
                        SpotSearchScreen(
                            currentForecast = (searchState as? DashboardUiState.Success)?.spotForecast,
                            onResult = { result ->
                                when (result) {
                                    is PickerResult.Spot -> dashboardViewModel.loadForecast(result.spotId)
                                    is PickerResult.Coordinate -> dashboardViewModel.loadForecastForCoordinate(result.latitude, result.longitude, result.name)
                                    PickerResult.CurrentLocation -> dashboardViewModel.loadForecastForCurrentLocation()
                                }
                                navController.popBackStack()
                            },
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                    composable("login") {
                        LoginScreen(
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                    composable("profile") {
                        ProfileScreen(
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                    composable("overview") {
                        val state by dashboardViewModel.uiState.collectAsState()
                        val lastUpdated by dashboardViewModel.lastUpdatedAt.collectAsState()
                        if (state is DashboardUiState.Success) {
                            val success = state as DashboardUiState.Success
                            org.forescoop.ventus.ui.overview.ForecastOverviewScreen(
                                spotForecast = success.spotForecast,
                                summary = success.summary,
                                units = org.forescoop.ventus.ui.overview.OverviewUnits(
                                    wind = success.windUnit,
                                    temperature = success.tempUnit,
                                    precipitation = success.precipitationUnit,
                                    pressure = success.pressureUnit,
                                    freezingLevel = success.freezingLevelUnit
                                ),
                                lastUpdatedAt = lastUpdated,
                                onRefresh = { dashboardViewModel.retry() },
                                onNavigateToDashboard = {
                                    navController.navigate("dashboard") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                },
                                onNavigateToGrid = {
                                    navController.navigate("grid") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToGraph = {
                                    navController.navigate("graph") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToSettings = { navController.navigate("settings") },
                                onNavigateToSearch = { navController.navigate("search") },
                                onNavigateToLogin = { navController.navigate("login") },
                                onNavigateToProfile = { navController.navigate("profile") },
                                onLogout = { dashboardViewModel.logout() },
                                onToggleFavorite = { dashboardViewModel.toggleFavorite() },
                                onCurrentLocationClick = { dashboardViewModel.loadForecastForCurrentLocation() },
                                isFavorite = success.isFavorite,
                                isAuthenticated = success.isAuthenticated
                            )
                        }
                    }
                    composable("graph") {
                        val state by dashboardViewModel.uiState.collectAsState()
                        if (state is DashboardUiState.Success) {
                            val success = state as DashboardUiState.Success
                            val graphColors by dashboardViewModel.userColors.collectAsState()
                            val graphHourStep by dashboardViewModel.gridHourStep.collectAsState()
                            val graphLastUpdated by dashboardViewModel.lastUpdatedAt.collectAsState()
                            ForecastGraphScreen(
                                lastUpdatedAt = graphLastUpdated,
                                onRefresh = { dashboardViewModel.retry() },
                                spotForecast = success.spotForecast,
                                tempUnit = success.tempUnit,
                                windColors = graphColors["wind"].orEmpty(),
                                temperatureColors = graphColors["temp"].orEmpty(),
                                hourStep = graphHourStep,
                                onNavigateToDashboard = {
                                    navController.navigate("dashboard") {
                                        popUpTo("dashboard") { inclusive = true }
                                    }
                                },
                                onNavigateToGrid = {
                                    navController.navigate("grid") {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToGraph = {},
                                onNavigateToSettings = {
                                    navController.navigate("settings")
                                },
                                onNavigateToSearch = {
                                    navController.navigate("search")
                                },
                                onNavigateToLogin = {
                                    navController.navigate("login")
                                },
                                onNavigateToProfile = {
                                    navController.navigate("profile")
                                },
                                onLogout = { dashboardViewModel.logout() },
                                onToggleFavorite = { dashboardViewModel.toggleFavorite() },
                                onCurrentLocationClick = { dashboardViewModel.loadForecastForCurrentLocation() },
                                isFavorite = success.isFavorite,
                                isAuthenticated = success.isAuthenticated,
                                onNavigateBack = {
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
                }
                org.forescoop.ventus.ui.common.AutomaticTutorial(onLogin = { navController.navigate("login") })
                org.forescoop.ventus.ui.common.LaunchIntroOverlay()
                org.forescoop.ventus.ui.common.RemoteNotices()
                }
            }
        }
    }
}
