package io.github.kubaidk.myglyphs.rules

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.suspendCancellableCoroutine

/** Notices that the user picked up a phone lying face down (matrix up) and looked at it. */
fun interface LookDetector {
    /** Suspends until that happens; the sensor only runs while this is active. */
    suspend fun awaitLook()
}

/**
 * Pure logic on the accelerometer's z axis (m/s²): about -9.8 lying face down, +9.8 face up.
 * A phone that was never face down does not count, its matrix was not visible anyway.
 */
class LookTracker {
    private var wasFaceDown = false

    /** @return true once the screen turned towards the user after the phone was face down */
    fun onZ(z: Float): Boolean {
        if (z < FACE_DOWN_Z) wasFaceDown = true
        return wasFaceDown && z > LOOKING_Z
    }

    private companion object {
        const val FACE_DOWN_Z = -7f
        const val LOOKING_Z = 3f
    }
}

class SensorLookDetector @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : LookDetector {

    override suspend fun awaitLook() {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: awaitCancellation()
        val tracker = LookTracker()
        suspendCancellableCoroutine { continuation ->
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (tracker.onZ(event.values[2]) && continuation.isActive) {
                        manager.unregisterListener(this)
                        continuation.resume(Unit)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            continuation.invokeOnCancellation { manager.unregisterListener(listener) }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }
}
