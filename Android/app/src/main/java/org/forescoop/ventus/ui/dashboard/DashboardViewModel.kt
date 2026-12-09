package org.forescoop.ventus.ui.dashboard

import org.forescoop.ventus.data.model.ForecastPrecipitationSettings
import org.forescoop.ventus.ui.R as UiR
import org.forescoop.ventus.data.remote.RemoteSettings
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import org.forescoop.ventus.data.local.RecentForecastStore
import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.withMix
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.MIX_MODEL_ID
import org.forescoop.ventus.data.model.modelShares
import org.forescoop.ventus.data.model.restrictedTo
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.forescoop.ventus.data.model.RecentForecastCache
import org.forescoop.ventus.data.remote.openmeteo.ForecastLocations
import org.forescoop.ventus.data.remote.openmeteo.OpenMeteoModel
import org.forescoop.ventus.data.remote.openmeteo.OpenMeteoRepository
import org.forescoop.ventus.ui.search.SavedLocation
import org.forescoop.ventus.ui.search.SpotSearchViewModel
import org.forescoop.ventus.ui.common.*
import org.forescoop.ventus.analytics.AnalyticsEvent
import org.forescoop.ventus.analytics.AnalyticsLogging
import org.forescoop.ventus.analytics.log
import org.forescoop.ventus.util.LocationTracker

sealed class DashboardUiState {
    object Loading : DashboardUiState()
    data class Success(
        val spotForecast: SpotForecast,
        val windUnit: WindSpeedUnit,
        val tempUnit: TemperatureUnit,
        val precipitationUnit: PrecipitationUnit,
        val pressureUnit: PressureUnit,
        val freezingLevelUnit: FreezingLevelUnit,
        val waveHeightUnit: WaveHeightUnit,
        val isFavorite: Boolean,
        val summary: String,
        val isAuthenticated: Boolean,
        val selectedHour: String?,
        val isRefreshing: Boolean = false,
        val refreshError: String? = null
    ) : DashboardUiState()
    data class Error(val message: String) : DashboardUiState()
    data object Empty : DashboardUiState()
}

class DashboardViewModel(
    application: Application,
    private val analytics: AnalyticsLogging,
    private val repository: OpenMeteoRepository,
    private val locationTracker: LocationTracker
) : AndroidViewModel(application) {

    private val accountManager = (application as VentusApplication).accountManager
    private val preferenceStore = PreferenceStore(application)
    private val _spotForecast = MutableStateFlow<SpotForecast?>(null)
    private val _selectedHour = MutableStateFlow<String?>(null)
    private val _error = MutableStateFlow<String?>(null)
    private val _loading = MutableStateFlow(true)
    private val _lastUpdatedAt = MutableStateFlow<Long?>(null)
    val lastUpdatedAt: StateFlow<Long?> = _lastUpdatedAt
    private var retryCurrentLocation = false
    private var retryCoordinate: SelectedCoordinate? = null
    private val recentForecasts = RecentForecastCache<SpotForecast>()
    private var loadGeneration = 0
    private val recentForecastStore = RecentForecastStore(File(application.filesDir, "recent_forecasts"))
    private var hasLoadedInitialUser = false
    private var retrySpotId: String? = null

    val windUnit = preferenceStore.getString(PreferenceStore.KEY_WIND_UNIT)
        .map { WindSpeedUnit.fromWindguruPreference(it) ?: WindSpeedUnit.KNOTS }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WindSpeedUnit.KNOTS)

    val tempUnit = preferenceStore.getString(PreferenceStore.KEY_TEMP_UNIT)
        .map { TemperatureUnit.fromWindguruPreference(it) ?: TemperatureUnit.CELSIUS }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TemperatureUnit.CELSIUS)

    val favorites = preferenceStore.getFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val gridHourStep = preferenceStore.getInt(PreferenceStore.KEY_GRID_HOUR_STEP, 3)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val isAuthenticated = accountManager.currentUser
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val userColors = accountManager.currentUser
        .map { it?.customColors.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val precipitationUnit = preferenceStore.getString(PreferenceStore.KEY_PRECIP_UNIT)
        .map { if (it == "in") PrecipitationUnit.INCHES else PrecipitationUnit.MILLIMETERS }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrecipitationUnit.MILLIMETERS)

    val pressureUnit = preferenceStore.getString(PreferenceStore.KEY_PRESSURE_UNIT)
        .map { 
            when(it) {
                "mbar" -> PressureUnit.MILLIBARS
                "inHg" -> PressureUnit.INCHES_OF_MERCURY
                "mmHg" -> PressureUnit.MILLIMETERS_OF_MERCURY
                else -> PressureUnit.HECTOPASCALS
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PressureUnit.HECTOPASCALS)

    val freezingLevelUnit = preferenceStore.getString(PreferenceStore.KEY_FREEZING_LEVEL_UNIT)
        .map { if (it == "ft") FreezingLevelUnit.FEET else FreezingLevelUnit.METERS }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FreezingLevelUnit.METERS)

    val waveHeightUnit = preferenceStore.getString(PreferenceStore.KEY_WAVE_HEIGHT_UNIT)
        .map { if (it == "ft") WaveHeightUnit.FEET else WaveHeightUnit.METERS }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WaveHeightUnit.METERS)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedModelIds: StateFlow<Set<String>> = _spotForecast
        .map { it?.let(::modelSelectionKey) }
        .distinctUntilChanged()
        .flatMapLatest { key -> if (key == null) flowOf(null) else preferenceStore.getString(key) }
        .map { raw -> OpenMeteoModels.selection(raw) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val displayedForecast: StateFlow<SpotForecast?> = combine(
        _spotForecast, selectedModelIds, ForecastPrecipitationSettings.mixMode
    ) { forecast, ids, mode ->
        forecast?.restrictedTo(ids)?.withMix(mode)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val availableModels: StateFlow<List<ForecastModel>> = _spotForecast
        .map { forecast -> forecast?.forecasts?.filter { it.model != MIX_MODEL_ID && it.info != null && it.model !in RemoteSettings.current.hiddenModelIds }.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setModelSelection(ids: Set<String>) {
        val forecast = _spotForecast.value ?: return
        val value = OpenMeteoModels.stored(ids)
        viewModelScope.launch { preferenceStore.saveString(modelSelectionKey(forecast), value) }
    }

    fun modelShares(forecast: SpotForecast): Map<String, Double> = forecast.modelShares()

    private fun modelSelectionKey(forecast: SpotForecast): String =
        "selected_models_${forecast.idSpot?.takeIf { it.isNotBlank() } ?: "coordinate"}"

    val uiState: StateFlow<DashboardUiState> = combine(
        displayedForecast, _selectedHour, windUnit, tempUnit, 
        precipitationUnit, pressureUnit, freezingLevelUnit, waveHeightUnit,
        favorites, isAuthenticated, _error, _loading
    ) { args ->
        val forecast = args[0] as? SpotForecast
        val hourOverride = args[1] as? String
        val wind = args[2] as WindSpeedUnit
        val temp = args[3] as TemperatureUnit
        val precip = args[4] as PrecipitationUnit
        val pressure = args[5] as PressureUnit
        val freezing = args[6] as FreezingLevelUnit
        val wave = args[7] as WaveHeightUnit
        val favs = args[8] as Set<String>
        val auth = args[9] as Boolean
        val error = args[10] as? String
        val loading = args[11] as Boolean

        when {
            forecast == null && error != null -> DashboardUiState.Error(error)
            forecast == null && loading -> DashboardUiState.Loading
            forecast != null -> {
                val hour = hourOverride ?: forecast.currentForecastHour
                val summary = ForecastIntelligence.detailedSummary(
                    context = getApplication(),
                    forecast = forecast,
                    hour = hour,
                    prefs = ForecastUnitPreferences(temperatureUnit = temp, windSpeedUnit = wind)
                )
                DashboardUiState.Success(
                    spotForecast = forecast,
                    windUnit = wind,
                    tempUnit = temp,
                    precipitationUnit = precip,
                    pressureUnit = pressure,
                    freezingLevelUnit = freezing,
                    waveHeightUnit = wave,
                    isFavorite = forecast.idSpot?.let { isFavoritable(it) && favs.contains(it) } ?: false,
                    summary = summary,
                    isAuthenticated = auth,
                    selectedHour = hour,
                    isRefreshing = loading,
                    refreshError = error
                )
            }
            loading -> DashboardUiState.Loading
            else -> DashboardUiState.Empty
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState.Loading)

    private var loadJob: kotlinx.coroutines.Job? = null

    fun cancelForecastLoad() {
        loadJob?.cancel()
        _loading.value = false
    }

    private fun string(id: Int): String = getApplication<Application>().getString(id)

    private fun loadErrorMessage(error: Exception): String = when (error) {
        is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException, is java.io.InterruptedIOException ->
            "${string(UiR.string.cant_reach_forecast_service)}. ${string(UiR.string.check_connection_try_again)}"
        is java.io.IOException -> string(UiR.string.cant_reach_forecast_service)
        else -> string(R.string.forecast_load_failed)
    }

    fun dismissRefreshError() {
        _error.value = null
    }

    init {
        viewModelScope.launch {
            accountManager.initialize()
            
            // Reload forecast whenever auth state changes to ensure we use the right endpoint (PRO vs Public)
            accountManager.currentUser.collect { user ->
                val isAccountChange = hasLoadedInitialUser
                hasLoadedInitialUser = true
                if (isAccountChange) {
                    recentForecasts.clear()
                    withContext(Dispatchers.IO) { recentForecastStore.clear() }
                }
                val lastCoordinate = preferenceStore.getString(KEY_LAST_COORDINATE).first()
                    ?.let { runCatching { com.google.gson.Gson().fromJson(it, SelectedCoordinate::class.java) }.getOrNull() }
                val lastSpotId = preferenceStore.getString("last_spot_id").first()
                val requested = requestedSpotId.takeUnless { isAccountChange }
                requestedSpotId = null
                initialSelectionDone = true
                if (requested == null && lastCoordinate != null) {
                    loadForecastForCoordinate(lastCoordinate.latitude, lastCoordinate.longitude, lastCoordinate.name, forceRefresh = isAccountChange)
                } else {
                    loadForecast(requested ?: lastSpotId ?: "64141", forceRefresh = isAccountChange)
                }
            }
        }
    }

    private var requestedSpotId: String? = null
    private var initialSelectionDone = false

    fun openSpot(spotId: String) {
        if (initialSelectionDone) loadForecast(spotId) else requestedSpotId = spotId
    }

    fun loadForecast(spotId: String, forceRefresh: Boolean = false) {
        retrySpotId = spotId
        retryCurrentLocation = false
        retryCoordinate = null
        loadJob?.cancel()
        val generation = ++loadGeneration
        val recentKey = RecentForecastCache.spotKey(spotId)
        if (!forceRefresh) {
            recentForecasts.fresh(recentKey)?.let { entry ->
                showRecentForecast(entry)
                viewModelScope.launch { saveLastSpot(spotId) }
                return
            }
        }
        loadJob = viewModelScope.launch {
            _loading.value = true
            _error.value = null
            _selectedHour.value = null // Reset selected hour for new spot
            if (!forceRefresh && showStoredForecast(recentKey)) {
                saveLastSpot(spotId)
                if (generation == loadGeneration) _loading.value = false
                return@launch
            }
            try {
                val location = resolveSpot(spotId)
                if (location == null) {
                    _error.value = string(R.string.location_saved_with_old_source)
                    return@launch
                }
                val forecast = repository.forecast(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    name = location.name,
                    country = location.country,
                    spotId = spotId
                ).withMix()
                
                _spotForecast.value = forecast
                _lastUpdatedAt.value = System.currentTimeMillis()
                rememberForecast(recentKey, forecast)
                saveLastSpot(spotId)
                analytics.log(AnalyticsEvent.ForecastLoadSucceeded(spotId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = loadErrorMessage(e)
                analytics.log(AnalyticsEvent.ForecastLoadFailed(spotId, e.message ?: e.toString()))
                analytics.recordException(e)
            } finally {
                if (generation == loadGeneration) {
                    _loading.value = false
                }
            }
        }
    }

    fun loadForecastForCoordinate(latitude: Double, longitude: Double, name: String?, forceRefresh: Boolean = false) {
        val selection = SelectedCoordinate(latitude, longitude, name)
        retryCoordinate = selection
        retryCurrentLocation = false
        loadJob?.cancel()
        val generation = ++loadGeneration
        loadJob = viewModelScope.launch {
            _loading.value = true
            _error.value = null
            _selectedHour.value = null
            try {
                preferenceStore.saveString(KEY_LAST_COORDINATE, com.google.gson.Gson().toJson(selection))
                val recentKey = RecentForecastCache.coordinateKey(latitude, longitude)
                if (!forceRefresh) {
                    recentForecasts.fresh(recentKey)?.let { entry ->
                        showRecentForecast(entry)
                        return@launch
                    }
                    if (showStoredForecast(recentKey)) return@launch
                }
                val forecast = repository.forecast(latitude = latitude, longitude = longitude, name = name).named(name).withMix()
                _spotForecast.value = forecast
                _lastUpdatedAt.value = System.currentTimeMillis()
                rememberForecast(recentKey, forecast)
                analytics.log(AnalyticsEvent.ForecastLoadSucceeded("coordinate"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = loadErrorMessage(e)
                analytics.log(AnalyticsEvent.ForecastLoadFailed("coordinate", e.message ?: e.toString()))
                analytics.recordException(e)
            } finally {
                if (generation == loadGeneration) {
                    _loading.value = false
                }
            }
        }
    }

    fun loadForecastForCurrentLocation(forceRefresh: Boolean = false) {
        retryCurrentLocation = true
        retryCoordinate = null
        loadJob?.cancel()
        val generation = ++loadGeneration
        loadJob = viewModelScope.launch {
            preferenceStore.remove(KEY_LAST_COORDINATE)
            _loading.value = true
            _error.value = null
            _selectedHour.value = null
            try {
                val location = locationTracker.getCurrentLocation()
                if (location == null) {
                    _error.value = string(R.string.current_location_unavailable)
                    _loading.value = false
                    return@launch
                }

                val recentKey = RecentForecastCache.coordinateKey(location.latitude, location.longitude)
                if (!forceRefresh) {
                    recentForecasts.fresh(recentKey)?.let { entry ->
                        showRecentForecast(entry)
                        return@launch
                    }
                    if (showStoredForecast(recentKey)) {
                        if (generation == loadGeneration) _loading.value = false
                        return@launch
                    }
                }

                val forecast = repository.forecast(latitude = location.latitude, longitude = location.longitude).withMix()

                _spotForecast.value = forecast
                _lastUpdatedAt.value = System.currentTimeMillis()
                rememberForecast(recentKey, forecast)
                // We don't save "last_spot_id" for current location as it's dynamic
                analytics.log(AnalyticsEvent.ForecastLoadSucceeded("current_location"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = loadErrorMessage(e)
                analytics.log(AnalyticsEvent.ForecastLoadFailed("current_location", e.message ?: e.toString()))
                analytics.recordException(e)
            } finally {
                if (generation == loadGeneration) {
                    _loading.value = false
                }
            }
        }
    }

    private data class SpotLocation(val latitude: Double, val longitude: Double, val name: String?, val country: String?)

    private suspend fun resolveSpot(spotId: String): SpotLocation? {
        ForecastLocations.coordinate(spotId)?.let { (lat, lon) -> return SpotLocation(lat, lon, null, null) }
        val saved = preferenceStore.getString(SpotSearchViewModel.KEY_SAVED_LOCATIONS).first()?.let { raw ->
            runCatching { com.google.gson.Gson().fromJson(raw, Array<SavedLocation>::class.java).toList() }.getOrNull()
        }.orEmpty().firstOrNull { it.spotId == spotId && it.latitude != null && it.longitude != null }
        if (saved != null) return SpotLocation(saved.latitude!!, saved.longitude!!, saved.name, saved.placeDescription)
        return ForecastLocations.city(spotId)?.let { SpotLocation(it.latitude, it.longitude, it.name, it.region) }
    }

    fun retry() {
        val coordinate = retryCoordinate
        if (retryCurrentLocation) {
            loadForecastForCurrentLocation(forceRefresh = true)
        } else if (coordinate != null) {
            loadForecastForCoordinate(coordinate.latitude, coordinate.longitude, coordinate.name, forceRefresh = true)
        } else {
            retrySpotId?.let { loadForecast(it, forceRefresh = true) }
        }
    }

    private suspend fun showStoredForecast(key: String): Boolean {
        val stored = withContext(Dispatchers.IO) { recentForecastStore.load(key) } ?: return false
        val age = System.currentTimeMillis() - stored.fetchedAtMillis
        if (age < 0 || age >= RemoteSettings.current.storedMaxAgeMillis) return false
        val forecast = stored.value.withMix()
        _spotForecast.value = forecast
        _lastUpdatedAt.value = stored.fetchedAtMillis
        _error.value = null
        if (age >= RemoteSettings.current.freshnessMillis) return false
        recentForecasts.store(key, forecast, stored.fetchedAtMillis)
        return true
    }

    private suspend fun saveLastSpot(spotId: String) {
        preferenceStore.saveString("last_spot_id", spotId)
        preferenceStore.remove(KEY_LAST_COORDINATE)
        runCatching { org.forescoop.ventus.ui.widget.ForecastWidgetUpdater.refresh(getApplication()) }
    }

    private suspend fun rememberForecast(key: String, forecast: SpotForecast) {
        val now = System.currentTimeMillis()
        recentForecasts.store(key, forecast, now)
        withContext(Dispatchers.IO) {
            recentForecastStore.save(key, forecast, now)
            recentForecastStore.prune(RemoteSettings.current.recentForecastsKept, RemoteSettings.current.storedMaxAgeMillis, now)
        }
        runCatching { org.forescoop.ventus.ui.widget.ForecastWidgetUpdater.refresh(getApplication()) }
    }

    private fun showRecentForecast(entry: RecentForecastCache.Entry<SpotForecast>) {
        _error.value = null
        _selectedHour.value = null
        _spotForecast.value = entry.value
        _lastUpdatedAt.value = entry.fetchedAtMillis
        _loading.value = false
    }

    private fun isFavoritable(spotId: String): Boolean = !ForecastLocations.isMapPoint(spotId)

    fun toggleFavorite() {
        val currentForecast = _spotForecast.value ?: return
        val spotId = currentForecast.idSpot?.takeIf(::isFavoritable) ?: return
        viewModelScope.launch {
            val willBeFavorite = !favorites.value.contains(spotId)
            if (willBeFavorite) {
                preferenceStore.addFavorite(spotId)
            } else {
                preferenceStore.removeFavorite(spotId)
            }
            analytics.log(AnalyticsEvent.FavoriteToggled(spotId, willBeFavorite))
        }
    }

    fun selectHour(hour: String) {
        _selectedHour.value = hour
    }

    fun selectModel(model: String) {
        val selected = _spotForecast.value?.selectingModel(model) ?: return
        _selectedHour.value = null
        _spotForecast.value = selected
    }

    fun nextHour() {
        val forecast = _spotForecast.value ?: return
        val hours = forecast.dashboardHours(gridHourStep.value)
        val current = _selectedHour.value ?: forecast.currentForecastHour ?: return
        val index = hours.indexOf(current)
        if (index != -1 && index < hours.size - 1) {
            _selectedHour.value = hours[index + 1]
        }
    }

    fun previousHour() {
        val forecast = _spotForecast.value ?: return
        val hours = forecast.dashboardHours(gridHourStep.value)
        val current = _selectedHour.value ?: forecast.currentForecastHour ?: return
        val index = hours.indexOf(current)
        if (index > 0) {
            _selectedHour.value = hours[index - 1]
        }
    }

    fun toggleWindUnit() {
        setWindUnit(windUnit.value.next())
    }

    fun setWindUnit(unit: WindSpeedUnit) {
        viewModelScope.launch { preferenceStore.saveString(PreferenceStore.KEY_WIND_UNIT, unit.name.lowercase()) }
    }

    fun toggleTempUnit() {
        setTempUnit(tempUnit.value.next())
    }

    fun setTempUnit(unit: TemperatureUnit) {
        viewModelScope.launch { preferenceStore.saveString(PreferenceStore.KEY_TEMP_UNIT, if (unit == TemperatureUnit.CELSIUS) "c" else "f") }
    }

    fun togglePrecipUnit() {
        setPrecipUnit(precipitationUnit.value.next())
    }

    fun setPrecipUnit(unit: PrecipitationUnit) {
        viewModelScope.launch { preferenceStore.saveString(PreferenceStore.KEY_PRECIP_UNIT, if (unit == PrecipitationUnit.INCHES) "in" else "mm") }
    }

    fun togglePressureUnit() {
        setPressureUnit(pressureUnit.value.next())
    }

    fun setPressureUnit(unit: PressureUnit) {
        viewModelScope.launch {
            val prefValue = when(unit) {
                PressureUnit.MILLIBARS -> "mbar"
                PressureUnit.INCHES_OF_MERCURY -> "inHg"
                PressureUnit.MILLIMETERS_OF_MERCURY -> "mmHg"
                else -> "hPa"
            }
            preferenceStore.saveString(PreferenceStore.KEY_PRESSURE_UNIT, prefValue)
        }
    }

    fun toggleFreezingLevelUnit() {
        setFreezingLevelUnit(freezingLevelUnit.value.next())
    }

    fun setFreezingLevelUnit(unit: FreezingLevelUnit) {
        viewModelScope.launch { preferenceStore.saveString(PreferenceStore.KEY_FREEZING_LEVEL_UNIT, if (unit == FreezingLevelUnit.FEET) "ft" else "m") }
    }

    fun toggleWaveUnit() {
        setWaveUnit(waveHeightUnit.value.next())
    }

    fun setWaveUnit(unit: WaveHeightUnit) {
        viewModelScope.launch { preferenceStore.saveString(PreferenceStore.KEY_WAVE_HEIGHT_UNIT, if (unit == WaveHeightUnit.FEET) "ft" else "m") }
    }

    fun logout() {
        viewModelScope.launch {
            accountManager.signOut()
        }
    }
}

data class SelectedCoordinate(val latitude: Double, val longitude: Double, val name: String?)

private const val KEY_LAST_COORDINATE = "last_coordinate"

internal object OpenMeteoModels {
    private val defaults = OpenMeteoModel.defaultModels.toSet()

    fun selection(raw: String?): Set<String> =
        raw.orEmpty().split(",").filter { OpenMeteoModel.model(it.trim()) != null }.map { it.trim() }.toSet().ifEmpty { defaults }

    fun defaults(available: Collection<String>): Set<String> =
        defaults.intersect(available.toSet()).ifEmpty { available.toSet() }

    fun stored(ids: Set<String>): String {
        val known = ids.filter { OpenMeteoModel.model(it) != null }.toSet()
        return if (known.isEmpty() || known == defaults) "" else known.sorted().joinToString(",")
    }
}
