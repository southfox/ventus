//
//  MainActivity.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus

import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import android.os.Bundle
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
import org.forescoop.ventus.util.LocationTracker

class MainActivity : AppCompatActivity() {
    private val widgetSpotId = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(org.forescoop.ventus.ui.widget.ForecastWidgetUpdater.EXTRA_SPOT_ID)?.let { widgetSpotId.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            widgetSpotId.value = intent.getStringExtra(org.forescoop.ventus.ui.widget.ForecastWidgetUpdater.EXTRA_SPOT_ID)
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
                    dashboardViewModel.loadForecast(spot)
                }

                LaunchedEffect(navController) {
                    navController.currentBackStackEntryFlow.collect { entry ->
                        entry.destination.route?.let { analytics.logScreenView(it) }
                    }
                }

                androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                androidx.compose.runtime.CompositionLocalProvider(
                    org.forescoop.ventus.ui.common.LocalNavigateToFavorites provides { navController.navigate("favorites") },
                    org.forescoop.ventus.ui.common.LocalNavigateToOverview provides {
                        navController.navigate("overview") {
                            popUpTo("dashboard") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                ) {
                NavHost(navController = navController, startDestination = "dashboard") {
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
                            currentSpotId = (searchState as? DashboardUiState.Success)?.spotForecast?.idSpot,
                            onCurrentLocation = {
                                dashboardViewModel.loadForecastForCurrentLocation()
                                navController.popBackStack()
                            },
                            onSpotSelected = { spotId ->
                                dashboardViewModel.loadForecast(spotId)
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
