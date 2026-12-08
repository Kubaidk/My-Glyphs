package io.github.kubaidk.myglyphs.glyph.nothing

import android.content.Context
import android.util.Log
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.FrameLoopRenderer

/**
 * Renderer on top of the Nothing Glyph Matrix SDK.
 *
 * Phase 0 stub: logs only. Phase 1 implements the SDK lifecycle (init/register/unInit) and
 * compares the raw int[] path with the Bitmap -> GlyphMatrixObject path (docs/SDK_NOTES.md).
 */
class NothingGlyphRenderer(
    @Suppress("unused") private val context: Context,
) : FrameLoopRenderer() {

    override fun renderFrame(frame: Frame) {
        Log.d(TAG, "renderFrame: not implemented yet (Phase 1)")
    }

    override fun clear() {
        Log.d(TAG, "clear: not implemented yet (Phase 1)")
    }

    private companion object {
        const val TAG = "NothingGlyphRenderer"
    }
}
