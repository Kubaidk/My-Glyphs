package io.github.kubaidk.myglyphs.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatrixMaskTest {

    @Test
    fun `mask has the believed 137 LEDs`() {
        assertEquals(137, MatrixMask.ledCount)
    }

    @Test
    fun `centre and edge midpoints are LEDs, corners are not`() {
        assertTrue(MatrixMask.isLed(6, 6))
        assertTrue(MatrixMask.isLed(0, 6))
        assertTrue(MatrixMask.isLed(6, 12))
        assertFalse(MatrixMask.isLed(0, 0))
        assertFalse(MatrixMask.isLed(12, 12))
    }

    @Test
    fun `mask is symmetric`() {
        for (y in 0 until MATRIX_SIZE) for (x in 0 until MATRIX_SIZE) {
            val mirrored = MATRIX_SIZE - 1 - x
            assertEquals(MatrixMask.isLed(x, y), MatrixMask.isLed(mirrored, y))
            assertEquals(MatrixMask.isLed(x, y), MatrixMask.isLed(y, x))
        }
    }

    @Test
    fun `cells outside the grid are not LEDs`() {
        assertFalse(MatrixMask.isLed(-1, 6))
        assertFalse(MatrixMask.isLed(13, 6))
        assertFalse(MatrixMask.isLed(MATRIX_CELLS))
    }
}
