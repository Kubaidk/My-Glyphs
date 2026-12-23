package io.github.kubaidk.myglyphs.core.video

import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GifDecoderTest {

    /** Writes GIFs with a black/white/gray/black palette and uncompressed (but valid) LZW data. */
    private class GifWriter(val width: Int, val height: Int) {
        private val out = ByteArrayOutputStream()

        init {
            out.write("GIF89a".toByteArray())
            u16(width)
            u16(height)
            bytes(0x80 or 1, 0, 0)
            bytes(0, 0, 0, 255, 255, 255, 100, 100, 100, 0, 0, 0)
        }

        fun frame(
            pixels: List<Int>,
            x: Int = 0,
            y: Int = 0,
            w: Int = width,
            delayCs: Int = 10,
            disposal: Int = 0,
            transparent: Int? = null,
            interlaced: Boolean = false,
        ) = apply {
            bytes(0x21, 0xF9, 4, (disposal shl 2) or (if (transparent != null) 1 else 0))
            u16(delayCs)
            bytes(transparent ?: 0, 0)
            bytes(0x2C)
            u16(x)
            u16(y)
            u16(w)
            u16(pixels.size / w)
            bytes(if (interlaced) 0x40 else 0)
            // A clear code before every pixel pair keeps the codes at 8 bits, i.e. whole bytes.
            val codes = pixels.chunked(2).flatMap { listOf(CLEAR) + it } + (CLEAR + 1)
            bytes(7)
            codes.chunked(255).forEach { block ->
                bytes(block.size)
                bytes(*block.toIntArray())
            }
            bytes(0)
        }

        fun build(): ByteArray = out.toByteArray() + 0x3B

        private fun bytes(vararg values: Int) = values.forEach { out.write(it) }
        private fun u16(value: Int) = bytes(value and 0xFF, value shr 8)

        private companion object {
            const val CLEAR = 128
        }
    }

    private fun canvases(gif: ByteArray): List<List<Int>> =
        GifDecoder(gif).frames().map { frame -> frame.canvas.map { it.toInt() and 0xFF } }.toList()

    @Test
    fun `reads size, colours and frame lengths`() {
        val gif = GifWriter(2, 2)
            .frame(listOf(1, 0, 2, 1), delayCs = 7)
            .frame(listOf(0, 0, 0, 1), delayCs = 50)
            .build()
        val decoder = GifDecoder(gif)
        assertEquals(2 to 2, decoder.width to decoder.height)
        assertEquals(listOf(70L, 500L), decoder.frameDurationsMs())
        assertEquals(listOf(listOf(255, 0, 100, 255), listOf(0, 0, 0, 255)), canvases(gif))
    }

    @Test
    fun `missing or tiny delay plays like in a browser`() {
        val writer = GifWriter(1, 1)
        listOf(0, 1, 2).forEach { writer.frame(listOf(1), delayCs = it) }
        assertEquals(listOf(100L, 100L, 20L), GifDecoder(writer.build()).frameDurationsMs())
    }

    @Test
    fun `partial frame is drawn over the previous one, transparent pixels keep it`() {
        val gif = GifWriter(3, 1).frame(listOf(1, 1, 1)).frame(listOf(3, 2), x = 1, w = 2, transparent = 3).build()
        assertEquals(listOf(255, 255, 100), canvases(gif)[1])
    }

    @Test
    fun `disposal clears the frame or restores what was under it`() {
        fun third(disposal: Int) = canvases(
            GifWriter(3, 1).frame(listOf(1, 1, 1))
                .frame(listOf(2), x = 1, w = 1, disposal = disposal)
                .frame(listOf(2), x = 0, w = 1)
                .build(),
        )[2]
        assertEquals("keep", listOf(100, 100, 255), third(1))
        assertEquals("clear", listOf(100, 0, 255), third(2))
        assertEquals("restore", listOf(100, 255, 255), third(3))
    }

    @Test
    fun `interlaced rows are put in order`() {
        // Stored order for 5 rows: 0, 4, 2, 1, 3.
        val gif = GifWriter(1, 5).frame(listOf(1, 0, 0, 2, 0), interlaced = true).build()
        assertEquals(listOf(255, 100, 0, 0, 0), canvases(gif).single())
    }

    @Test
    fun `cut-off file gives the frames before the damage`() {
        val gif = GifWriter(2, 2).frame(listOf(1, 1, 1, 1)).frame(listOf(0, 0, 0, 0)).build()
        assertEquals(1, canvases(gif.copyOf(gif.size - 6)).size)
        // No shortened file may crash the decoder with anything but VideoReadException.
        for (size in 0..gif.size) {
            try {
                canvases(gif.copyOf(size))
            } catch (_: VideoReadException) {
                // expected for a damaged header
            }
        }
    }

    @Test
    fun `other files are refused`() {
        assertFalse(GifDecoder.isGif("RIFF....".toByteArray()))
        assertThrows(VideoReadException::class.java) { GifDecoder("GIF89a".toByteArray()) }
        assertThrows(VideoReadException::class.java) { GifDecoder(ByteArray(100)) }
    }

    @Test
    fun `compressed gif from the README decodes completely`() {
        val decoder = GifDecoder(File("../../docs/media/spinner.gif").readBytes())
        val hasBrightPixels = decoder.frames().map { frame -> frame.canvas.any { it.toInt() and 0xFF > 200 } }.toList()
        assertEquals(decoder.frameDurationsMs().size, hasBrightPixels.size)
        assertTrue(hasBrightPixels.size > 1 && hasBrightPixels.all { it })
    }

    @Test
    fun `a 13x13 pixel art gif arrives on the matrix sharp`() {
        val pixels = List(169) { i -> if ((i % 13 + i / 13) % 2 == 0) 1 else 0 }
        val canvas = GifDecoder(GifWriter(13, 13).frame(pixels).build()).frames().first().canvas
        val frame = ClipConverter.convert(
            listOf(GrayImage(13, 13, canvas).scaledTo(160)), listOf(100L), ConversionSettings(),
        ).single()
        assertTrue("lit: ${frame[6, 6]}", frame[6, 6] > 230)
        assertTrue("dark: ${frame[7, 6]}", frame[7, 6] < 25)
    }

    @Test
    fun `large images are averaged down, keeping the aspect ratio`() {
        val scaled = GrayImage.of(400, 200) { x, _ -> if (x % 2 == 0) 0 else 200 }.scaledTo(100)
        assertEquals(100 to 50, scaled.width to scaled.height)
        assertEquals(100, scaled[50, 25])
    }
}
