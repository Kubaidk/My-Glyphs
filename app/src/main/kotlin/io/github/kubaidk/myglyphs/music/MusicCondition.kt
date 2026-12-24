package io.github.kubaidk.myglyphs.music

import android.content.ComponentName
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kubaidk.myglyphs.rules.GlyphNotificationListener
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** Whether music should be on the matrix now. */
fun interface MusicCondition {
    /** Fails with a [SecurityException] without notification access. */
    fun observe(): Flow<Boolean>
}

/** A chosen app is playing and the phone lies face down, i.e. the matrix is visible. */
class FaceDownWithMusic @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val apps: MusicApps,
) : MusicCondition {

    // The sensor runs only while there is music.
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(): Flow<Boolean> =
        combine(playingApps(), apps.chosen()) { playing, chosen -> playing.any { it in chosen } }
            .distinctUntilChanged()
            .flatMapLatest { isPlaying -> if (isPlaying) faceDown() else flowOf(false) }
            .distinctUntilChanged()

    /** Android shows other apps' media sessions only to apps with notification access. */
    private fun playingApps(): Flow<Set<String>> = callbackFlow {
        val manager = context.getSystemService(MediaSessionManager::class.java)
        val listener = ComponentName(context, GlyphNotificationListener::class.java)
        val handler = Handler(Looper.getMainLooper())
        var watched = emptyList<MediaController>()

        fun report() {
            trySend(watched.filter { it.playbackState?.state in PLAYING }.map { it.packageName }.toSet())
        }

        val onPlayback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) = report()
        }

        fun watch(sessions: List<MediaController>) {
            watched.forEach { it.unregisterCallback(onPlayback) }
            watched = sessions
            watched.forEach { it.registerCallback(onPlayback, handler) }
            report()
        }

        val onSessions = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }
        manager.addOnActiveSessionsChangedListener(onSessions, listener, handler)
        watch(manager.getActiveSessions(listener))
        awaitClose {
            manager.removeOnActiveSessionsChangedListener(onSessions)
            watched.forEach { it.unregisterCallback(onPlayback) }
        }
    }.conflate()

    private fun faceDown(): Flow<Boolean> = callbackFlow {
        val manager = context.getSystemService(SensorManager::class.java)
        val tracker = FaceDownTracker()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(tracker.onZ(event.values[2]))
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        manager.registerListener(
            listener,
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            SensorManager.SENSOR_DELAY_NORMAL,
        )
        awaitClose { manager.unregisterListener(listener) }
    }.conflate().distinctUntilChanged()

    private companion object {
        val PLAYING = setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING)
    }
}

/**
 * Pure logic on the accelerometer's z axis (m/s²), -9.8 lying face down. Two limits, so that a
 * table shaking with the bass does not switch the matrix on and off.
 */
class FaceDownTracker {
    private var isFaceDown = false

    fun onZ(z: Float): Boolean {
        isFaceDown = z < if (isFaceDown) LEAVE_Z else ENTER_Z
        return isFaceDown
    }

    private companion object {
        const val ENTER_Z = -8f
        const val LEAVE_Z = -5f
    }
}
