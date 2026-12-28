package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.data.map.CoarseLocationProvider
import com.ninemoonsmusic.dbmeter.data.map.ContributionPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.map.MapClusterer
import com.ninemoonsmusic.dbmeter.data.map.MapNoiseMarker
import com.ninemoonsmusic.dbmeter.data.map.SupabaseNoiseMapRepository
import com.ninemoonsmusic.dbmeter.data.map.WorldCitiesIndex
import com.ninemoonsmusic.dbmeter.data.map.WorldNoiseMapRepository
import com.ninemoonsmusic.dbmeter.domain.map.CityEntry
import com.ninemoonsmusic.dbmeter.domain.map.CoarseCell
import com.ninemoonsmusic.dbmeter.domain.map.ContributionPreferencesState
import com.ninemoonsmusic.dbmeter.domain.map.ContributionPreferencesStore
import com.ninemoonsmusic.dbmeter.domain.map.ContributorIdentityPolicy
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.MapTimeWindow
import com.ninemoonsmusic.dbmeter.domain.map.NoiseAggregationEngine
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCell
import com.ninemoonsmusic.dbmeter.domain.map.NoiseReportSubmission
import com.ninemoonsmusic.dbmeter.domain.map.ReportSubmitResult
import com.ninemoonsmusic.dbmeter.domain.map.WorldNoiseResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class MapCameraCommand(
    val lat: Double,
    val lon: Double,
    val zoom: Double,
    val nonce: Long
)

data class LiveMeterSnapshot(
    val estimatedDb: Double = 0.0,
    val weightingMode: String = "A",
    val responseSpeed: String = "FAST",
    val isCalibrated: Boolean = false,
    val isMeasuring: Boolean = false
)

data class WorldMapUiState(
    val selectedWindow: MapTimeWindow = MapTimeWindow.TWENTY_FOUR_HOURS,
    val cells: List<NoiseCell> = emptyList(),
    val markers: List<MapNoiseMarker> = emptyList(),
    val selectedMarker: MapNoiseMarker? = null,
    val currentZoom: Double = 2.0,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val isBackendConfigured: Boolean = BuildConfig.IS_SUPABASE_CONFIGURED,
    val isFromCache: Boolean = false,
    val tileLoadFailed: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L,
    val searchQuery: String = "",
    val searchResults: List<CityEntry> = emptyList(),
    val isSearchExpanded: Boolean = false,
    val showLegend: Boolean = false,
    val showConsentDialog: Boolean = false,
    val contribution: ContributionPreferencesState = ContributionPreferencesState(),
    val isSubmitting: Boolean = false,
    val statusBannerMessage: String? = null,
    val hasLocationPermission: Boolean = false,
    val isLocating: Boolean = false,
    val lastCoarseCell: CoarseCell? = null,
    val cameraCommand: MapCameraCommand? = null
)

/**
 * Coordinates the World Noise Map screen state, viewport-debounced Supabase cell queries,
 * offline bundled city search, spatial clustering, opt-in anonymous contribution consent,
 * and privacy-preserving coarse location lookups.
 */
class WorldMapViewModel internal constructor(
    application: Application,
    private val repository: WorldNoiseMapRepository,
    private val preferencesStore: ContributionPreferencesStore,
    private val networkChecker: () -> Boolean,
    private val cityLoader: suspend () -> List<CityEntry>,
    private val coarseLocationFetcher: suspend () -> CoarseCell?,
    private val locationPermissionChecker: () -> Boolean
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        repository = SupabaseNoiseMapRepository(application),
        preferencesStore = ContributionPreferencesRepository(application),
        networkChecker = { isNetworkAvailable(application) },
        cityLoader = { WorldCitiesIndex.loadFromAssets(application) },
        coarseLocationFetcher = { CoarseLocationProvider.getCoarseCell(application) },
        locationPermissionChecker = { CoarseLocationProvider.hasCoarseLocationPermission(application) }
    )

    private val _uiState = MutableStateFlow(
        WorldMapUiState(
            isBackendConfigured = repository.isConfigured,
            hasLocationPermission = locationPermissionChecker()
        )
    )
    val uiState: StateFlow<WorldMapUiState> = _uiState.asStateFlow()

    private var allCities: List<CityEntry> = emptyList()
    private var currentBounds: GeoBounds = WORLD_BOUNDS
    private var fetchJob: Job? = null
    private var viewportDebounceJob: Job? = null
    private var cameraNonce: Long = 0L
    private var initialized = false

    init {
        viewModelScope.launch {
            preferencesStore.stateFlow.collect { state ->
                _uiState.update { it.copy(contribution = state) }
            }
        }
    }

    fun ensureInitialized() {
        if (initialized) return
        initialized = true
        refreshPermissionFlag()
        viewModelScope.launch {
            allCities = cityLoader()
            val q = _uiState.value.searchQuery
            if (q.isNotBlank()) {
                _uiState.update { it.copy(searchResults = WorldCitiesIndex.search(allCities, q)) }
            }
        }
        val cached = repository.readCachedCells(_uiState.value.selectedWindow)
        if (cached.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    cells = cached,
                    markers = MapClusterer.cluster(cached, it.currentZoom),
                    isFromCache = true
                )
            }
        }
        loadCells(forceRefresh = false)
    }

    fun refreshPermissionFlag() {
        _uiState.update { it.copy(hasLocationPermission = locationPermissionChecker()) }
    }

    fun selectTimeWindow(window: MapTimeWindow) {
        if (_uiState.value.selectedWindow == window) return
        val cached = repository.readCachedCells(window)
        _uiState.update {
            it.copy(
                selectedWindow = window,
                cells = cached,
                markers = MapClusterer.cluster(cached, it.currentZoom),
                selectedMarker = null,
                isFromCache = cached.isNotEmpty(),
                errorMessage = null
            )
        }
        loadCells(forceRefresh = false)
    }

    fun onViewportChanged(bounds: GeoBounds, zoom: Double) {
        val zoomChanged = kotlin.math.abs(zoom - _uiState.value.currentZoom) >= 0.25
        currentBounds = bounds
        if (zoomChanged) {
            _uiState.update {
                it.copy(
                    currentZoom = zoom,
                    markers = MapClusterer.cluster(it.cells, zoom)
                )
            }
        }
        if (!repository.isConfigured) return
        viewportDebounceJob?.cancel()
        viewportDebounceJob = viewModelScope.launch {
            delay(VIEWPORT_DEBOUNCE_MS)
            loadCells(forceRefresh = false)
        }
    }

    fun refresh() {
        _uiState.update { it.copy(tileLoadFailed = false, errorMessage = null, statusBannerMessage = null) }
        loadCells(forceRefresh = true)
    }

    fun onTileLoadFailed() {
        _uiState.update { it.copy(tileLoadFailed = true) }
    }

    fun onTileLoadSucceeded() {
        if (_uiState.value.tileLoadFailed) {
            _uiState.update { it.copy(tileLoadFailed = false) }
        }
    }

    fun onMarkerSelected(marker: MapNoiseMarker?) {
        _uiState.update { it.copy(selectedMarker = marker) }
        if (marker != null && marker.isCluster) {
            emitCameraCommand(marker.lat, marker.lon, (_uiState.value.currentZoom + 2.0).coerceAtMost(12.0))
        }
    }

    fun dismissSelectedMarker() {
        _uiState.update { it.copy(selectedMarker = null) }
    }

    fun toggleSearchExpanded(expanded: Boolean) {
        _uiState.update {
            it.copy(
                isSearchExpanded = expanded,
                searchQuery = if (expanded) it.searchQuery else "",
                searchResults = if (expanded) it.searchResults else emptyList()
            )
        }
    }

    fun updateSearchQuery(query: String) {
        val results = WorldCitiesIndex.search(allCities, query)
        _uiState.update { it.copy(searchQuery = query, searchResults = results) }
    }

    fun selectCity(city: CityEntry) {
        _uiState.update {
            it.copy(
                isSearchExpanded = false,
                searchQuery = "",
                searchResults = emptyList(),
                selectedMarker = null
            )
        }
        emitCameraCommand(city.lat, city.lon, 10.5)
    }

    fun resetCameraToWorld() {
        emitCameraCommand(20.0, 0.0, 1.8)
    }

    fun toggleLegend() {
        _uiState.update { it.copy(showLegend = !it.showLegend) }
    }

    fun openConsentDialog() {
        _uiState.update { it.copy(showConsentDialog = true) }
    }

    fun dismissConsentDialog() {
        viewModelScope.launch {
            preferencesStore.markConsentPrompted()
        }
        _uiState.update { it.copy(showConsentDialog = false) }
    }

    fun setContributionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setContributionEnabled(enabled)
            _uiState.update {
                it.copy(
                    showConsentDialog = false,
                    statusBannerMessage = if (enabled) {
                        "Anonymous contribution enabled (opt-in coarse grid only)."
                    } else {
                        "Anonymous contribution disabled."
                    }
                )
            }
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun locateUserCoarsely() {
        refreshPermissionFlag()
        if (!_uiState.value.hasLocationPermission) {
            _uiState.update {
                it.copy(statusBannerMessage = "Approximate location permission is needed to center on your area.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLocating = true, statusBannerMessage = null) }
            val cell = coarseLocationFetcher()
            if (cell != null) {
                _uiState.update {
                    it.copy(isLocating = false, lastCoarseCell = cell)
                }
                emitCameraCommand(cell.cellLat, cell.cellLon, 10.5)
            } else {
                _uiState.update {
                    it.copy(
                        isLocating = false,
                        statusBannerMessage = "Approximate location is currently unavailable. Try searching for a city."
                    )
                }
            }
        }
    }

    fun submitCurrentReadingAnonymously(snapshot: LiveMeterSnapshot) {
        viewModelScope.launch {
            val state = _uiState.value
            if (!state.contribution.contributionEnabled) {
                _uiState.update { it.copy(showConsentDialog = true) }
                return@launch
            }
            if (!repository.isConfigured) {
                _uiState.update {
                    it.copy(statusBannerMessage = "Community backend is not configured in this beta build.")
                }
                return@launch
            }
            if (!snapshot.isMeasuring || !snapshot.estimatedDb.isFinite() ||
                snapshot.estimatedDb !in NoiseAggregationEngine.MIN_DB..NoiseAggregationEngine.MAX_DB
            ) {
                _uiState.update {
                    it.copy(statusBannerMessage = "Start a live measurement on Meter before contributing a reading.")
                }
                return@launch
            }
            if (!locationPermissionChecker()) {
                _uiState.update {
                    it.copy(statusBannerMessage = "Grant approximate location permission to contribute anonymously.")
                }
                return@launch
            }

            _uiState.update { it.copy(isSubmitting = true, statusBannerMessage = null) }
            val cell = coarseLocationFetcher()
            if (cell == null) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        statusBannerMessage = "Could not determine approximate area cell."
                    )
                }
                return@launch
            }

            val salt = preferencesStore.ensureContributorSalt()
            val contributorHash = ContributorIdentityPolicy.computeContributorHash(salt)
            val qualityJson = JSONObject().apply {
                put("calibrated", snapshot.isCalibrated)
                put("response_speed", snapshot.responseSpeed)
                put("android_sdk", android.os.Build.VERSION.SDK_INT)
            }.toString()

            val submission = NoiseReportSubmission(
                contributorHash = contributorHash,
                coarseLat = cell.cellLat,
                coarseLon = cell.cellLon,
                estimatedDb = snapshot.estimatedDb,
                weightingMode = if (snapshot.weightingMode == "Z") "Z" else "A",
                clientMeasuredAtIso = NoiseAggregationEngine.formatIso8601Utc(System.currentTimeMillis()),
                appVersion = BuildConfig.VERSION_NAME,
                qualityMetaJson = qualityJson
            )

            val result = repository.submitReport(submission)
            val message = when (result) {
                ReportSubmitResult.Accepted ->
                    "Anonymous reading shared for cell ${cell.cellId}. Shown publicly once ≥3 contributors report."
                ReportSubmitResult.RateLimited ->
                    "Rate limit reached. Please wait before submitting another reading."
                ReportSubmitResult.Unconfigured ->
                    "Community backend is not configured in this beta build."
                is ReportSubmitResult.Rejected ->
                    result.reason
                is ReportSubmitResult.NetworkError ->
                    result.message
            }
            _uiState.update {
                it.copy(isSubmitting = false, lastCoarseCell = cell, statusBannerMessage = message)
            }
            if (result is ReportSubmitResult.Accepted) {
                loadCells(forceRefresh = true)
            }
        }
    }

    private fun loadCells(forceRefresh: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val window = _uiState.value.selectedWindow
            val bounds = currentBounds
            val offline = !networkChecker()

            if (!repository.isConfigured) {
                _uiState.update {
                    it.copy(
                        isBackendConfigured = false,
                        isOffline = offline,
                        isLoading = false,
                        isRefreshing = false,
                        cells = emptyList(),
                        markers = emptyList(),
                        errorMessage = null
                    )
                }
                return@launch
            }

            if (offline) {
                val cached = repository.readCachedCells(window)
                _uiState.update {
                    it.copy(
                        isOffline = true,
                        isLoading = false,
                        isRefreshing = false,
                        cells = cached,
                        markers = MapClusterer.cluster(cached, it.currentZoom),
                        isFromCache = cached.isNotEmpty(),
                        errorMessage = if (cached.isEmpty()) "Offline — connect to the internet to load community readings." else null
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isOffline = false,
                    isLoading = it.cells.isEmpty(),
                    isRefreshing = it.cells.isNotEmpty(),
                    errorMessage = null
                )
            }

            when (val result = repository.fetchNoiseCells(window, bounds, forceRefresh)) {
                is WorldNoiseResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBackendConfigured = true,
                            isLoading = false,
                            isRefreshing = false,
                            isFromCache = result.fromCache,
                            cells = result.cells,
                            markers = MapClusterer.cluster(result.cells, it.currentZoom),
                            lastUpdatedMs = result.fetchedAtMs,
                            errorMessage = null
                        )
                    }
                }
                WorldNoiseResult.Unconfigured -> {
                    _uiState.update {
                        it.copy(
                            isBackendConfigured = false,
                            isLoading = false,
                            isRefreshing = false,
                            cells = emptyList(),
                            markers = emptyList(),
                            errorMessage = null
                        )
                    }
                }
                is WorldNoiseResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            cells = if (result.cachedCells.isNotEmpty()) result.cachedCells else it.cells,
                            markers = MapClusterer.cluster(
                                if (result.cachedCells.isNotEmpty()) result.cachedCells else it.cells,
                                it.currentZoom
                            ),
                            isFromCache = result.cachedCells.isNotEmpty(),
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun emitCameraCommand(lat: Double, lon: Double, zoom: Double) {
        cameraNonce++
        _uiState.update {
            it.copy(cameraCommand = MapCameraCommand(lat = lat, lon = lon, zoom = zoom, nonce = cameraNonce))
        }
    }

    companion object {
        val WORLD_BOUNDS = GeoBounds(minLat = -85.0, minLon = -180.0, maxLat = 85.0, maxLon = 180.0)
        private const val VIEWPORT_DEBOUNCE_MS = 350L

        fun isNetworkAvailable(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            // Do not strictly require NET_CAPABILITY_VALIDATED: restricted Wi-Fi and emulators
            // often keep VALIDATED false even when HTTPS requests succeed.
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }
}
