// Adapted and modified from angelomarzocchi/compose-glass (https://github.com/angelomarzocchi/compose-glass),
// licensed under the Apache License, Version 2.0, for com.ninemoonsmusic.dbmeter (Nine Moons Music).
package com.ninemoonsmusic.dbmeter.ui.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

/** Provides the active screen's tilt-driven keylight provider to any descendant glass surface. */
val LocalTiltKeyLight = staticCompositionLocalOf<() -> Offset> { { DefaultKeyLight } }

/**
 * Sensor-driven room keylight tracking device tilt (from compose-glass).
 * The light glides smoothly along the rim of glass surfaces as the phone rotates.
 * Automatically disables sensor registration if system reduced-motion is active.
 */
@Composable
fun rememberTiltKeyLight(enabled: Boolean = true): () -> Offset {
    val reducedMotion = rememberPrefersReducedMotion()
    val tilt = remember { TiltState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val active = enabled && !reducedMotion && !LocalInspectionMode.current

    DisposableEffect(active, lifecycleOwner) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (!active || sensors == null || sensor == null) {
            tilt.x = 0f
            tilt.y = 0f
            return@DisposableEffect onDispose { }
        }
        val filter = TiltFilter()
        val matrix = FloatArray(9)
        val angles = FloatArray(3)
        var lastDispatchNs = 0L
        val minIntervalNs = 48_000_000L // ~20 Hz max cap so static glass isn't invalidated at 50-100 Hz
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.timestamp - lastDispatchNs < minIntervalNs) return
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, angles)
                filter.update(
                    pitchDegrees = Math.toDegrees(angles[1].toDouble()).toFloat(),
                    rollDegrees = Math.toDegrees(angles[2].toDouble()).toFloat(),
                )
                var changed = false
                if (abs(filter.rotationX - tilt.x) > DeadBand) {
                    tilt.x = filter.rotationX
                    changed = true
                }
                if (abs(filter.rotationY - tilt.y) > DeadBand) {
                    tilt.y = filter.rotationY
                    changed = true
                }
                if (changed) {
                    lastDispatchNs = event.timestamp
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        fun start() = sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        fun stop() {
            sensors.unregisterListener(listener)
            filter.reset()
            tilt.x = 0f
            tilt.y = 0f
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> Unit
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stop()
        }
    }
    return remember(tilt) { { keyLightFor(tilt.x, tilt.y) } }
}

internal fun keyLightFor(rotationX: Float, rotationY: Float): Offset = Offset(
    DefaultKeyLight.x + rotationY / TiltFilter.LimitDegrees * 0.8f,
    DefaultKeyLight.y - rotationX / TiltFilter.LimitDegrees * 0.7f,
)

private class TiltState {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
}

private const val DeadBand = 1.6f

internal class TiltFilter(private val limit: Float = LimitDegrees) {
    var rotationX: Float = 0f
        private set
    var rotationY: Float = 0f
        private set

    private var restPitch = Float.NaN
    private var restRoll = Float.NaN

    fun reset() {
        restPitch = Float.NaN
        restRoll = Float.NaN
        rotationX = 0f
        rotationY = 0f
    }

    fun update(pitchDegrees: Float, rollDegrees: Float) {
        if (restPitch.isNaN()) {
            restPitch = pitchDegrees
            restRoll = rollDegrees
            return
        }
        val drift = 0.02f
        restPitch += (pitchDegrees - restPitch) * drift
        restRoll += (rollDegrees - restRoll) * drift

        rotationX = (pitchDegrees - restPitch).coerceIn(-limit, limit)
        rotationY = (rollDegrees - restRoll).coerceIn(-limit, limit)
    }

    companion object {
        const val LimitDegrees = 45f
    }
}
