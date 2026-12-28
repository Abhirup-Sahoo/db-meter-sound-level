package com.ninemoonsmusic.dbmeter.data.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import com.ninemoonsmusic.dbmeter.domain.map.CoarseCell
import com.ninemoonsmusic.dbmeter.domain.map.CoarseLocationGrid
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Privacy-preserving approximate location resolver using ONLY `ACCESS_COARSE_LOCATION`.
 * Immediately snaps any OS location reading into a ~5.5 km [CoarseCell] and discards raw coordinates.
 */
object CoarseLocationProvider {

    fun hasCoarseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Pure JVM helper ensuring raw coordinates are never returned directly.
     */
    fun toCoarseCellOnly(latitude: Double, longitude: Double): CoarseCell? =
        CoarseLocationGrid.snapToCell(latitude, longitude)

    @SuppressLint("MissingPermission")
    suspend fun getCoarseCell(context: Context, timeoutMs: Long = 6_000L): CoarseCell? {
        if (!hasCoarseLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val lastKnown = bestLastKnownLocation(manager)
        if (lastKnown != null) {
            return toCoarseCellOnly(lastKnown.latitude, lastKnown.longitude)
        }

        val provider = when {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            manager.isProviderEnabled(LocationManager.PASSIVE_PROVIDER) -> LocationManager.PASSIVE_PROVIDER
            else -> return null
        }

        val location = withTimeoutOrNull(timeoutMs) {
            requestSingleCoarseFix(context, manager, provider)
        } ?: return null

        return toCoarseCellOnly(location.latitude, location.longitude)
    }

    @SuppressLint("MissingPermission")
    private fun bestLastKnownLocation(manager: LocationManager): Location? {
        val candidates = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }
        return candidates.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleCoarseFix(
        context: Context,
        manager: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            runCatching {
                manager.getCurrentLocation(
                    provider,
                    signal,
                    context.mainExecutor
                ) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }

                override fun onProviderDisabled(provider: String) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(null)
                }
            }
            cont.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }
            runCatching {
                @Suppress("DEPRECATION")
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }
}
