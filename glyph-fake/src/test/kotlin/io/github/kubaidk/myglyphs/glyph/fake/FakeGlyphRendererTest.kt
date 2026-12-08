package io.github.kubaidk.myglyphs.glyph.fake

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeGlyphRendererTest {

    @Test
    fun `logs every frame and the final clear`() = runTest {
        val log = mutableListOf<String>()
        val renderer = FakeGlyphRenderer(log::add)

        renderer.play(Animation(listOf(Frame.blank(50), Frame.blank(70))))

        assertEquals(2, renderer.renderedFrameCount)
        assertEquals(listOf("frame #1 (50 ms)", "frame #2 (70 ms)", "clear"), log)
    }
}
