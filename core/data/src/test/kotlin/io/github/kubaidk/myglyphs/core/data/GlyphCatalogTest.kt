package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.MatrixMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlyphCatalogTest {

    @Test
    fun `ids, names and animations are unique`() {
        val all = GlyphCatalog.all
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.name }.toSet().size)
        assertEquals(all.size, all.map { it.animation }.toSet().size)
    }

    @Test
    fun `every glyph moves, loops and lights real LEDs`() {
        for (glyph in GlyphCatalog.all) {
            val animation = glyph.animation
            assertTrue(glyph.name, animation.loop)
            assertTrue(glyph.name, animation.frames.toSet().size > 1)
            assertTrue(glyph.name, animation.frames.any { frame ->
                frame.toIntArray().withIndex().count { (i, value) -> value > 200 && MatrixMask.isLed(i) } >= 2
            })
        }
    }
}
