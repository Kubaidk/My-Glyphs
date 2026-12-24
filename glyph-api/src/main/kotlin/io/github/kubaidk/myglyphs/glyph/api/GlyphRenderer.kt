package io.github.kubaidk.myglyphs.glyph.api

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import kotlinx.coroutines.flow.StateFlow

/** Plays animations on a Glyph Matrix (real hardware or a fake). */
interface GlyphRenderer {

    val state: StateFlow<PlaybackState>

    /**
     * Plays [animation] and suspends until it ends: the last frame finished (non-looping),
     * [stop] was called, another [play] replaced it, or the calling coroutine was cancelled.
     */
    suspend fun play(animation: Animation)

    /**
     * Like [play], for pictures that are not known in advance: [nextFrame] is asked for each
     * frame when it is due.
     */
    suspend fun playLive(nextFrame: () -> Frame)

    /** Stops the current playback, if any, and turns the matrix off. */
    fun stop()

    /**
     * Global brightness, 0..100 %, applied to every frame from the next one on. Only what is
     * sent to the matrix is scaled; [PlaybackState.Playing.frame] stays the animation's frame.
     */
    fun setBrightness(percent: Int)
}

sealed interface PlaybackState {
    data object Idle : PlaybackState

    data class Playing(val frame: Frame, val frameIndex: Int) : PlaybackState

    data class Error(val message: String) : PlaybackState
}
