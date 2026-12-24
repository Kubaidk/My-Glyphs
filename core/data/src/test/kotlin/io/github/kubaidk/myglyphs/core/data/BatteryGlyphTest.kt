package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryGlyphTest {

    private fun lastFrame(percent: Int) = BatteryGlyph.animation(percent).frames.last().toIntArray()

    private fun isRing(cell: Int) = hypot(cell % MATRIX_SIZE - 6.0, cell / MATRIX_SIZE - 6.0) > 5.6

    private fun litRing(percent: Int) = lastFrame(percent).withIndex().count { (i, v) -> isRing(i) && v == 255 }

    @Test
    fun `the ring grows with the level`() {
        assertEquals(0, litRing(0))
        assertTrue(litRing(1) >= 1)
        assertEquals(litRing(100), litRing(50) * 2)
        assertTrue((0..99).all { litRing(it) <= litRing(it + 1) })
    }

    @Test
    fun `half full lights the right side`() {
        val frame = lastFrame(50)
        assertEquals(255, frame[6 * MATRIX_SIZE + 12])
        assertEquals(25, frame[6 * MATRIX_SIZE])
    }

    @Test
    fun `numbers differ, stay on LEDs and off the ring`() {
        val numbers = (0..100).map { level ->
            lastFrame(level).withIndex().filter { (i, v) -> v > 0 && !isRing(i) }.map { it.index }
        }
        assertEquals(101, numbers.toSet().size)
        assertTrue(numbers.flatten().all { MatrixMask.isLed(it) })
    }

    @Test
    fun `plays once and accepts nonsense from the system`() {
        assertFalse(BatteryGlyph.animation(80).loop)
        assertEquals(BatteryGlyph.animation(0), BatteryGlyph.animation(-1))
        assertEquals(BatteryGlyph.animation(100), BatteryGlyph.animation(250))
    }
}
