package org.forescoop.ventus.ui.dashboard

import org.forescoop.ventus.data.provider.ForecastModelInfo
import org.forescoop.ventus.data.provider.ForecastProviderRegistry
import org.forescoop.ventus.data.location.ForecastLocations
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
import org.forescoop.ventus.ui.common.ForecastSelection
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelSelection
import org.forescoop.ventus.data.provider.ForecastProvider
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
        val summary: String,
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
    private val provider: ForecastProvider,
    private val locationTracker: LocationTracker
) : AndroidViewModel(application) {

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
    private var retrySpotId: String? = null

    val windUnit = preferenceStore.getString(PreferenceStore.KEY_WIND_UNIT)
        .map { WindSpeedUnit.fromWindguruPreference(it) ?: WindSpeedUnit.KNOTS }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WindSpeedUnit.KNOTS)

    val tempUnit = preferenceStore.getString(PreferenceStore.KEY_TEMP_UNIT)
        .map { TemperatureUnit.fromWindguruPreference(it) ?: TemperatureUnit.CELSIUS }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TemperatureUnit.CELSIUS)

    val gridHourStep = preferenceStore.getInt(PreferenceStore.KEY_GRID_HOUR_STEP, 3)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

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
        .map { raw -> ForecastModelSelection.selection(raw) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val displayedForecast: StateFlow<SpotForecast?> = combine(
        _spotForecast, selectedModelIds, ForecastPrecipitationSettings.mixMode
    ) { forecast, ids, mode ->
        forecast?.restrictedTo(ids)?.withMix(mode)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val availableModels: StateFlow<List<ForecastModel>> = _spotForecast
        .map { forecast -> forecast?.forecasts?.filter { it.model != MIX_MODEL_ID && it.info != null && it.model !in RemoteSettings.current.hiddenModelIds }.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun modelGroups(): List<ForecastModelGroup> {
        val hidden = RemoteSettings.current.hiddenModelIds
        val providers = ForecastProviderRegistry.providers
        val groups = providers.map { source -> ForecastModelGroup(source.name, source.models.filter { it.id !in hidden }) }
        val known = groups.flatMap { group -> group.models.map { it.id } }.toSet()
        val extra = availableModels.value.mapNotNull { model ->
            model.model?.takeIf { it !in known }?.let { ForecastModelInfo(it, model.info?.modelName ?: it, "") }
        }
        return (groups + listOfNotNull(extra.takeIf { it.isNotEmpty() }?.let { ForecastModelGroup("", it) })).filter { it.models.isNotEmpty() }
    }

    fun setModelSelection(ids: Set<String>) {
        val forecast = _spotForecast.value ?: return
        val shown = availableModels.value.mapNotNull { it.model } + modelGroups().flatMap { group -> group.models.map { it.id } }
        val value = ForecastModelSelection.stored(ForecastModelSelection.afterChoosing(ids, selectedModelIds.value, shown))
        viewModelScope.launch { preferenceStore.saveString(modelSelectionKey(forecast), value) }
    }

    fun modelShares(forecast: SpotForecast): Map<String, Double> = forecast.modelShares()

    private fun modelSelectionKey(forecast: SpotForecast): String =
        "selected_models_${forecast.idSpot?.takeIf { it.isNotBlank() } ?: "coordinate"}"

    val uiState: StateFlow<DashboardUiState> = combine(
        displayedForecast, _selectedHour, windUnit, tempUnit, 
        precipitationUnit, pressureUnit, freezingLevelUnit, waveHeightUnit,
        _error, _loading
    ) { args ->
        val forecast = args[0] as? SpotForecast
        val hourOverride = args[1] as? String
        val wind = args[2] as WindSpeedUnit
        val temp = args[3] as TemperatureUnit
        val precip = args[4] as PrecipitationUnit
        val pressure = args[5] as PressureUnit
        val freezing = args[6] as FreezingLevelUnit
        val wave = args[7] as WaveHeightUnit
        val error = args[8] as? String
        val loading = args[9] as Boolean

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
                    summary = summary,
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

    private var requestedSpotId: String? = null
    private var initialSelectionDone = false

    init {
        viewModelScope.launch {
            val lastCoordinate = ForecastSelection.lastCoordinate(preferenceStore)
            val lastSpotId = preferenceStore.getString(ForecastSelection.KEY_LAST_SPOT).first()
            val knownSpotId = ForecastSelection.knownSpotId(preferenceStore, lastSpotId)
            val requested = requestedSpotId
            requestedSpotId = null
            initialSelectionDone = true
            when {
                requested != null -> openSpot(requested)
                lastCoordinate != null -> loadForecastForCoordinate(lastCoordinate.latitude, lastCoordinate.longitude, lastCoordinate.name)
                else -> loadForecast(knownSpotId)
            }
        }
    }

    fun openSpot(spotId: String) {
        if (!initialSelectionDone) {
            requestedSpotId = spotId
            return
        }
        if (ForecastLocations.isMapPoint(spotId)) {
            viewModelScope.launch {
                val last = ForecastSelection.lastCoordinate(preferenceStore)
                val point = ForecastLocations.coordinate(spotId)
                when {
                    point == null || (last != null && ForecastLocations.coordinateId(last.latitude, last.longitude) == spotId) ->
                        last?.let { loadForecastForCoordinate(it.latitude, it.longitude, it.name) }
                    else -> loadForecastForCoordinate(point.first, point.second, null)
                }
            }
            return
        }
        loadForecast(spotId)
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
                val location = ForecastSelection.spot(preferenceStore, spotId)
                if (location == null) {
                    _error.value = string(R.string.location_saved_with_old_source)
                    return@launch
                }
                val forecast = provider.forecast(
                    ForecastLocation(location.latitude, location.longitude, location.name, country = location.country, spotId = spotId)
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
                runCatching { org.forescoop.ventus.ui.widget.ForecastWidgetUpdater.refresh(getApplication()) }
                val recentKey = RecentForecastCache.coordinateKey(latitude, longitude)
                if (!forceRefresh) {
                    recentForecasts.fresh(recentKey)?.let { entry ->
                        showRecentForecast(entry)
                        return@launch
                    }
                    if (showStoredForecast(recentKey)) return@launch
                }
                val forecast = provider.forecast(ForecastLocation(latitude, longitude, name)).named(name).withMix()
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

                val name = locationTracker.placeName(location.latitude, location.longitude)
                val forecast = provider.forecast(ForecastLocation(location.latitude, location.longitude, name)).withMix()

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
}

data class SelectedCoordinate(val latitude: Double, val longitude: Double, val name: String?)

private const val KEY_LAST_COORDINATE = ForecastSelection.KEY_LAST_COORDINATE

