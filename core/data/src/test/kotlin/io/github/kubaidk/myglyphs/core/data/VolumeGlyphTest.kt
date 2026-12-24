package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeGlyphTest {

    private fun plain(brightness: Int) = Frame(IntArray(MATRIX_CELLS) { brightness }, 100)

    @Test
    fun `every step of the phone's volume looks different and louder means more light`() {
        for (style in listOf(VolumeStyle.RING, VolumeStyle.FILL, VolumeStyle.STAIRS)) {
            val sums = (0..15).map { VolumeGlyph.pixels(style, it * 100 / 15).sum() }
            assertEquals("$style: $sums", sums.sorted().distinct(), sums)
        }
        val numbers = (0..100).map { VolumeGlyph.pixels(VolumeStyle.NUMBER, it).toList() }
        assertEquals(101, numbers.toSet().size)
    }

    @Test
    fun `own animation goes from the first to the last frame`() {
        val animation = Animation(List(5) { plain(it * 10) })
        assertEquals(listOf(0, 20, 40), listOf(0, 50, 100).map { VolumeGlyph.custom(animation, it)[0] })
    }

    @Test
    fun `own single picture is uncovered from the bottom`() {
        val animation = Animation(listOf(plain(200)))
        val half = VolumeGlyph.custom(animation, 50)
        assertTrue(half[6] < 30 && half[MATRIX_CELLS - 7] == 200)
        assertEquals(200, VolumeGlyph.custom(animation, 100)[6])
    }
}
