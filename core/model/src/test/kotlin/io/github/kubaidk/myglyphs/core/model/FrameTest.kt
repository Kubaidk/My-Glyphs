package io.github.kubaidk.myglyphs.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FrameTest {

    @Test
    fun `get reads row-major pixels`() {
        val pixels = IntArray(MATRIX_CELLS).also { it[2 * MATRIX_SIZE + 5] = 200 }
        val frame = Frame(pixels, durationMs = 100)

        assertEquals(200, frame[5, 2])
        assertEquals(0, frame[2, 5])
    }

    @Test
    fun `frames with same content are equal`() {
        assertEquals(Frame.blank(100), Frame.blank(100))
        assertEquals(Frame.blank(100).hashCode(), Frame.blank(100).hashCode())
        assertNotEquals(Frame.blank(100), Frame.blank(200))
    }

    @Test
    fun `frame is not affected by later changes to the source array`() {
        val pixels = IntArray(MATRIX_CELLS)
        val frame = Frame(pixels, durationMs = 100)

        pixels[0] = 255

        assertEquals(0, frame[0, 0])
    }

    @Test(expected = IllegalArgumentException::class)
    fun `wrong pixel count is rejected`() {
        Frame(IntArray(10), durationMs = 100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `brightness above 255 is rejected`() {
        Frame(IntArray(MATRIX_CELLS) { 256 }, durationMs = 100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `non-positive duration is rejected`() {
        Frame.blank(durationMs = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `animation without frames is rejected`() {
        Animation(frames = emptyList())
    }
}
