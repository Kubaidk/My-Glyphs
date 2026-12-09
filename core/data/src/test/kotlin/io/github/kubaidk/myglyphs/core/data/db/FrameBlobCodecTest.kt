package io.github.kubaidk.myglyphs.core.data.db

import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import org.junit.Assert.assertEquals
import org.junit.Test

class FrameBlobCodecTest {

    @Test
    fun `encode then decode keeps every pixel and duration`() {
        val frames = listOf(
            Frame(IntArray(MATRIX_CELLS) { it % 256 }, 33),
            Frame(IntArray(MATRIX_CELLS) { 255 }, 60_000),
            Frame.blank(1),
        )

        assertEquals(frames, FrameBlobCodec.decode(FrameBlobCodec.encode(frames)))
    }

    @Test
    fun `size is header plus fixed bytes per frame`() {
        val bytes = FrameBlobCodec.encode(List(3) { Frame.blank(100) })
        assertEquals(1 + 4 + 3 * (4 + MATRIX_CELLS), bytes.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `truncated data is rejected`() {
        val bytes = FrameBlobCodec.encode(listOf(Frame.blank(100)))
        FrameBlobCodec.decode(bytes.copyOf(bytes.size - 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unknown codec version is rejected`() {
        val bytes = FrameBlobCodec.encode(listOf(Frame.blank(100)))
        bytes[0] = 99
        FrameBlobCodec.decode(bytes)
    }
}
