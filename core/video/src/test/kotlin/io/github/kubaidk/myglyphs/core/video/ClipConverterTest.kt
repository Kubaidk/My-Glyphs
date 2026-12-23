package io.github.kubaidk.myglyphs.core.video

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipConverterTest {

    private val auto = ConversionSettings.AUTO

    /** A dark 40×40 square on a light background, its left top corner at [left], [top]. */
    private fun square(left: Int, top: Int, w: Int = 160, h: Int = 90, subject: Int = 90, background: Int = 200) =
        GrayImage.of(w, h) { x, y -> if (x in left until left + 40 && y in top until top + 40) subject else background }

    private fun convert(images: List<GrayImage>, settings: ConversionSettings) =
        ClipConverter.convert(images, images.map { 100L }, settings)

    @Test
    fun `a dark subject on a light background lights up on a dark matrix`() {
        val frame = convert(listOf(square(60, 25)), auto).single()
        assertTrue("${frame[6, 6]}", frame[6, 6] > 200) // edges are a bit brighter than the inside
        assertEquals(0, frame[1, 6])
        assertEquals(0, frame[6, 0])
    }

    @Test
    fun `a light subject on a dark background gives the same picture`() {
        val dark = convert(listOf(square(60, 25)), auto).single()
        val light = convert(listOf(square(60, 25, subject = 200, background = 90)), auto).single()
        assertEquals(dark, light)
    }

    @Test
    fun `low contrast clip uses the full range`() {
        val dull = square(60, 25, subject = 110, background = 140)
        val plain = convert(listOf(dull), ConversionSettings()).single()
        assertTrue(abs(plain[6, 6] - plain[1, 6]) <= 30)
        val stretched = convert(listOf(dull), ConversionSettings(autoLevels = true)).single()
        assertEquals(0, stretched[6, 6])
        assertEquals(255, stretched[1, 6])
    }

    @Test
    fun `contrast is set once for the clip, a dim frame stays dimmer`() {
        val frames = convert(listOf(square(60, 25, subject = 0), square(60, 25, subject = 150)), auto)
        assertTrue("${frames[0][6, 6]}", frames[0][6, 6] > 200)
        assertTrue("${frames[1][6, 6]}", frames[1][6, 6] in 1..150)
    }

    @Test
    fun `an empty scene stays dark instead of showing noise`() {
        val noise = GrayImage.of(160, 90) { x, y -> 200 + (x * 7 + y * 13) % 3 }
        val frame = convert(listOf(noise), auto).single()
        assertTrue((0..168).all { frame[it % 13, it / 13] < 40 })
    }

    @Test
    fun `framing finds a subject at the side`() {
        val image = square(110, 40)
        val crop = FrameConverter.cropOf(image, ClipConverter.frameSubject(listOf(image), auto))
        assertTrue("$crop", crop.left <= 113f && crop.left + crop.side >= 147f)
        assertTrue("$crop", crop.top <= 43f && crop.top + crop.side >= 77f)
        assertTrue("zoomed in: $crop", crop.side < 60f)
    }

    @Test
    fun `framing covers the path of a moving subject, even wider than the short side`() {
        val images = listOf(square(5, 25), square(60, 25), square(115, 25))
        val settings = ClipConverter.frameSubject(images, auto)
        val crop = FrameConverter.cropOf(images[0], settings)
        assertTrue("$crop", settings.zoom < 1f)
        assertTrue("$crop", crop.left <= 15f && crop.left + crop.side >= 145f)
        // Outside the picture the matrix stays dark.
        assertEquals(0, convert(images, settings)[1][6, 0])
    }

    @Test
    fun `framing without a subject changes nothing`() {
        val flat = GrayImage.of(160, 90) { _, _ -> 77 }
        assertEquals(auto, ClipConverter.frameSubject(listOf(flat), auto))
    }
}
