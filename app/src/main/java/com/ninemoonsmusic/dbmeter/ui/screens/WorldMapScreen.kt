package com.ninemoonsmusic.dbmeter.ui.screens

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.NoiseContinent
import com.ninemoonsmusic.dbmeter.domain.map.NoiseCountryCatalog
import com.ninemoonsmusic.dbmeter.domain.map.NoiseDatasetKind
import com.ninemoonsmusic.dbmeter.domain.map.NoiseHistoryFilter
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetFeature
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetReport
import com.ninemoonsmusic.dbmeter.domain.map.NoiseScalePalette
import com.ninemoonsmusic.dbmeter.domain.map.NoiseVisualizationMode
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassCard
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassIconButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.glass.LocalPrefersReducedMotion
import com.ninemoonsmusic.dbmeter.ui.theme.ElectricCyan
import com.ninemoonsmusic.dbmeter.ui.theme.LevelGreen
import com.ninemoonsmusic.dbmeter.ui.theme.LevelOrange
import com.ninemoonsmusic.dbmeter.ui.theme.LevelRed
import com.ninemoonsmusic.dbmeter.ui.theme.LevelYellow
import com.ninemoonsmusic.dbmeter.ui.theme.SonicTeal
import com.ninemoonsmusic.dbmeter.ui.theme.WarmAmber
import com.ninemoonsmusic.dbmeter.ui.viewmodel.LiveMeterSnapshot
import com.ninemoonsmusic.dbmeter.ui.viewmodel.WorldMapViewModel
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.HeatmapLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import java.util.Locale
import kotlin.math.roundToInt

private const val OPENFREEMAP_LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val SOURCE_NOISE_POLYGONS = "noiseplanet-polygons-source"
private const val SOURCE_NOISE_POINTS = "noiseplanet-points-source"
private const val LAYER_NOISE_HEATMAP = "noiseplanet-heatmap-layer"
private const val LAYER_NOISE_FILL = "noiseplanet-fill-layer"
private const val LAYER_NOISE_OUTLINE = "noiseplanet-outline-layer"
private const val LAYER_NOISE_CIRCLES = "noiseplanet-circles-layer"
private const val LAYER_NOISE_LABELS = "noiseplanet-labels-layer"

/**
 * Full-screen read-only World Noise Map powered by:
 * - MapLibre Native Android + OpenFreeMap Liberty vector tiles (zero API keys)
 * - Official Noise-Planet / NoiseCapture open GeoJSON datasets (ODbL 1.0 / DbCL 1.0)
 *
 * Strictly read-only: never uploads user noise readings or coordinates.
 * Historical community measurements are never labelled as live data.
 */
@Composable
fun WorldMapScreen(
    viewModel: WorldMapViewModel,
    @Suppress("UNUSED_PARAMETER")
    liveMeterSnapshot: LiveMeterSnapshot = LiveMeterSnapshot(),
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalPrefersReducedMotion.current == true
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        viewModel.ensureInitialized()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionFlag()
        if (granted) {
            viewModel.setLocationEnabled(true)
        } else {
            viewModel.setLocationEnabled(false)
        }
    }

    var mapLibreRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var bottomOverlayHeightPx by remember { mutableStateOf(0) }
    val attribPadPx = with(density) { 8.dp.roundToPx() }
    val attribStartPx = with(density) { 12.dp.roundToPx() }
    val logoGapPx = with(density) { 26.dp.roundToPx() }

    val mapView = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true)
            .compassEnabled(false)
            .attributionEnabled(true)
            .logoEnabled(true)
            .rotateGesturesEnabled(true)
            .tiltGesturesEnabled(false)
            .camera(
                CameraPosition.Builder()
                    .target(LatLng(NoiseContinent.WORLD.centerLat, NoiseContinent.WORLD.centerLon))
                    .zoom(NoiseContinent.WORLD.defaultZoom)
                    .build()
            )
        MapView(context, options).apply {
            onCreate(Bundle())
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val memoryCallback = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
                    mapView.onLowMemory()
                }
            }
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onLowMemory() {
                mapView.onLowMemory()
            }
        }
        context.applicationContext.registerComponentCallbacks(memoryCallback)
        val failListener = MapView.OnDidFailLoadingMapListener { viewModel.onTileLoadFailed() }
        val finishListener = MapView.OnDidFinishLoadingMapListener { viewModel.onTileLoadSucceeded() }
        mapView.addOnDidFailLoadingMapListener(failListener)
        mapView.addOnDidFinishLoadingMapListener(finishListener)

        onDispose {
            mapView.removeOnDidFailLoadingMapListener(failListener)
            mapView.removeOnDidFinishLoadingMapListener(finishListener)
            context.applicationContext.unregisterComponentCallbacks(memoryCallback)
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Update polygon + point GeoJSON overlays whenever filtered visible features change
    LaunchedEffect(uiState.visibleFeatures, styleReady, mapLibreRef) {
        val map = mapLibreRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        map.getStyle { style ->
            val polySource = style.getSourceAs<GeoJsonSource>(SOURCE_NOISE_POLYGONS)
            val pointSource = style.getSourceAs<GeoJsonSource>(SOURCE_NOISE_POINTS)
            polySource?.setGeoJson(buildPolygonFeatureCollection(uiState.visibleFeatures))
            pointSource?.setGeoJson(buildPointFeatureCollection(uiState.visibleFeatures))
        }
    }

    // Apply selected visualization mode (Heatmap / Hexagons / Points) cleanly without recreating style
    LaunchedEffect(uiState.visualizationMode, styleReady, mapLibreRef) {
        val map = mapLibreRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        map.getStyle { style ->
            applyVisualizationMode(style, uiState.visualizationMode)
        }
    }

    // Smooth camera fly-to respecting reduced-motion preference
    LaunchedEffect(uiState.cameraCommand?.nonce, mapLibreRef) {
        val cmd = uiState.cameraCommand ?: return@LaunchedEffect
        val map = mapLibreRef ?: return@LaunchedEffect
        val update = CameraUpdateFactory.newLatLngZoom(LatLng(cmd.lat, cmd.lon), cmd.zoom)
        if (reducedMotion) {
            map.moveCamera(update)
        } else {
            map.animateCamera(update, 650)
        }
    }

    // Keep MapLibre logo + (i) attribution visibly clear above the bottom overlay stack
    LaunchedEffect(mapLibreRef, bottomOverlayHeightPx) {
        val map = mapLibreRef ?: return@LaunchedEffect
        val bottomMargin = (if (bottomOverlayHeightPx > 0) bottomOverlayHeightPx else with(density) { 170.dp.roundToPx() }) + attribPadPx
        map.uiSettings.setAttributionMargins(attribStartPx, 0, 0, bottomMargin)
        map.uiSettings.setLogoMargins(attribStartPx, 0, 0, bottomMargin + logoGapPx)
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0A1220))) {
        // 1. Native MapLibre MapView (independent of noise-data availability)
        AndroidView(
            factory = {
                mapView.getMapAsync { map ->
                    mapLibreRef = map
                    val bottomAttribPx = (if (bottomOverlayHeightPx > 0) bottomOverlayHeightPx else with(density) { 170.dp.roundToPx() }) + attribPadPx
                    map.uiSettings.setAttributionMargins(attribStartPx, 0, 0, bottomAttribPx)
                    map.uiSettings.setLogoMargins(attribStartPx, 0, 0, bottomAttribPx + logoGapPx)

                    map.setStyle(Style.Builder().fromUri(OPENFREEMAP_LIBERTY_STYLE)) { style ->
                        installNoisePlanetLayers(style)
                        applyVisualizationMode(style, viewModel.uiState.value.visualizationMode)
                        styleReady = true
                        viewModel.onTileLoadSucceeded()
                    }

                    map.addOnCameraIdleListener {
                        val visible = map.projection.visibleRegion.latLngBounds
                        val bounds = GeoBounds(
                            minLat = visible.latitudeSouth.coerceIn(-85.0, 85.0),
                            minLon = visible.longitudeWest.coerceIn(-180.0, 180.0),
                            maxLat = visible.latitudeNorth.coerceIn(-85.0, 85.0),
                            maxLon = visible.longitudeEast.coerceIn(-180.0, 180.0)
                        )
                        viewModel.onViewportChanged(bounds, map.cameraPosition.zoom)
                    }

                    map.addOnMapClickListener { point ->
                        val screenPt = map.projection.toScreenLocation(point)
                        val hits = map.queryRenderedFeatures(screenPt, LAYER_NOISE_FILL, LAYER_NOISE_CIRCLES)
                        val hitId = hits.firstOrNull()?.getStringProperty("id")
                        if (hitId != null) {
                            val matched = viewModel.uiState.value.visibleFeatures.firstOrNull { it.id == hitId }
                            viewModel.onFeatureSelected(matched)
                            true
                        } else {
                            viewModel.dismissFeatureSelection()
                            false
                        }
                    }
                }
                mapView
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!styleReady && !uiState.tileLoadFailed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A1322)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = ElectricCyan, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                    Text(
                        text = "Loading OpenFreeMap vector tiles…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD8EA)
                    )
                }
            }
        }

        // Subtle status-bar scrim so system clock/icons stay legible over bright Liberty vector tiles
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(64.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color(0xAA08101D), Color.Transparent)
                    )
                )
        )

        // 2. Top Floating Header, Search, Dataset & Year Filter Chips
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                preset = AppGlassPreset.LIQUID
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppGlassIconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "World Noise Map",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ODbL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp
                                ),
                                color = SonicTeal,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SonicTeal.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        val sub = when {
                            uiState.isWorldOverview && uiState.isLoadingRegion -> "Loading 7-continent overview…"
                            uiState.isLoadingIndex -> "Loading ${uiState.selectedCountry} index…"
                            uiState.isLoadingRegion -> "Loading ${uiState.selectedRegionEntry?.regionDisplayName ?: "region"}…"
                            uiState.isOffline && uiState.isWorldOverview -> "Offline • ${uiState.overviewContinentsLoaded}/7 cached"
                            uiState.isOffline -> "Offline • Cached Noise-Planet data"
                            uiState.isWorldOverview -> "${uiState.overviewContinentsLoaded}/7 • ${uiState.availableCountries.size} countries"
                            uiState.selectedRegionEntry != null -> "${uiState.selectedRegionEntry!!.regionDisplayName} • ${uiState.visibleFeatures.size} measured"
                            uiState.countryIndex != null -> "${uiState.selectedCountry} • ${uiState.countryIndex!!.areaEntries.size} districts indexed"
                            else -> "Noise-Planet historical data"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AppGlassIconButton(onClick = { viewModel.toggleSearchExpanded(!uiState.isSearchExpanded) }) {
                        Icon(
                            imageVector = if (uiState.isSearchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = if (uiState.isSearchExpanded) "Close search" else "Search city or region",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    AppGlassIconButton(
                        onClick = {
                            viewModel.refresh()
                            if (uiState.tileLoadFailed || !styleReady) {
                                styleReady = false
                                mapLibreRef?.setStyle(Style.Builder().fromUri(OPENFREEMAP_LIBERTY_STYLE)) { style ->
                                    installNoisePlanetLayers(style)
                                    applyVisualizationMode(style, viewModel.uiState.value.visualizationMode)
                                    styleReady = true
                                    viewModel.onTileLoadSucceeded()
                                }
                            }
                        }
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = ElectricCyan, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Noise-Planet data",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    // Explicit Location ON/OFF toggle button
                    AppGlassIconButton(
                        onClick = {
                            if (uiState.locationEnabled) {
                                viewModel.setLocationEnabled(false)
                            } else if (uiState.hasLocationPermission) {
                                viewModel.setLocationEnabled(true)
                            } else {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        modifier = Modifier.semantics {
                            contentDescription = if (uiState.locationEnabled) {
                                "Location ON. Tap to turn OFF."
                            } else {
                                "Location OFF. Tap to turn ON using approximate location."
                            }
                        }
                    ) {
                        if (uiState.isLocating) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = ElectricCyan, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(
                                imageVector = if (uiState.locationEnabled) Icons.Rounded.MyLocation else Icons.Rounded.LocationOff,
                                contentDescription = null,
                                tint = if (uiState.locationEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Compact Global Continent & Country Picker (all live Noise-Planet archives)
            AnimatedVisibility(visible = uiState.showCountryPicker) {
                AppGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    preset = AppGlassPreset.REGULAR
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "GLOBAL NOISE-PLANET ARCHIVES (${uiState.availableCountries.size} COUNTRIES)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ElectricCyan
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close country picker",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp).clickable { viewModel.toggleCountryPicker(false) }
                            )
                        }
                        OutlinedTextField(
                            value = uiState.countryFilterQuery,
                            onValueChange = { viewModel.updateCountryFilterQuery(it) },
                            placeholder = { Text("Filter ${uiState.availableCountries.size} countries…") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            trailingIcon = {
                                if (uiState.countryFilterQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear country filter",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp).clickable { viewModel.updateCountryFilterQuery("") }
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NoiseContinent.entries.forEach { continent ->
                                FilterChipPill(
                                    label = continent.label,
                                    active = uiState.selectedContinent == continent,
                                    activeColor = ElectricCyan,
                                    onClick = { viewModel.selectContinent(continent) }
                                )
                            }
                        }
                        val filteredCountries = remember(
                            uiState.selectedContinent,
                            uiState.countryFilterQuery,
                            uiState.availableCountries
                        ) {
                            val q = uiState.countryFilterQuery.trim()
                            val base = if (q.isNotEmpty() || uiState.selectedContinent == NoiseContinent.WORLD) {
                                uiState.availableCountries
                            } else {
                                NoiseCountryCatalog.countriesIn(uiState.selectedContinent).map { it.name }
                            }
                            if (q.isEmpty()) base else base.filter { it.contains(q, ignoreCase = true) }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChipPill(
                                label = "World (7 continents)",
                                active = uiState.isWorldOverview,
                                activeColor = ElectricCyan,
                                onClick = { viewModel.loadWorldOverview(false) }
                            )
                            filteredCountries.take(60).forEach { countryName ->
                                FilterChipPill(
                                    label = countryName,
                                    active = !uiState.isWorldOverview &&
                                        uiState.selectedCountry.equals(countryName, ignoreCase = true),
                                    activeColor = SonicTeal,
                                    onClick = { viewModel.selectCountry(countryName) }
                                )
                            }
                        }
                        val hintText = if (filteredCountries.size > 60) {
                            "Showing first 60 of ${filteredCountries.size} matches. Type to narrow. Source: ODbL 1.0, historical data only."
                        } else {
                            "Source covers ${uiState.availableCountries.size} country archives (ODbL 1.0). Historical uncertified data — zero user uploads."
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Expandable Search (offline cities + Noise-Planet indexed regions)
            AnimatedVisibility(visible = uiState.isSearchExpanded) {
                AppGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    preset = AppGlassPreset.REGULAR
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            placeholder = { Text("Search city or ${uiState.selectedCountry} district…") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                            if (uiState.matchedRegionEntries.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "NOISE-PLANET DATASETS (${uiState.selectedCountry.uppercase()})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                items(uiState.matchedRegionEntries, key = { "np_${it.fileName}" }) { entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.selectRegionEntry(entry) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = SonicTeal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.regionDisplayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${entry.kind.label} • ${entry.compressedSize / 1024 + 1} KB",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            if (uiState.searchResults.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "OFFLINE CITY INDEX",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                items(uiState.searchResults, key = { "${it.name}_${it.country}_${it.lat}" }) { city ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.selectCity(city) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${city.name}, ${city.country}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Historical filter + Dataset kind + Location badge row (NO fake "Live" label!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChipPill(
                    label = if (uiState.locationEnabled) "Location: ON" else "Location: OFF",
                    active = uiState.locationEnabled,
                    activeColor = LevelGreen,
                    onClick = {
                        if (uiState.locationEnabled) {
                            viewModel.setLocationEnabled(false)
                        } else if (uiState.hasLocationPermission) {
                            viewModel.setLocationEnabled(true)
                        } else {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    }
                )
                NoiseVisualizationMode.entries.forEach { mode ->
                    FilterChipPill(
                        label = mode.label,
                        active = uiState.visualizationMode == mode,
                        activeColor = ElectricCyan,
                        onClick = { viewModel.selectVisualizationMode(mode) }
                    )
                }
                FilterChipPill(
                    label = "Areas",
                    active = uiState.datasetKind == NoiseDatasetKind.AREA_HEXAGON,
                    onClick = { viewModel.selectDatasetKind(NoiseDatasetKind.AREA_HEXAGON) }
                )
                FilterChipPill(
                    label = "Tracks",
                    active = uiState.datasetKind == NoiseDatasetKind.TRACK_SESSION,
                    onClick = { viewModel.selectDatasetKind(NoiseDatasetKind.TRACK_SESSION) }
                )
                NoiseHistoryFilter.entries.forEach { hf ->
                    FilterChipPill(
                        label = hf.label,
                        active = uiState.historyFilter == hf,
                        onClick = { viewModel.selectHistoryFilter(hf) }
                    )
                }
            }

            // Global 7-continent quick focus chips in World Overview; Indian city chips inside India
            if (uiState.isWorldOverview) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChipPill(
                        label = "World",
                        active = uiState.selectedContinent == NoiseContinent.WORLD,
                        activeColor = ElectricCyan,
                        onClick = {
                            viewModel.selectContinent(NoiseContinent.WORLD)
                        }
                    )
                    NoiseCountryCatalog.WORLD_OVERVIEW_SEEDS.forEach { seed ->
                        FilterChipPill(
                            label = seed.shortLabel,
                            active = uiState.selectedContinent == seed.continent,
                            activeColor = SonicTeal,
                            onClick = { viewModel.focusOverviewSeed(seed) }
                        )
                    }
                }
            } else if (uiState.selectedCountry == "India") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WorldMapViewModel.INDIA_QUICK_REGIONS.forEach { cityName ->
                        val active = uiState.selectedRegionEntry?.let { entry ->
                            entry.districtName.contains(cityName, ignoreCase = true) ||
                                (cityName == "Delhi" && entry.stateName.contains("Delhi", ignoreCase = true))
                        } == true
                        FilterChipPill(
                            label = cityName,
                            active = active,
                            activeColor = SonicTeal,
                            onClick = { viewModel.selectRegionByName(cityName) }
                        )
                    }
                }
            }
        }

        // 3. Right-edge Floating Map Controls (hidden while search or country picker overlay is open)
        if (!uiState.showCountryPicker && !uiState.isSearchExpanded) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            AppGlassIconButton(
                onClick = { viewModel.toggleCountryPicker() },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = "Choose continent or country",
                    tint = if (uiState.showCountryPicker) ElectricCyan else MaterialTheme.colorScheme.onSurface
                )
            }
            if (uiState.locationEnabled) {
                AppGlassIconButton(
                    onClick = { viewModel.recenterOnLocation() },
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Recenter on approximate location",
                        tint = ElectricCyan
                    )
                }
            }
            AppGlassIconButton(
                onClick = { viewModel.toggleReportPanel() },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Assessment,
                    contentDescription = "Toggle noise report panel",
                    tint = if (uiState.showReportPanel) ElectricCyan else MaterialTheme.colorScheme.onSurface
                )
            }
            AppGlassIconButton(
                onClick = { viewModel.resetCameraToCountry() },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = "Reset world or country view",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            AppGlassIconButton(
                onClick = { viewModel.toggleLegend() },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = "Toggle dB(A) noise intensity legend",
                    tint = if (uiState.showLegend) ElectricCyan else MaterialTheme.colorScheme.onSurface
                )
            }
            }
        }

        // 4. Bottom Floating Overlay Stack (Legend + Report + Notices + Empty State + ODbL Attribution)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    if (size.height > 0 && size.height != bottomOverlayHeightPx) {
                        bottomOverlayHeightPx = size.height
                    }
                }
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = uiState.showLegend) {
                AppGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    preset = AppGlassPreset.REGULAR
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Noise Scale — LAeq dB(A) • ${uiState.visualizationMode.label} (Historical)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NoiseScalePalette.BANDS.forEach { band ->
                                LegendChip(color = Color(band.argb), label = band.label)
                            }
                        }
                        Text(
                            text = "Measured data only (uncertified smartphone). Empty areas are left unshaded; Lden/Lnight not supplied by source.",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (uiState.tileLoadFailed) {
                CompactMapNotice(
                    icon = Icons.Rounded.WifiOff,
                    tint = WarmAmber,
                    text = "Map tiles could not be loaded. Check connection and retry.",
                    actionLabel = "Retry",
                    onAction = {
                        styleReady = false
                        viewModel.refresh()
                        mapLibreRef?.setStyle(Style.Builder().fromUri(OPENFREEMAP_LIBERTY_STYLE)) { style ->
                            installNoisePlanetLayers(style)
                            applyVisualizationMode(style, viewModel.uiState.value.visualizationMode)
                            styleReady = true
                            viewModel.onTileLoadSucceeded()
                        }
                    }
                )
            }

            uiState.statusMessage?.let { msg ->
                CompactMapNotice(
                    icon = Icons.Rounded.Public,
                    tint = ElectricCyan,
                    text = msg,
                    onDismiss = { viewModel.clearStatusMessage() }
                )
            }

            uiState.errorMessage?.let { err ->
                CompactMapNotice(
                    icon = Icons.Rounded.WifiOff,
                    tint = LevelOrange,
                    text = err
                )
            }

            // Noise Report Panel (shown on tapping a feature OR toggling the report button)
            AnimatedVisibility(
                visible = uiState.showReportPanel && uiState.activeReport != null,
                enter = if (reducedMotion) fadeIn() else slideInVertically { it / 2 } + fadeIn(),
                exit = if (reducedMotion) fadeOut() else slideOutVertically { it / 2 } + fadeOut()
            ) {
                uiState.activeReport?.let { report ->
                    NoiseReportPanel(
                        report = report,
                        isRefreshing = uiState.isLoading,
                        onRefresh = { viewModel.refresh() },
                        onDismiss = { viewModel.dismissFeatureSelection() }
                    )
                }
            }

            // Honest empty state when no measurements exist for the selected area
            if (!uiState.showReportPanel && uiState.visibleFeatures.isEmpty() && !uiState.isLoading) {
                AppGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    preset = AppGlassPreset.REGULAR
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No third-party noise measurements available for this area.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Pan to a measured region or open the globe picker to explore ${uiState.availableCountries.size} country archives. No synthetic values are shown.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Persistent ODbL + OpenFreeMap + OpenStreetMap Attribution Strip
            AppGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 14.dp,
                preset = AppGlassPreset.MATTE
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Noise: Noise-Planet (ODbL) • Map: OpenFreeMap © OSM",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.datasetDateLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isFromCache) "Cached" else "Archive",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = WarmAmber
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoiseReportPanel(
    report: NoisePlanetReport,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = colorForDb(report.avgLaeqDb ?: 50.0)
    AppGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        preset = AppGlassPreset.REGULAR,
        accentColor = accent
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = report.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = report.origin.badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = "${report.confidenceLabel} • ${report.featureCount} feature(s) • ${report.totalMeasureSeconds} s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppGlassIconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                        if (isRefreshing) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = ElectricCyan, modifier = Modifier.size(15.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh report",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    AppGlassIconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close report",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "LAeq (avg)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = report.avgLaeqDb?.let { String.format(Locale.US, "%.1f dB(A)", it) } ?: "--",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = accent
                    )
                }
                Column {
                    Text(
                        text = if (report.la50IsExact) "LA50 (median)" else "LA50 (weighted)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = report.la50Db?.let { String.format(Locale.US, "%.1f dB(A)", it) } ?: "N/A",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            val dateRange = when {
                !report.earliestIso.isNullOrBlank() && !report.latestIso.isNullOrBlank() -> {
                    val a = report.earliestIso.take(10)
                    val b = report.latestIso.take(10)
                    if (a == b) a else "$a → $b"
                }
                !report.latestIso.isNullOrBlank() -> report.latestIso.take(10)
                else -> "Date unavailable"
            }
            val ldenLine = buildString {
                if (report.ldenDb != null) append("Lden: ${String.format(Locale.US, "%.1f dB(A)", report.ldenDb)}")
                if (report.lnightDb != null) {
                    if (isNotEmpty()) append(" • ")
                    append("Lnight: ${String.format(Locale.US, "%.1f dB(A)", report.lnightDb)}")
                }
            }
            Text(
                text = if (ldenLine.isNotEmpty()) {
                    "$ldenLine • Coverage: ${report.coverageLabel}"
                } else {
                    "Coverage: ${report.coverageLabel} • Lden / Lnight not provided by source"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Measured: $dateRange • Dataset updated: ${report.datasetUpdateDate}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Text(
                text = "${report.sourceName} (${report.licenseName}) • ${report.origin.detailLabel}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    active: Boolean,
    activeColor: Color = ElectricCyan,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) activeColor.copy(alpha = 0.92f) else Color(0xD90A1322))
            .border(
                width = 0.85.dp,
                color = if (active) Color(0x99FFFFFF) else Color(0x40A7C0E0),
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (active) Color(0xFF07131D) else Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactMapNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    AppGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        preset = AppGlassPreset.REGULAR,
        useLiveBackdrop = false
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElectricCyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElectricCyan.copy(alpha = 0.16f))
                        .clickable { onAction() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            if (onDismiss != null) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).clickable { onDismiss() }
                )
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun colorForDb(db: Double): Color = Color(NoiseScalePalette.argbForDb(db))

private fun hexColorForDb(db: Double): String = NoiseScalePalette.hexForDb(db)

private fun buildPolygonFeatureCollection(features: List<NoisePlanetFeature>): FeatureCollection {
    val geoFeatures = features.mapNotNull { f ->
        if (f.polygonRing.size < 3) return@mapNotNull null
        val ring = f.polygonRing.map { (lon, lat) -> Point.fromLngLat(lon, lat) }
        Feature.fromGeometry(Polygon.fromLngLats(listOf(ring))).apply {
            addStringProperty("id", f.id)
            addStringProperty("color", hexColorForDb(f.laeqDb))
            addNumberProperty("laeq", f.laeqDb)
        }
    }
    return FeatureCollection.fromFeatures(geoFeatures)
}

private fun buildPointFeatureCollection(features: List<NoisePlanetFeature>): FeatureCollection {
    val geoFeatures = features.map { f ->
        Feature.fromGeometry(Point.fromLngLat(f.centerLon, f.centerLat)).apply {
            addStringProperty("id", f.id)
            addStringProperty("color", hexColorForDb(f.laeqDb))
            addNumberProperty("laeq", f.laeqDb)
            addStringProperty("label", "${f.laeqDb.roundToInt()}")
        }
    }
    return FeatureCollection.fromFeatures(geoFeatures)
}

private fun installNoisePlanetLayers(style: Style) {
    if (style.getSource(SOURCE_NOISE_POLYGONS) == null) {
        style.addSource(GeoJsonSource(SOURCE_NOISE_POLYGONS, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getSource(SOURCE_NOISE_POINTS) == null) {
        style.addSource(GeoJsonSource(SOURCE_NOISE_POINTS, FeatureCollection.fromFeatures(emptyList())))
    }
    // Data-driven HeatmapLayer strictly weighted by measured GeoJSON `laeq` values.
    // Empty areas with zero source features stay completely transparent.
    if (style.getLayer(LAYER_NOISE_HEATMAP) == null) {
        val heatmap = HeatmapLayer(LAYER_NOISE_HEATMAP, SOURCE_NOISE_POINTS).withProperties(
            PropertyFactory.heatmapWeight(
                Expression.interpolate(
                    Expression.linear(), Expression.get("laeq"),
                    Expression.stop(35, 0.08),
                    Expression.stop(50, 0.25),
                    Expression.stop(65, 0.50),
                    Expression.stop(75, 0.72),
                    Expression.stop(85, 0.90),
                    Expression.stop(98, 1.0)
                )
            ),
            PropertyFactory.heatmapIntensity(
                Expression.interpolate(
                    Expression.linear(), Expression.zoom(),
                    Expression.stop(0, 0.04),
                    Expression.stop(2, 0.07),
                    Expression.stop(5, 0.16),
                    Expression.stop(9, 0.50),
                    Expression.stop(13, 0.95),
                    Expression.stop(16, 1.0)
                )
            ),
            PropertyFactory.heatmapRadius(
                Expression.interpolate(
                    Expression.linear(), Expression.zoom(),
                    Expression.stop(0, 12),
                    Expression.stop(2, 16),
                    Expression.stop(5, 22),
                    Expression.stop(8, 26),
                    Expression.stop(11, 34),
                    Expression.stop(14, 42),
                    Expression.stop(17, 26)
                )
            ),
            PropertyFactory.heatmapColor(
                Expression.interpolate(
                    Expression.linear(), Expression.heatmapDensity(),
                    Expression.stop(0.0,  Expression.rgba(0, 0, 0, 0.0)),       // Transparent
                    Expression.stop(0.16, Expression.rgba(37, 99, 235, 1.0)),   // Blue (#2563EB)
                    Expression.stop(0.32, Expression.rgba(20, 184, 166, 1.0)),  // Cyan/Green (#14B8A6)
                    Expression.stop(0.48, Expression.rgba(34, 197, 94, 1.0)),   // Green (#22C55E)
                    Expression.stop(0.65, Expression.rgba(234, 179, 8, 1.0)),   // Yellow (#EAB308)
                    Expression.stop(0.82, Expression.rgba(249, 115, 22, 1.0)),  // Orange (#F97316)
                    Expression.stop(0.93, Expression.rgba(220, 38, 38, 1.0)),   // Red (#DC2626)
                    Expression.stop(1.0,  Expression.rgba(147, 51, 234, 1.0))   // Purple (#9333EA)
                )
            ),
            PropertyFactory.heatmapOpacity(
                Expression.interpolate(
                    Expression.linear(), Expression.zoom(),
                    Expression.stop(1, 0.85),
                    Expression.stop(4, 0.80),
                    Expression.stop(12.5, 0.70),
                    Expression.stop(14.5, 0.20)
                )
            )
        )
        style.addLayer(heatmap)
    }
    if (style.getLayer(LAYER_NOISE_FILL) == null) {
        val fills = FillLayer(LAYER_NOISE_FILL, SOURCE_NOISE_POLYGONS).withProperties(
            PropertyFactory.fillColor(Expression.get("color")),
            PropertyFactory.fillOpacity(0.62f)
        )
        fills.minZoom = 11f
        style.addLayer(fills)
    }
    if (style.getLayer(LAYER_NOISE_OUTLINE) == null) {
        val outline = LineLayer(LAYER_NOISE_OUTLINE, SOURCE_NOISE_POLYGONS).withProperties(
            PropertyFactory.lineColor(AndroidColor.WHITE),
            PropertyFactory.lineWidth(0.9f),
            PropertyFactory.lineOpacity(0.6f)
        )
        outline.minZoom = 13f
        style.addLayer(outline)
    }
    if (style.getLayer(LAYER_NOISE_CIRCLES) == null) {
        val circles = CircleLayer(LAYER_NOISE_CIRCLES, SOURCE_NOISE_POINTS).withProperties(
            PropertyFactory.circleColor(Expression.get("color")),
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleOpacity(0.88f),
            PropertyFactory.circleStrokeWidth(1.5f),
            PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
        )
        circles.maxZoom = 15f
        style.addLayer(circles)
    }
    if (style.getLayer(LAYER_NOISE_LABELS) == null) {
        val labels = SymbolLayer(LAYER_NOISE_LABELS, SOURCE_NOISE_POINTS).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textSize(9f),
            PropertyFactory.textColor(AndroidColor.WHITE),
            PropertyFactory.textAllowOverlap(false)
        )
        labels.minZoom = 10f
        labels.maxZoom = 15f
        style.addLayer(labels)
    }
}

private fun applyVisualizationMode(style: Style, mode: NoiseVisualizationMode) {
    val vis = { show: Boolean -> if (show) Property.VISIBLE else Property.NONE }
    style.getLayer(LAYER_NOISE_HEATMAP)?.setProperties(PropertyFactory.visibility(vis(mode == NoiseVisualizationMode.HEATMAP)))
    style.getLayer(LAYER_NOISE_FILL)?.setProperties(PropertyFactory.visibility(vis(mode != NoiseVisualizationMode.POINTS)))
    style.getLayer(LAYER_NOISE_OUTLINE)?.setProperties(PropertyFactory.visibility(vis(mode != NoiseVisualizationMode.POINTS)))
    style.getLayer(LAYER_NOISE_CIRCLES)?.setProperties(PropertyFactory.visibility(vis(mode == NoiseVisualizationMode.POINTS)))
    style.getLayer(LAYER_NOISE_LABELS)?.setProperties(PropertyFactory.visibility(vis(mode == NoiseVisualizationMode.POINTS)))
}
