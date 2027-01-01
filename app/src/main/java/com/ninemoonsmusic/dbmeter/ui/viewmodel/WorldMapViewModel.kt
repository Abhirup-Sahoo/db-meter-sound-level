package com.ninemoonsmusic.dbmeter.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ninemoonsmusic.dbmeter.data.map.CoarseLocationProvider
import com.ninemoonsmusic.dbmeter.data.map.NoisePlanetRepository
import com.ninemoonsmusic.dbmeter.data.map.ThirdPartyNoiseRepository
import com.ninemoonsmusic.dbmeter.data.map.WorldCitiesIndex
import com.ninemoonsmusic.dbmeter.data.map.worldMapDataStore
import com.ninemoonsmusic.dbmeter.domain.map.CityEntry
import com.ninemoonsmusic.dbmeter.domain.map.CoarseCell
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog
import com.ninemoonsmusic.dbmeter.domain.map.NoiseDatasetKind
import com.ninemoonsmusic.dbmeter.domain.map.NoiseHistoryFilter
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetAggregator
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetCountryIndex
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetFeature
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetLoadResult
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetReport
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetZipEntry
import com.ninemoonsmusic.dbmeter.domain.map.NoiseVisualizationMode
import com.ninemoonsmusic.dbmeter.domain.map.WorldOverviewSeed
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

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

interface MapLocationPreferenceStore {
    val locationEnabledFlow: Flow<Boolean>
    suspend fun setLocationEnabled(enabled: Boolean)
}

private class DataStoreMapLocationPreferenceStore(
    private val context: Context
) : MapLocationPreferenceStore {
    private val KEY = booleanPreferencesKey("map_location_enabled")
    override val locationEnabledFlow: Flow<Boolean> = context.worldMapDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY] ?: false }

    override suspend fun setLocationEnabled(enabled: Boolean) {
        context.worldMapDataStore.edit { it[KEY] = enabled }
    }
}

data class WorldMapUiState(
    val selectedCountry: String = ThirdPartyNoiseRepository.WORLD_KEY,
    val selectedContinent: NoiseContinent = NoiseContinent.WORLD,
    val isWorldOverview: Boolean = true,
    val availableCountries: List<String> = NoisePlanetRepository.SUPPORTED_COUNTRIES,
    val countryFilterQuery: String = "",
    val overviewContinentsLoaded: Int = 0,
    val countryIndex: NoisePlanetCountryIndex? = null,
    val selectedRegionEntry: NoisePlanetZipEntry? = null,
    val datasetKind: NoiseDatasetKind = NoiseDatasetKind.AREA_HEXAGON,
    val visualizationMode: NoiseVisualizationMode = NoiseVisualizationMode.HEATMAP,
    val historyFilter: NoiseHistoryFilter = NoiseHistoryFilter.ALL,
    val allRegionFeatures: List<NoisePlanetFeature> = emptyList(),
    val visibleFeatures: List<NoisePlanetFeature> = emptyList(),
    val selectedFeature: NoisePlanetFeature? = null,
    val activeReport: NoisePlanetReport? = null,
    val currentZoom: Double = 0.45,
    val isLoadingIndex: Boolean = false,
    val isLoadingRegion: Boolean = false,
    val isOffline: Boolean = false,
    val isFromCache: Boolean = false,
    val isOfflineFallback: Boolean = false,
    val tileLoadFailed: Boolean = false,
    val datasetDateLabel: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val searchResults: List<CityEntry> = emptyList(),
    val matchedRegionEntries: List<NoisePlanetZipEntry> = emptyList(),
    val isSearchExpanded: Boolean = false,
    val showLegend: Boolean = true,
    val showReportPanel: Boolean = false,
    val showRegionPicker: Boolean = false,
    val showCountryPicker: Boolean = false,
    val locationEnabled: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isLocating: Boolean = false,
    val lastCoarseCell: CoarseCell? = null,
    val cameraCommand: MapCameraCommand? = null
) {
    val isLoading: Boolean get() = isLoadingIndex || isLoadingRegion
}

/**
 * Drives the read-only World Noise Map backed by free third-party Noise-Planet / NoiseCapture
 * GeoJSON archives (ODbL 1.0 / DbCL 1.0) and MapLibre + OpenFreeMap vector tiles.
 *
 * - Never uploads user noise readings or coordinates.
 * - Location toggle defaults to OFF; enabling it uses coarse location strictly locally to center the map.
 * - Never labels historical NoiseCapture datasets as live measurements.
 */
class WorldMapViewModel internal constructor(
    application: Application,
    private val noiseRepository: ThirdPartyNoiseRepository,
    private val locationPrefs: MapLocationPreferenceStore,
    private val networkChecker: () -> Boolean,
    private val cityLoader: suspend () -> List<CityEntry>,
    private val coarseLocationFetcher: suspend () -> CoarseCell?,
    private val locationPermissionChecker: () -> Boolean
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        noiseRepository = NoisePlanetRepository(application),
        locationPrefs = DataStoreMapLocationPreferenceStore(application),
        networkChecker = { isNetworkAvailable(application) },
        cityLoader = { WorldCitiesIndex.loadFromAssets(application) },
        coarseLocationFetcher = { CoarseLocationProvider.getCoarseCell(application) },
        locationPermissionChecker = { CoarseLocationProvider.hasCoarseLocationPermission(application) }
    )

    private val _uiState = MutableStateFlow(
        WorldMapUiState(
            hasLocationPermission = locationPermissionChecker(),
            isOffline = !networkChecker()
        )
    )
    val uiState: StateFlow<WorldMapUiState> = _uiState.asStateFlow()

    private var allCities: List<CityEntry> = emptyList()
    private var currentBounds: GeoBounds = WORLD_BOUNDS
    private var indexJob: Job? = null
    private var regionJob: Job? = null
    private var overviewJob: Job? = null
    private var locateJob: Job? = null
    private var cameraNonce: Long = 0L
    private var initialized = false

    init {
        viewModelScope.launch {
            locationPrefs.locationEnabledFlow.collect { enabled ->
                _uiState.update { it.copy(locationEnabled = enabled) }
                if (!enabled) {
                    locateJob?.cancel()
                    _uiState.update { it.copy(isLocating = false, lastCoarseCell = null) }
                }
            }
        }
    }

    fun ensureInitialized() {
        if (initialized) return
        initialized = true
        refreshPermissionFlag()
        viewModelScope.launch {
            allCities = cityLoader()
        }
        viewModelScope.launch {
            val allCountries = noiseRepository.loadAvailableCountries(forceRefresh = false)
            if (allCountries.isNotEmpty()) {
                _uiState.update { it.copy(availableCountries = allCountries) }
            }
        }
        loadWorldOverview(forceRefresh = false)
    }

    fun loadWorldOverview(forceRefresh: Boolean = false) {
        regionJob?.cancel()
        indexJob?.cancel()
        overviewJob?.cancel()
        overviewJob = viewModelScope.launch {
            val offline = !networkChecker()
            currentBounds = WORLD_BOUNDS
            _uiState.update {
                it.copy(
                    isWorldOverview = true,
                    selectedCountry = ThirdPartyNoiseRepository.WORLD_KEY,
                    selectedContinent = NoiseContinent.WORLD,
                    selectedRegionEntry = null,
                    countryIndex = null,
                    selectedFeature = null,
                    showCountryPicker = false,
                    isLoadingRegion = true,
                    isOffline = offline,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            emitCameraCommand(
                NoiseContinent.WORLD.centerLat,
                NoiseContinent.WORLD.centerLon,
                NoiseContinent.WORLD.defaultZoom
            )

            val loadedContinents = mutableSetOf<NoiseContinent>()
            val combined = mutableListOf<NoisePlanetFeature>()
            var anyFromCache = false
            var anyOfflineFallback = false
            var latestDate = ""
            var latestDateMs = Long.MIN_VALUE

            val seedResults = coroutineScope {
                NoiseCountryCatalog.WORLD_OVERVIEW_SEEDS.map { seed ->
                    async { loadSeedFeatures(seed, forceRefresh) }
                }.awaitAll()
            }

            for ((seed, features, dateLabel, fromCache, isFallback) in seedResults) {
                if (features.isNotEmpty()) {
                    loadedContinents += seed.continent
                    combined += features
                    if (fromCache) anyFromCache = true
                    if (isFallback) anyOfflineFallback = true
                    val parsedMs = parseHttpDateMs(dateLabel)
                    if (dateLabel.isNotBlank() && parsedMs >= latestDateMs) {
                        latestDateMs = parsedMs
                        latestDate = dateLabel
                    }
                }
            }

            val filtered = applyFilters(combined, _uiState.value.historyFilter, bounds = null)
            val report = NoisePlanetAggregator.buildReport(
                title = "Global Overview",
                country = "Worldwide",
                regionName = "${loadedContinents.size} of 7 continents sampled",
                features = filtered,
                datasetUpdateDate = latestDate.ifBlank { "Archive dates vary by country" },
                isFromCache = anyFromCache
            ).copy(
                coverageLabel = "7-continent real Noise-Planet sample (zoom or pick any of ${_uiState.value.availableCountries.size} country archives for detail)"
            )

            _uiState.update {
                it.copy(
                    allRegionFeatures = combined,
                    visibleFeatures = filtered,
                    overviewContinentsLoaded = loadedContinents.size,
                    activeReport = report,
                    datasetDateLabel = latestDate,
                    isLoadingRegion = false,
                    isFromCache = anyFromCache,
                    isOfflineFallback = anyOfflineFallback,
                    isOffline = offline || anyOfflineFallback,
                    statusMessage = if (combined.isEmpty()) {
                        "No cached worldwide noise data available while offline. Reconnect and refresh."
                    } else {
                        null
                    }
                )
            }
        }
    }

    private data class SeedLoadTuple(
        val seed: WorldOverviewSeed,
        val features: List<NoisePlanetFeature>,
        val dateLabel: String,
        val fromCache: Boolean,
        val isOfflineFallback: Boolean
    )

    private suspend fun loadSeedFeatures(seed: WorldOverviewSeed, forceRefresh: Boolean): SeedLoadTuple {
        val idxResult = noiseRepository.loadCountryIndex(seed.country, forceRefresh)
        val idx = (idxResult as? NoisePlanetLoadResult.Success)?.data
            ?: noiseRepository.readCachedCountryIndex(seed.country)
            ?: return SeedLoadTuple(seed, emptyList(), "", false, true)
        val entry = idx.entries.firstOrNull { it.fileName == seed.preferredEntryName }
            ?: idx.areaEntries.filter { it.compressedSize in 2_000..150_000 }.minByOrNull { it.compressedSize }
            ?: idx.areaEntries.firstOrNull()
            ?: return SeedLoadTuple(seed, emptyList(), idx.datasetDateLabel, false, false)

        return when (val r = noiseRepository.loadRegionFeatures(idx, entry, bounds = null, forceRefresh = forceRefresh)) {
            is NoisePlanetLoadResult.Success -> SeedLoadTuple(seed, r.data, r.datasetDate, r.fromCache, r.isOfflineFallback)
            else -> SeedLoadTuple(seed, emptyList(), idx.datasetDateLabel, false, false)
        }
    }

    fun updateCountryFilterQuery(query: String) {
        _uiState.update { it.copy(countryFilterQuery = query) }
    }

    fun focusOverviewSeed(seed: WorldOverviewSeed) {
        _uiState.update {
            it.copy(
                selectedContinent = seed.continent,
                showCountryPicker = false
            )
        }
        emitCameraCommand(seed.focusLat, seed.focusLon, seed.focusZoom)
    }

    fun refreshPermissionFlag() {
        _uiState.update { it.copy(hasLocationPermission = locationPermissionChecker()) }
    }

    fun selectCountry(country: String) {
        if (country.equals(ThirdPartyNoiseRepository.WORLD_KEY, ignoreCase = true)) {
            loadWorldOverview(forceRefresh = false)
            return
        }
        val info = NoiseCountryCatalog.findByName(country)
        if (country == _uiState.value.selectedCountry && !_uiState.value.isWorldOverview && _uiState.value.countryIndex != null) {
            _uiState.update { it.copy(showCountryPicker = false) }
            if (info != null) emitCameraCommand(info.centerLat, info.centerLon, info.defaultZoom)
            return
        }
        overviewJob?.cancel()
        regionJob?.cancel()
        _uiState.update {
            it.copy(
                isWorldOverview = false,
                selectedCountry = country,
                selectedContinent = info?.continent ?: it.selectedContinent,
                countryIndex = null,
                selectedRegionEntry = null,
                allRegionFeatures = emptyList(),
                visibleFeatures = emptyList(),
                selectedFeature = null,
                activeReport = null,
                matchedRegionEntries = emptyList(),
                showCountryPicker = false,
                errorMessage = null,
                statusMessage = null
            )
        }
        if (info != null) {
            emitCameraCommand(info.centerLat, info.centerLon, info.defaultZoom)
        }
        loadCountryIndex(forceRefresh = false)
    }

    fun selectContinent(continent: NoiseContinent) {
        _uiState.update { it.copy(selectedContinent = continent) }
        emitCameraCommand(continent.centerLat, continent.centerLon, continent.defaultZoom)
    }

    fun selectVisualizationMode(mode: NoiseVisualizationMode) {
        _uiState.update { it.copy(visualizationMode = mode) }
    }

    fun toggleCountryPicker(show: Boolean = !_uiState.value.showCountryPicker) {
        _uiState.update {
            it.copy(
                showCountryPicker = show,
                isSearchExpanded = if (show) false else it.isSearchExpanded
            )
        }
    }

    fun recenterOnLocation() {
        val cached = _uiState.value.lastCoarseCell
        if (cached != null && _uiState.value.locationEnabled) {
            emitCameraCommand(cached.cellLat, cached.cellLon, 11.5)
        } else {
            locateUserCoarsely()
        }
    }

    fun selectDatasetKind(kind: NoiseDatasetKind) {
        if (_uiState.value.datasetKind == kind) return
        val state = _uiState.value
        val index = state.countryIndex
        _uiState.update {
            it.copy(
                datasetKind = kind,
                selectedFeature = null,
                matchedRegionEntries = index?.let { idx ->
                    NoisePlanetRepository.matchEntries(idx.entries, state.searchQuery, kind, maxResults = 40)
                }.orEmpty()
            )
        }
        // If current district also exists in the newly selected dataset kind, load it immediately
        val current = state.selectedRegionEntry
        if (index != null && current != null) {
            val counterpart = index.entries.firstOrNull {
                it.kind == kind &&
                    it.stateName.equals(current.stateName, ignoreCase = true) &&
                    it.districtName.equals(current.districtName, ignoreCase = true)
            }
            if (counterpart != null) {
                selectRegionEntry(counterpart)
            }
        }
    }

    fun selectHistoryFilter(filter: NoiseHistoryFilter) {
        if (_uiState.value.historyFilter == filter) return
        _uiState.update { state ->
            val filtered = applyFilters(
                all = state.allRegionFeatures,
                filter = filter,
                bounds = if (state.isWorldOverview) null else currentBounds
            )
            val report = when {
                state.isWorldOverview -> NoisePlanetAggregator.buildReport(
                    title = "Global Overview",
                    country = "Worldwide",
                    regionName = "${state.overviewContinentsLoaded} of 7 continents sampled",
                    features = filtered,
                    datasetUpdateDate = state.datasetDateLabel.ifBlank { "Archive dates vary by country" },
                    isFromCache = state.isFromCache
                ).copy(
                    coverageLabel = "7-continent real Noise-Planet sample (zoom or pick any of ${state.availableCountries.size} country archives for detail)"
                )
                else -> state.selectedRegionEntry?.let { entry ->
                    NoisePlanetAggregator.buildReport(
                        title = entry.regionDisplayName,
                        country = entry.country,
                        regionName = entry.regionDisplayName,
                        features = filtered,
                        datasetUpdateDate = state.datasetDateLabel.ifBlank { entry.entryDate },
                        isFromCache = state.isFromCache
                    )
                }
            }
            state.copy(
                historyFilter = filter,
                visibleFeatures = filtered,
                selectedFeature = null,
                activeReport = report
            )
        }
    }

    fun selectRegionByName(query: String) {
        val index = _uiState.value.countryIndex ?: return
        val match = NoisePlanetRepository.matchEntries(
            entries = index.entries,
            query = query,
            preferredKind = _uiState.value.datasetKind,
            maxResults = 1
        ).firstOrNull()
        if (match != null) {
            selectRegionEntry(match)
        } else {
            _uiState.update {
                it.copy(
                    statusMessage = "No third-party noise measurements available for this area.",
                    showReportPanel = false
                )
            }
        }
    }

    fun selectRegionEntry(entry: NoisePlanetZipEntry, forceRefresh: Boolean = false) {
        val index = _uiState.value.countryIndex ?: return
        _uiState.update {
            it.copy(
                selectedRegionEntry = entry,
                selectedFeature = null,
                showRegionPicker = false,
                isSearchExpanded = false,
                errorMessage = null,
                statusMessage = null
            )
        }
        loadRegion(index, entry, forceRefresh = forceRefresh, flyToBounds = true)
    }

    fun onViewportChanged(bounds: GeoBounds, zoom: Double) {
        currentBounds = bounds
        _uiState.update { state ->
            val filtered = applyFilters(
                all = state.allRegionFeatures,
                filter = state.historyFilter,
                bounds = if (state.isWorldOverview) null else bounds
            )
            state.copy(
                currentZoom = zoom,
                visibleFeatures = filtered
            )
        }
    }

    fun onFeatureSelected(feature: NoisePlanetFeature?) {
        val state = _uiState.value
        if (feature == null) {
            _uiState.update { it.copy(selectedFeature = null) }
            return
        }
        val report = NoisePlanetAggregator.buildReport(
            title = feature.regionName,
            country = feature.country,
            regionName = feature.regionName,
            features = listOf(feature),
            datasetUpdateDate = state.datasetDateLabel.ifBlank { "Unknown date" },
            isFromCache = state.isFromCache
        )
        _uiState.update {
            it.copy(
                selectedFeature = feature,
                activeReport = report,
                showReportPanel = true
            )
        }
    }

    fun dismissFeatureSelection() {
        _uiState.update { it.copy(selectedFeature = null, showReportPanel = false) }
    }

    fun toggleReportPanel() {
        _uiState.update { state ->
            val next = !state.showReportPanel
            val report = if (next && state.activeReport == null && state.selectedRegionEntry != null) {
                NoisePlanetAggregator.buildReport(
                    title = state.selectedRegionEntry.regionDisplayName,
                    country = state.selectedRegionEntry.country,
                    regionName = state.selectedRegionEntry.regionDisplayName,
                    features = state.visibleFeatures.ifEmpty { state.allRegionFeatures },
                    datasetUpdateDate = state.datasetDateLabel.ifBlank { state.selectedRegionEntry.entryDate },
                    isFromCache = state.isFromCache
                )
            } else {
                state.activeReport
            }
            state.copy(showReportPanel = next, activeReport = report)
        }
    }

    fun toggleRegionPicker(show: Boolean) {
        _uiState.update { it.copy(showRegionPicker = show) }
    }

    fun toggleSearchExpanded(expanded: Boolean) {
        _uiState.update {
            it.copy(
                isSearchExpanded = expanded,
                searchQuery = if (expanded) it.searchQuery else "",
                searchResults = if (expanded) it.searchResults else emptyList(),
                matchedRegionEntries = if (expanded) {
                    it.countryIndex?.let { idx ->
                        NoisePlanetRepository.matchEntries(idx.entries, "", it.datasetKind, maxResults = 40)
                    }.orEmpty()
                } else {
                    it.countryIndex?.let { idx ->
                        NoisePlanetRepository.matchEntries(idx.entries, "", it.datasetKind, maxResults = 40)
                    }.orEmpty()
                }
            )
        }
    }

    fun updateSearchQuery(query: String) {
        val state = _uiState.value
        val cities = WorldCitiesIndex.search(allCities, query)
        val regions = state.countryIndex?.let { idx ->
            NoisePlanetRepository.matchEntries(idx.entries, query, state.datasetKind, maxResults = 25)
        }.orEmpty()
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchResults = cities,
                matchedRegionEntries = regions
            )
        }
    }

    fun selectCity(city: CityEntry) {
        _uiState.update {
            it.copy(
                isSearchExpanded = false,
                searchQuery = "",
                searchResults = emptyList(),
                selectedFeature = null
            )
        }
        emitCameraCommand(city.lat, city.lon, 11.5)
        // Automatically load matching third-party region dataset if available in the active country index
        val index = _uiState.value.countryIndex
        if (index != null) {
            val match = NoisePlanetRepository.matchEntries(
                entries = index.entries,
                query = city.name,
                preferredKind = _uiState.value.datasetKind,
                maxResults = 1
            ).firstOrNull()
            if (match != null) {
                selectRegionEntry(match)
            } else {
                _uiState.update {
                    it.copy(
                        selectedRegionEntry = null,
                        allRegionFeatures = emptyList(),
                        visibleFeatures = emptyList(),
                        activeReport = null,
                        statusMessage = "No third-party noise measurements available for this area."
                    )
                }
            }
        }
    }

    fun resetCameraToCountry() {
        if (_uiState.value.isWorldOverview) {
            emitCameraCommand(
                NoiseContinent.WORLD.centerLat,
                NoiseContinent.WORLD.centerLon,
                NoiseContinent.WORLD.defaultZoom
            )
            return
        }
        val info = NoiseCountryCatalog.findByName(_uiState.value.selectedCountry)
        if (info != null) {
            emitCameraCommand(info.centerLat, info.centerLon, info.defaultZoom)
        } else {
            emitCameraCommand(
                NoiseContinent.WORLD.centerLat,
                NoiseContinent.WORLD.centerLon,
                NoiseContinent.WORLD.defaultZoom
            )
        }
    }

    fun toggleLegend() {
        _uiState.update { it.copy(showLegend = !it.showLegend) }
    }

    fun refresh() {
        _uiState.update { it.copy(tileLoadFailed = false, errorMessage = null, statusMessage = null) }
        val state = _uiState.value
        val index = state.countryIndex
        val entry = state.selectedRegionEntry
        when {
            state.isWorldOverview -> loadWorldOverview(forceRefresh = true)
            index != null && entry != null -> loadRegion(index, entry, forceRefresh = true, flyToBounds = false)
            else -> loadCountryIndex(forceRefresh = true)
        }
    }

    fun onTileLoadFailed() {
        _uiState.update { it.copy(tileLoadFailed = true) }
    }

    fun onTileLoadSucceeded() {
        if (_uiState.value.tileLoadFailed) {
            _uiState.update { it.copy(tileLoadFailed = false) }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    /**
     * Explicit Location ON/OFF toggle:
     * - OFF stops any pending lookup immediately and discards the cached coarse cell.
     * - ON uses coarse location ONLY locally to center the map (never uploaded anywhere).
     */
    fun setLocationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            locationPrefs.setLocationEnabled(enabled)
        }
        if (!enabled) {
            locateJob?.cancel()
            _uiState.update {
                it.copy(
                    locationEnabled = false,
                    isLocating = false,
                    lastCoarseCell = null,
                    statusMessage = "Location turned OFF. Manual map navigation remains available."
                )
            }
            return
        }
        _uiState.update { it.copy(locationEnabled = true, statusMessage = null) }
        locateUserCoarsely()
    }

    fun locateUserCoarsely() {
        refreshPermissionFlag()
        if (!_uiState.value.locationEnabled) return
        if (!_uiState.value.hasLocationPermission) {
            _uiState.update {
                it.copy(statusMessage = "Grant approximate location permission to center on your area.")
            }
            return
        }
        locateJob?.cancel()
        locateJob = viewModelScope.launch {
            _uiState.update { it.copy(isLocating = true, statusMessage = null) }
            val cell = coarseLocationFetcher()
            if (!_uiState.value.locationEnabled) {
                _uiState.update { it.copy(isLocating = false, lastCoarseCell = null) }
                return@launch
            }
            if (cell != null) {
                _uiState.update { it.copy(isLocating = false, lastCoarseCell = cell) }
                emitCameraCommand(cell.cellLat, cell.cellLon, 11.5)
            } else {
                _uiState.update {
                    it.copy(
                        isLocating = false,
                        statusMessage = "Approximate location unavailable. Search or select a region manually."
                    )
                }
            }
        }
    }

    private fun loadCountryIndex(forceRefresh: Boolean) {
        indexJob?.cancel()
        indexJob = viewModelScope.launch {
            val country = _uiState.value.selectedCountry
            val offline = !networkChecker()
            _uiState.update { it.copy(isOffline = offline, isLoadingIndex = it.countryIndex == null, errorMessage = null) }

            when (val result = noiseRepository.loadCountryIndex(country, forceRefresh)) {
                is NoisePlanetLoadResult.Success -> {
                    val idx = result.data
                    val matches = NoisePlanetRepository.matchEntries(
                        idx.entries,
                        _uiState.value.searchQuery,
                        _uiState.value.datasetKind,
                        maxResults = 40
                    )
                    _uiState.update {
                        it.copy(
                            countryIndex = idx,
                            datasetDateLabel = result.datasetDate,
                            matchedRegionEntries = matches,
                            isLoadingIndex = false,
                            isFromCache = result.fromCache,
                            isOfflineFallback = result.isOfflineFallback,
                            isOffline = offline || result.isOfflineFallback,
                            errorMessage = null
                        )
                    }
                    // Auto-select a lightweight starter region so the map displays real data immediately
                    if (_uiState.value.selectedRegionEntry == null) {
                        val starter = if (country == ThirdPartyNoiseRepository.DEFAULT_COUNTRY) {
                            NoisePlanetRepository.matchEntries(
                                idx.entries,
                                "Kolkata",
                                NoiseDatasetKind.AREA_HEXAGON,
                                maxResults = 1
                            ).firstOrNull()
                        } else {
                            null
                        } ?: idx.areaEntries.filter { it.compressedSize in 2_000..150_000 }
                            .minByOrNull { it.compressedSize }
                            ?: idx.areaEntries.minByOrNull { it.compressedSize }
                        if (starter != null) {
                            loadRegion(idx, starter, forceRefresh = false, flyToBounds = country != ThirdPartyNoiseRepository.DEFAULT_COUNTRY)
                        }
                    }
                }
                is NoisePlanetLoadResult.Empty -> {
                    _uiState.update {
                        it.copy(
                            isLoadingIndex = false,
                            errorMessage = result.message,
                            datasetDateLabel = result.datasetDate.orEmpty()
                        )
                    }
                }
                is NoisePlanetLoadResult.Offline -> {
                    _uiState.update {
                        it.copy(
                            isLoadingIndex = false,
                            isOffline = true,
                            errorMessage = result.message
                        )
                    }
                }
                is NoisePlanetLoadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingIndex = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun loadRegion(
        index: NoisePlanetCountryIndex,
        entry: NoisePlanetZipEntry,
        forceRefresh: Boolean,
        flyToBounds: Boolean
    ) {
        regionJob?.cancel()
        regionJob = viewModelScope.launch {
            val offline = !networkChecker()
            _uiState.update {
                it.copy(
                    selectedRegionEntry = entry,
                    selectedFeature = null,
                    activeReport = null,
                    allRegionFeatures = emptyList(),
                    visibleFeatures = emptyList(),
                    isLoadingRegion = true,
                    isOffline = offline,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            when (val result = noiseRepository.loadRegionFeatures(index, entry, bounds = null, forceRefresh = forceRefresh)) {
                is NoisePlanetLoadResult.Success -> {
                    val features = result.data
                    val filtered = applyFilters(features, _uiState.value.historyFilter, bounds = null)
                    val report = NoisePlanetAggregator.buildReport(
                        title = entry.regionDisplayName,
                        country = entry.country,
                        regionName = entry.regionDisplayName,
                        features = filtered,
                        datasetUpdateDate = result.datasetDate,
                        isFromCache = result.fromCache
                    )
                    _uiState.update {
                        it.copy(
                            allRegionFeatures = features,
                            visibleFeatures = filtered,
                            activeReport = report,
                            isLoadingRegion = false,
                            isFromCache = result.fromCache,
                            isOfflineFallback = result.isOfflineFallback,
                            isOffline = offline || result.isOfflineFallback,
                            datasetDateLabel = result.datasetDate,
                            errorMessage = null,
                            statusMessage = if (filtered.isEmpty()) {
                                "No third-party noise measurements available for this area."
                            } else {
                                null
                            }
                        )
                    }
                    if (flyToBounds && features.isNotEmpty()) {
                        val avgLat = features.map { it.centerLat }.average()
                        val avgLon = features.map { it.centerLon }.average()
                        emitCameraCommand(avgLat, avgLon, if (entry.kind == NoiseDatasetKind.AREA_HEXAGON) 13.0 else 11.0)
                    }
                }
                is NoisePlanetLoadResult.Empty -> {
                    _uiState.update {
                        it.copy(
                            allRegionFeatures = emptyList(),
                            visibleFeatures = emptyList(),
                            activeReport = null,
                            isLoadingRegion = false,
                            statusMessage = "No third-party noise measurements available for this area."
                        )
                    }
                }
                is NoisePlanetLoadResult.Offline -> {
                    _uiState.update {
                        it.copy(
                            allRegionFeatures = emptyList(),
                            visibleFeatures = emptyList(),
                            activeReport = null,
                            isLoadingRegion = false,
                            isOffline = true,
                            errorMessage = result.message
                        )
                    }
                }
                is NoisePlanetLoadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            allRegionFeatures = emptyList(),
                            visibleFeatures = emptyList(),
                            activeReport = null,
                            isLoadingRegion = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun applyFilters(
        all: List<NoisePlanetFeature>,
        filter: NoiseHistoryFilter,
        bounds: GeoBounds?
    ): List<NoisePlanetFeature> {
        val minYear = filter.minYearInclusive
        return all.filter { feat ->
            val yearOk = minYear == null || (feat.latestYear != null && feat.latestYear!! >= minYear)
            val boundsOk = bounds == null || bounds.contains(feat.centerLat, feat.centerLon)
            yearOk && boundsOk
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
        val INDIA_BOUNDS = GeoBounds(minLat = 6.0, minLon = 67.0, maxLat = 37.5, maxLon = 98.0)

        val INDIA_QUICK_REGIONS = listOf(
            "Kolkata",
            "Mumbai City",
            "Bangalore",
            "Delhi",
            "Chennai",
            "Hyderabad",
            "Pune"
        )

        private fun parseHttpDateMs(raw: String): Long {
            if (raw.isBlank()) return Long.MIN_VALUE
            return runCatching {
                java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", java.util.Locale.US)
                    .parse(raw.trim())?.time ?: Long.MIN_VALUE
            }.getOrDefault(Long.MIN_VALUE)
        }

        fun isNetworkAvailable(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }
}
