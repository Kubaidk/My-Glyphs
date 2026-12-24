package io.github.kubaidk.myglyphs.tools

import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val FREE_MS = 1_000L

/**
 * Waits until whoever took over the matrix is done. Waiting notifications pause for a moment
 * between their turns, so it has to stay dark for a while.
 */
suspend fun GlyphRenderer.awaitFree() {
    do {
        state.first { it !is PlaybackState.Playing }
        val next = withTimeoutOrNull(FREE_MS) { state.first { it is PlaybackState.Playing } }
    } while (next != null)
}
