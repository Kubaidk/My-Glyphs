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
    /** Whether the newest request was stop() rather than play(); guarded by [lock]. */
    private var stopRequested = false
    /** A replaced animation left its last frame on the matrix; guarded by [lock]. */
    private var frameLeftOn = false
    private val playMutex = Mutex()

    // Read by the playback loop on another thread.
    @Volatile
    private var brightnessPercent = 100

    /** Shows one frame on the matrix. */
    protected abstract fun renderFrame(frame: Frame)

    /** Turns the matrix off. */
    protected abstract fun clear()

    override fun setBrightness(percent: Int) {
        brightnessPercent = percent.coerceIn(0, 100)
    }

    override fun selectRenderMode(mode: String) {
        require(mode in renderModes) { "Unknown render mode $mode" }
        _renderMode.value = mode
    }

    override suspend fun diagnostics(): String = ""

    /** Lets subclasses report a failure that happens outside a frame, e.g. no connection. */
    protected fun reportError(message: String) {
        _state.value = PlaybackState.Error(message)
    }

    override suspend fun play(animation: Animation) = playFrames(
        sequence {
            do yieldAll(animation.frames.withIndex()) while (animation.loop)
        },
    )

    override suspend fun playLive(nextFrame: () -> Frame) =
        playFrames(generateSequence(nextFrame).map { IndexedValue(0, it) })

    private suspend fun playFrames(frames: Sequence<IndexedValue<Frame>>) {
        // Every play()/stop() starts a new generation. A play only runs if nothing newer
        // happened while it waited for the previous animation to clean up.
        val myGeneration = synchronized(lock) {
            currentJob?.cancel()
            stopRequested = false
            ++generation
        }
        // Wait (mutex) until the cancelled animation has finished, so two loops never send
        // frames at the same time.
        playMutex.withLock {
            coroutineScope {
                val job = launch(start = CoroutineStart.LAZY) { runLoop(frames, myGeneration) }
                val isCurrent = synchronized(lock) {
                    (generation == myGeneration).also { if (it) currentJob = job }
                }
                if (!isCurrent) {
                    job.cancel() // superseded by a newer play() or a stop()
                    // A replaced animation leaves its last frame on (see runLoop); if a stop()
                    // came after it, nobody else will turn the matrix off.
                    if (synchronized(lock) { stopRequested && frameLeftOn }) finish(PlaybackState.Idle)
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
            stopRequested = true
            currentJob?.cancel()
        }
    }

    private suspend fun runLoop(frames: Sequence<IndexedValue<Frame>>, myGeneration: Long) {
        val timing = TimingCollector()
        _stats.value = RenderStats()
        var nextFrameAt = nanoClock()
        try {
            for ((index, frame) in frames) {
                val renderStart = nanoClock()
                renderFrame(scaled(frame, brightnessPercent))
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
            finish(PlaybackState.Idle)
        } catch (e: CancellationException) {
            // Replaced by a newer play(): keep the last frame on, the next animation overwrites
            // it. Turning the matrix off in between would make it flicker, e.g. on every
            // stroke in the editor's live preview. stop() or a cancelled caller turn it off.
            val replaced = synchronized(lock) {
                (generation != myGeneration && !stopRequested).also { if (it) frameLeftOn = true }
            }
            if (!replaced) finish(PlaybackState.Idle)
            throw e
        } catch (e: Exception) {
            finish(PlaybackState.Error(e.message ?: e::class.simpleName.orEmpty()))
        }
    }

    private fun finish(newState: PlaybackState) {
        synchronized(lock) { frameLeftOn = false }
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

/** [frame] with every pixel scaled to [percent] % (rounded); the same frame at 100 %. */
internal fun scaled(frame: Frame, percent: Int): Frame {
    if (percent >= 100) return frame
    val pixels = frame.toIntArray()
    for (i in pixels.indices) pixels[i] = (pixels[i] * percent + 50) / 100
    return Frame(pixels, frame.durationMs)
}
