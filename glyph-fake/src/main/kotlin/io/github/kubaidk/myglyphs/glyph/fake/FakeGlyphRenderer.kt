package io.github.kubaidk.myglyphs.glyph.fake

import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.FrameLoopRenderer

/**
 * Renderer without hardware, for the emulator, tests and CI. The UI shows the current frame
 * from [state]; [log] receives a line per rendered frame (e.g. Logcat in the app).
 */
class FakeGlyphRenderer(
    private val log: (String) -> Unit = {},
) : FrameLoopRenderer() {

    var renderedFrameCount: Int = 0
        private set

    override fun renderFrame(frame: Frame) {
        renderedFrameCount++
        log("frame #$renderedFrameCount (${frame.durationMs} ms)")
    }

    override fun clear() {
        log("clear")
    }
}
