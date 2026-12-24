package io.github.kubaidk.myglyphs.core.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerGlyphTest {

    @Test
    fun `countdown lasts exactly the remaining time`() {
        for (ms in listOf(1L, 999L, 1_000L, 61_500L, 300_000L, 3_600_000L)) {
            val animation = TimerGlyph.countdown(ms, 3_600_000)
            assertEquals(ms, animation.frames.sumOf { it.durationMs })
            assertFalse(animation.loop)
        }
    }

    @Test
    fun `an hour needs few frames, the last minute one per second`() {
        assertTrue(TimerGlyph.countdown(3_600_000, 3_600_000).frames.size < 200)
        val lastMinute = TimerGlyph.countdown(60_000, 60_000).frames
        assertEquals(60, lastMinute.size)
        assertTrue(lastMinute.all { it.durationMs == 1_000L })
    }

    @Test
    fun `resuming in the middle shows the same picture`() {
        val resumed = TimerGlyph.countdown(150_000, 300_000).frames.first().toIntArray()
        assertArrayEquals(TimerGlyph.pixels(150_000, 300_000), resumed)
    }
}
