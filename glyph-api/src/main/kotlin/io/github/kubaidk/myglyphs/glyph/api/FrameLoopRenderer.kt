package io.github.kubaidk.myglyphs.glyph.api

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield

/**
 * Shared playback logic (frame timing, looping, stop/replace, timing stats) so that the real
 * and the fake renderer only implement how one frame is shown. Being plain Kotlin, it is
 * unit-tested with virtual time.
 *
 * @param nanoClock monotonic clock in nanoseconds; tests pass the virtual test clock.
 */
abstract class FrameLoopRenderer(
    private val nanoClock: () -> Long = System::nanoTime,
) : GlyphRenderer, RendererDiagnostics {

    private val _state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _stats = MutableStateFlow(RenderStats())
    override val stats: StateFlow<RenderStats> = _stats.asStateFlow()

    private val _renderMode = MutableStateFlow<String?>(null)
    override val renderMode: StateFlow<String?> = _renderMode.asStateFlow()
    override val renderModes: List<String> get() = emptyList()

    private val lock = Any()
    private var currentJob: Job? = null
    private var generation = 0L
    private val playMutex = Mutex()

    /** Shows one frame on the matrix. */
    protected abstract fun renderFrame(frame: Frame)

    /** Turns the matrix off. */
    protected abstract fun clear()

    override fun selectRenderMode(mode: String) {
        require(mode in renderModes) { "Unknown render mode $mode" }
        _renderMode.value = mode
    }

    override suspend fun diagnostics(): String = ""

    /** Lets subclasses report a failure that happens outside a frame, e.g. no connection. */
    protected fun reportError(message: String) {
        _state.value = PlaybackState.Error(message)
    }

    override suspend fun play(animation: Animation) {
        // Every play()/stop() starts a new generation. A play only runs if nothing newer
        // happened while it waited for the previous animation to clean up.
        val myGeneration = synchronized(lock) {
            currentJob?.cancel()
            ++generation
        }
        // Wait (mutex) until the cancelled animation has cleaned up, so its clear() can never
        // blank a frame of the new animation.
        playMutex.withLock {
            coroutineScope {
                val job = launch(start = CoroutineStart.LAZY) { runLoop(animation) }
                val isCurrent = synchronized(lock) {
                    (generation == myGeneration).also { if (it) currentJob = job }
                }
                if (!isCurrent) {
                    job.cancel() // superseded by a newer play() or a stop()
                    return@coroutineScope
                }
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
        synchronized(lock) {
            generation++
            currentJob?.cancel()
        }
    }

    private suspend fun runLoop(animation: Animation) {
        val timing = TimingCollector()
        _stats.value = RenderStats()
        var nextFrameAt = nanoClock()
        try {
            do {
                animation.frames.forEachIndexed { index, frame ->
                    val renderStart = nanoClock()
                    renderFrame(frame)
                    _stats.value = timing.record(renderStart, nanoClock())
                    _state.value = PlaybackState.Playing(frame, index)

                    // Schedule against the clock, so the time spent in renderFrame does not
                    // stretch every frame. If we are late, don't burst to catch up.
                    nextFrameAt += frame.durationMs * NANOS_PER_MS
                    val waitNanos = nextFrameAt - nanoClock()
                    if (waitNanos > 0) {
                        delay((waitNanos + NANOS_PER_MS - 1) / NANOS_PER_MS)
                    } else {
                        nextFrameAt = nanoClock()
                        yield() // keeps stop() working even when frames are sent back-to-back
                    }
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

    private class TimingCollector {
        private var frames = 0
        private var totalRenderNanos = 0L
        private var maxRenderNanos = 0L
        private var firstStart = 0L

        fun record(renderStart: Long, renderEnd: Long): RenderStats {
            if (frames == 0) firstStart = renderStart
            frames++
            val duration = renderEnd - renderStart
            totalRenderNanos += duration
            maxRenderNanos = maxOf(maxRenderNanos, duration)
            val span = renderStart - firstStart
            return RenderStats(
                frames = frames,
                avgRenderMs = totalRenderNanos.toDouble() / frames / NANOS_PER_MS,
                maxRenderMs = maxRenderNanos.toDouble() / NANOS_PER_MS,
                fps = if (frames > 1 && span > 0) (frames - 1) * 1e9 / span else 0.0,
            )
        }
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
    }
}
