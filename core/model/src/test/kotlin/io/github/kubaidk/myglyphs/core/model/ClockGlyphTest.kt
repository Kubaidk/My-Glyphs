package io.github.kubaidk.myglyphs.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockGlyphTest {

    @Test
    fun `every minute of the day has its own picture made of real LEDs`() {
        val all = (0 until 24 * 60).map { ClockGlyph.pixels(it / 60, it % 60, is24Hour = true) }
        assertEquals(24 * 60, all.map { it.toList() }.toSet().size)
        assertTrue(all.all { pixels -> pixels.indices.all { pixels[it] == 0 || MatrixMask.isLed(it) } })
    }

    @Test
    fun `12-hour clock shows 12 at midnight and noon`() {
        val twelve = ClockGlyph.pixels(12, 5, is24Hour = true)
        assertArrayEquals(twelve, ClockGlyph.pixels(0, 5, is24Hour = false))
        assertArrayEquals(twelve, ClockGlyph.pixels(12, 5, is24Hour = false))
        assertArrayEquals(ClockGlyph.pixels(1, 5, is24Hour = false), ClockGlyph.pixels(13, 5, is24Hour = false))
    }
}
