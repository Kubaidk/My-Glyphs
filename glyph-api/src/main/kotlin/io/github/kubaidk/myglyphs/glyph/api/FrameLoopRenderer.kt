package io.github.kubaidk.myglyphs.glyph.api

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shared playback logic (frame timing, looping, stop/replace) so that the real and the fake
 * renderer only implement how one frame is shown. Being plain Kotlin, it is unit-tested with
 * virtual time.
 */
abstract class FrameLoopRenderer : GlyphRenderer {

    private val _state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val lock = Any()
    private var currentJob: Job? = null
    private val playMutex = Mutex()

    /** Shows one frame on the matrix. */
    protected abstract fun renderFrame(frame: Frame)

    /** Turns the matrix off. */
    protected abstract fun clear()

    override suspend fun play(animation: Animation) {
        // Cancel the running animation, then wait (mutex) until it has cleaned up, so its
        // clear() can never blank a frame of the new animation.
        stop()
        playMutex.withLock {
            coroutineScope {
                val job = launch { runLoop(animation) }
                synchronized(lock) { currentJob = job }
                try {
                    job.join()
                } finally {
                    synchronized(lock) {
                        if (currentJob === job) currentJob = null
                    }
                }
            }
        }
    }

    override fun stop() {
        synchronized(lock) { currentJob?.cancel() }
    }

    private suspend fun runLoop(animation: Animation) {
        try {
            do {
                animation.frames.forEachIndexed { index, frame ->
                    renderFrame(frame)
                    _state.value = PlaybackState.Playing(frame, index)
                    delay(frame.durationMs)
                }
            } while (animation.loop)
            finish(PlaybackState.Idle)
        } catch (e: CancellationException) {
            finish(PlaybackState.Idle)
            throw e
        } catch (e: Exception) {
            finish(PlaybackState.Error(e.message ?: e::class.simpleName.orEmpty()))
        }
    }

    private fun finish(newState: PlaybackState) {
        runCatching { clear() }
        _state.value = newState
    }
}
