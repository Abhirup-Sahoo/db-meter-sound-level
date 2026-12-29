package com.ninemoonsmusic.dbmeter.ui.screens

import android.Manifest
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.text.format.DateUtils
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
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
import com.ninemoonsmusic.dbmeter.data.map.MapNoiseMarker
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.MapTimeWindow
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassCard
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassDialog
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassIconButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassToggle
import com.ninemoonsmusic.dbmeter.ui.glass.LocalPrefersReducedMotion
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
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
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import java.util.Locale
import kotlin.math.roundToInt

private const val OPENFREEMAP_LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val SOURCE_NOISE_MARKERS = "dbmeter-noise-markers-source"
private const val LAYER_NOISE_CIRCLES = "dbmeter-noise-circles-layer"
private const val LAYER_NOISE_LABELS = "dbmeter-noise-labels-layer"

/**
 * Full-screen World Noise Map powered by MapLibre Native Android and OpenFreeMap Liberty vector tiles.
 * - Zero API keys, zero Mapbox/Google Maps dependencies.
 * - Preserves OpenFreeMap / OpenStreetMap attribution.
 * - Displays genuine community-contributed coarse cells (>= 3 distinct contributors) or
 *   an honest "No community readings yet." empty state when none exist / backend is unconfigured.
 */
@Composable
fun WorldMapScreen(
    viewModel: WorldMapViewModel,
    liveMeterSnapshot: LiveMeterSnapshot,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalPrefersReducedMotion.current == true
    val isDark = isAppDarkTheme()
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        viewModel.ensureInitialized()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionFlag()
        if (granted) {
            viewModel.locateUserCoarsely()
        }
    }

    var mapLibreRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var bottomOverlayHeightPx by remember { mutableStateOf(0) }
    val attribPadPx = with(density) { 8.dp.roundToPx() }
    val attribStartPx = with(density) { 12.dp.roundToPx() }
    val logoGapPx = with(density) { 26.dp.roundToPx() }

    // Initialize MapLibre once with applicationContext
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
                    .target(LatLng(20.0, 0.0))
                    .zoom(1.8)
                    .build()
            )
        MapView(context, options).apply {
            onCreate(Bundle())
        }
    }

    // Bind MapView lifecycle & low-memory callbacks cleanly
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
        val failListener = MapView.OnDidFailLoadingMapListener {
            viewModel.onTileLoadFailed()
        }
        val finishListener = MapView.OnDidFinishLoadingMapListener {
            viewModel.onTileLoadSucceeded()
        }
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

    // Push clustered GeoJSON markers whenever data or style readiness changes
    LaunchedEffect(uiState.markers, styleReady, mapLibreRef) {
        val map = mapLibreRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        map.getStyle { style ->
            val source = style.getSourceAs<GeoJsonSource>(SOURCE_NOISE_MARKERS) ?: return@getStyle
            source.setGeoJson(buildMarkersFeatureCollection(uiState.markers))
        }
    }

    // Handle smooth camera fly-to requests (respecting reduced-motion setting)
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

    // Keep OpenFreeMap / OpenStreetMap attribution & MapLibre logo visibly above the bottom overlay stack
    LaunchedEffect(mapLibreRef, bottomOverlayHeightPx) {
        val map = mapLibreRef ?: return@LaunchedEffect
        val bottomMargin = (if (bottomOverlayHeightPx > 0) bottomOverlayHeightPx else with(density) { 160.dp.roundToPx() }) + attribPadPx
        map.uiSettings.setAttributionMargins(attribStartPx, 0, 0, bottomMargin)
        map.uiSettings.setLogoMargins(attribStartPx, 0, 0, bottomMargin + logoGapPx)
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0A1220))) {
        // 1. Native MapLibre MapView
        AndroidView(
            factory = {
                mapView.getMapAsync { map ->
                    mapLibreRef = map
                    val bottomAttribPx = (if (bottomOverlayHeightPx > 0) bottomOverlayHeightPx else with(density) { 160.dp.roundToPx() }) + attribPadPx
                    map.uiSettings.setAttributionMargins(attribStartPx, 0, 0, bottomAttribPx)
                    map.uiSettings.setLogoMargins(attribStartPx, 0, 0, bottomAttribPx + logoGapPx)

                    map.setStyle(Style.Builder().fromUri(OPENFREEMAP_LIBERTY_STYLE)) { style ->
                        installNoiseMarkerLayers(style)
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
                        val hits = map.queryRenderedFeatures(screenPt, LAYER_NOISE_CIRCLES)
                        val hitId = hits.firstOrNull()?.getStringProperty("id")
                        if (hitId != null) {
                            val matched = viewModel.uiState.value.markers.firstOrNull { it.id == hitId }
                            viewModel.onMarkerSelected(matched)
                            true
                        } else {
                            viewModel.dismissSelectedMarker()
                            false
                        }
                    }
                }
                mapView
            },
            modifier = Modifier.fillMaxSize()
        )

        // Dark map fallback veil while style initializes so screen feels cohesive before tiles paint
        if (!styleReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A1322)),
                contentAlignment = Alignment.Center
            ) {
                if (!uiState.tileLoadFailed) {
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
        }

        // 2. Floating Top Bar, Search & Time Filter Chips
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
                preset = AppGlassPreset.REGULAR
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppGlassIconButton(
                        onClick = onNavigateBack
                    ) {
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
                                text = "BETA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp
                                ),
                                color = WarmAmber,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(WarmAmber.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        val statusSub = when {
                            uiState.isRefreshing -> "Refreshing…"
                            uiState.isOffline -> "Offline"
                            uiState.lastUpdatedMs > 0L -> "Updated ${DateUtils.getRelativeTimeSpanString(uiState.lastUpdatedMs)}"
                            !uiState.isBackendConfigured -> "Local preview • Backend not configured"
                            else -> "OpenFreeMap • Community Estimates"
                        }
                        Text(
                            text = statusSub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AppGlassIconButton(
                        onClick = { viewModel.toggleSearchExpanded(!uiState.isSearchExpanded) }
                    ) {
                        Icon(
                            imageVector = if (uiState.isSearchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = if (uiState.isSearchExpanded) "Close search" else "Search city",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    AppGlassIconButton(
                        onClick = {
                            viewModel.refresh()
                            if (uiState.tileLoadFailed || !styleReady) {
                                styleReady = false
                                mapLibreRef?.setStyle(Style.Builder().fromUri(OPENFREEMAP_LIBERTY_STYLE)) { style ->
                                    installNoiseMarkerLayers(style)
                                    styleReady = true
                                    viewModel.onTileLoadSucceeded()
                                }
                            }
                        }
                    ) {
                        if (uiState.isRefreshing || uiState.isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh map readings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    AppGlassIconButton(
                        onClick = { viewModel.openConsentDialog() },
                        modifier = Modifier.semantics {
                                contentDescription = if (uiState.contribution.contributionEnabled) {
                                    "Anonymous contribution enabled. Tap to manage."
                                } else {
                                    "Contribute anonymously"
                                }
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (uiState.contribution.contributionEnabled) LevelGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Expandable offline bundled city search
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
                            placeholder = { Text("Search city or country (offline index)…") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (uiState.searchResults.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                                items(uiState.searchResults, key = { "${it.name}_${it.country}_${it.lat}" }) { city ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.selectCity(city) }
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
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
                        } else if (uiState.searchQuery.isNotBlank()) {
                            Text(
                                text = "No matching city in offline index.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                            )
                        }
                    }
                }
            }

            // Time-window filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MapTimeWindow.entries.forEach { window ->
                    val active = uiState.selectedWindow == window
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (active) ElectricCyan.copy(alpha = 0.92f)
                                else Color(0xD90A1322)
                            )
                            .border(
                                width = 0.85.dp,
                                color = if (active) Color(0x99FFFFFF) else Color(0x40A7C0E0),
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable(role = Role.Tab) { viewModel.selectTimeWindow(window) }
                            .semantics { contentDescription = window.accessibilityLabel }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = window.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (active) Color(0xFF07131D) else Color.White
                        )
                    }
                }
            }
        }

        // 3. Right-edge Floating Map Controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppGlassIconButton(
                onClick = {
                    if (uiState.hasLocationPermission) {
                        viewModel.locateUserCoarsely()
                    } else {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                },
                modifier = Modifier.size(46.dp)
            ) {
                if (uiState.isLocating) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = ElectricCyan, modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Center on approximate location",
                        tint = if (uiState.hasLocationPermission) ElectricCyan else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            AppGlassIconButton(
                onClick = { viewModel.resetCameraToWorld() },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = "Reset world view",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            AppGlassIconButton(
                onClick = { viewModel.toggleLegend() },
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = "Toggle noise intensity legend",
                    tint = if (uiState.showLegend) ElectricCyan else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // 4. Bottom Floating Overlay Stack (Legend + Status/Empty State + Selected Area Sheet + Contribute CTA)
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
                            text = "Noise Intensity Legend (Estimated dB)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LegendChip(color = SonicTeal, label = "<45")
                            LegendChip(color = LevelGreen, label = "45–60")
                            LegendChip(color = LevelYellow, label = "60–75")
                            LegendChip(color = LevelOrange, label = "75–90")
                            LegendChip(color = LevelRed, label = "90+")
                        }
                    }
                }
            }

            // Tile load warning with Retry button
            if (uiState.tileLoadFailed) {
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
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = WarmAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Map tiles could not be loaded. Check connection and retry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ElectricCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricCyan.copy(alpha = 0.16f))
                                .clickable {
                                    styleReady = false
                                    viewModel.refresh()
                                    mapLibreRef?.setStyle(Style.Builder().fromUri(OPENFREEMAP_LIBERTY_STYLE)) { style ->
                                        installNoiseMarkerLayers(style)
                                        styleReady = true
                                        viewModel.onTileLoadSucceeded()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            uiState.statusBannerMessage?.let { msg ->
                CompactMapNotice(
                    icon = Icons.Rounded.Shield,
                    tint = ElectricCyan,
                    text = msg,
                    onDismiss = { viewModel.clearStatusBanner() }
                )
            }

            uiState.errorMessage?.let { err ->
                CompactMapNotice(
                    icon = Icons.Rounded.WifiOff,
                    tint = LevelOrange,
                    text = err
                )
            }

            // Selected area/cluster info panel
            AnimatedVisibility(
                visible = uiState.selectedMarker != null,
                enter = if (reducedMotion) fadeIn() else slideInVertically { it / 2 } + fadeIn(),
                exit = if (reducedMotion) fadeOut() else slideOutVertically { it / 2 } + fadeOut()
            ) {
                uiState.selectedMarker?.let { marker ->
                    SelectedAreaSheet(
                        marker = marker,
                        timeWindow = uiState.selectedWindow,
                        onDismiss = { viewModel.dismissSelectedMarker() }
                    )
                }
            }

            // Genuine empty state (NEVER fake data) when no community cells exist
            if (uiState.selectedMarker == null && uiState.cells.isEmpty() && !uiState.isLoading) {
                AppGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    preset = AppGlassPreset.REGULAR
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No community readings yet.",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val detail = when {
                                uiState.isOffline -> "Offline — reconnect to check for community data."
                                !uiState.isBackendConfigured -> "Supabase backend credentials are not configured in this beta build. Cells appear once ≥3 distinct anonymous contributors report."
                                else -> "Public cells appear only after ≥3 distinct anonymous contributors report in an area (~5.5 km grid)."
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Compact opt-in contribute row
            AppGlassButton(
                onClick = {
                    if (!uiState.contribution.contributionEnabled) {
                        viewModel.openConsentDialog()
                    } else if (!uiState.hasLocationPermission) {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    } else {
                        viewModel.submitCurrentReadingAnonymously(liveMeterSnapshot)
                    }
                },
                enabled = !uiState.isSubmitting,
                isPrimary = uiState.contribution.contributionEnabled,
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        uiState.isSubmitting -> "Submitting…"
                        uiState.contribution.contributionEnabled -> "Contribute current reading anonymously"
                        else -> "Contribute anonymously"
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 5. Explicit Opt-In Privacy & Consent Dialog
        if (uiState.showConsentDialog) {
            AppGlassDialog(
                onDismissRequest = { viewModel.dismissConsentDialog() }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Text(
                            text = "Anonymous Contribution",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Sharing is strictly opt-in. When enabled, only an estimated dB value, weighting mode (A/Z), app version, and a coarse ~5.5 km grid cell are sent with a weekly rotating SHA-256 hash.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Never uploads microphone audio, recordings, or conversations.\n" +
                            "• Never stores exact GPS coordinates or contributor identity.\n" +
                            "• Cells stay hidden until ≥3 distinct contributors report.\n" +
                            "• Phone microphones and calibration vary; readings are estimates, not certified Class 1/2 measurements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Contribute anonymously",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        AppGlassToggle(
                            checked = uiState.contribution.contributionEnabled,
                            onCheckedChange = { enabled -> viewModel.setContributionEnabled(enabled) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppGlassButton(
                            onClick = { viewModel.dismissConsentDialog() },
                            isPrimary = false,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Close", maxLines = 1)
                        }
                        if (!uiState.contribution.contributionEnabled) {
                            AppGlassButton(
                                onClick = { viewModel.setContributionEnabled(true) },
                                isPrimary = true,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Enable", maxLines = 1)
                            }
                        } else {
                            AppGlassButton(
                                onClick = { viewModel.setContributionEnabled(false) },
                                isPrimary = false,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Disable", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedAreaSheet(
    marker: MapNoiseMarker,
    timeWindow: MapTimeWindow,
    onDismiss: () -> Unit
) {
    val color = colorForDb(marker.avgDb)
    AppGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        preset = AppGlassPreset.REGULAR,
        accentColor = color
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
                    Text(
                        text = marker.areaLabel ?: if (marker.isCluster) "Clustered Area (${marker.cellCount} cells)" else "Coarse Cell ${marker.id}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${timeWindow.accessibilityLabel} • Updated ${DateUtils.getRelativeTimeSpanString(marker.updatedAtMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AppGlassIconButton(
                    onClick = onDismiss
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close area details",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f dB", marker.avgDb),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = color
                )
                Column {
                    Text(
                        text = "${marker.reportCount} reports • ${marker.contributorCount} contributors",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Energy-averaged estimate",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "Community-generated estimate. Phone microphones and calibration differ; not certified Class 1/2 or regulatory data.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactMapNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    text: String,
    onDismiss: (() -> Unit)? = null
) {
    AppGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        preset = AppGlassPreset.REGULAR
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

private fun colorForDb(db: Double): Color = when {
    db < 45.0 -> SonicTeal
    db < 60.0 -> LevelGreen
    db < 75.0 -> LevelYellow
    db < 90.0 -> LevelOrange
    else -> LevelRed
}

private fun hexColorForDb(db: Double): String = when {
    db < 45.0 -> "#00B8C9"
    db < 60.0 -> "#22C55E"
    db < 75.0 -> "#EAB308"
    db < 90.0 -> "#F97316"
    else -> "#EF4444"
}

private fun buildMarkersFeatureCollection(markers: List<MapNoiseMarker>): FeatureCollection {
    val features = markers.map { marker ->
        Feature.fromGeometry(Point.fromLngLat(marker.lon, marker.lat)).apply {
            addStringProperty("id", marker.id)
            addStringProperty("color", hexColorForDb(marker.avgDb))
            addStringProperty("label", "${marker.avgDb.roundToInt()} dB")
            addNumberProperty("radius", if (marker.isCluster) 22.0 else 16.0)
            addBooleanProperty("isCluster", marker.isCluster)
        }
    }
    return FeatureCollection.fromFeatures(features)
}

private fun installNoiseMarkerLayers(style: Style) {
    if (style.getSource(SOURCE_NOISE_MARKERS) == null) {
        style.addSource(GeoJsonSource(SOURCE_NOISE_MARKERS, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getLayer(LAYER_NOISE_CIRCLES) == null) {
        val circles = CircleLayer(LAYER_NOISE_CIRCLES, SOURCE_NOISE_MARKERS).withProperties(
            PropertyFactory.circleColor(Expression.get("color")),
            PropertyFactory.circleRadius(Expression.get("radius")),
            PropertyFactory.circleOpacity(0.86f),
            PropertyFactory.circleStrokeWidth(2.0f),
            PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
        )
        style.addLayer(circles)
    }
    if (style.getLayer(LAYER_NOISE_LABELS) == null) {
        val labels = SymbolLayer(LAYER_NOISE_LABELS, SOURCE_NOISE_MARKERS).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textSize(10f),
            PropertyFactory.textColor(AndroidColor.WHITE),
            PropertyFactory.textAllowOverlap(true),
            PropertyFactory.textIgnorePlacement(true)
        )
        style.addLayer(labels)
    }
}
