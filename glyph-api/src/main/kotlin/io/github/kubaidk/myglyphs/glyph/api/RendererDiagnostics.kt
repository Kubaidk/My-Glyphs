package io.github.kubaidk.myglyphs.glyph.api

import kotlinx.coroutines.flow.StateFlow

/** Timing of the frames sent during the current/last playback. */
data class RenderStats(
    val frames: Int = 0,
    /** Average and maximum duration of one renderFrame call (e.g. one SDK call). */
    val avgRenderMs: Double = 0.0,
    val maxRenderMs: Double = 0.0,
    /** Frames per second actually achieved, measured between frame starts. */
    val fps: Double = 0.0,
)

/**
 * Optional debugging hooks of a renderer, used by the SDK test screen (Phase 1).
 * Not part of [GlyphRenderer] because normal app code must not depend on them.
 */
interface RendererDiagnostics {

    val stats: StateFlow<RenderStats>

    /** Ids of alternative ways to send frames to the hardware; empty if there is only one. */
    val renderModes: List<String>

    val renderMode: StateFlow<String?>

    fun selectRenderMode(mode: String)

    /** Human-readable facts about the device/SDK, e.g. for docs/SDK_NOTES.md. */
    suspend fun diagnostics(): String
}
