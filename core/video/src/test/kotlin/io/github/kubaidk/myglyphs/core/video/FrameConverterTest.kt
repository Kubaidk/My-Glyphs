package io.github.kubaidk.myglyphs.core.video

import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameConverterTest {

    private val gray = ConversionSettings()

    private fun solid(value: Int, w: Int = 40, h: Int = 30) = GrayImage.of(w, h) { _, _ -> value }

    /** Left half black, right half white. */
    private fun split(w: Int = 130, h: Int = 130) = GrayImage.of(w, h) { x, _ -> if (x < w / 2) 0 else 255 }

    private fun Frame.leds() = (0 until MATRIX_SIZE).flatMap { y -> (0 until MATRIX_SIZE).map { x -> x to y } }
        .filter { (x, y) -> MatrixMask.isLed(x, y) }.map { (x, y) -> this[x, y] }

    private fun convert(image: GrayImage, settings: ConversionSettings = gray) =
        ClipConverter.convert(listOf(image), listOf(100L), settings).single()

    @Test
    fun `solid image gives the same value on every LED and zero outside the mask`() {
        val frame = convert(solid(128))

        assertTrue(frame.leds().all { it == 128 })
        assertEquals(0, frame[0, 0])
        assertEquals(100, frame.durationMs)
    }

    @Test
    fun `downscale averages the area of a cell`() {
        // 1-pixel stripes are far finer than a cell: every cell sees their average.
        val stripes = GrayImage.of(130, 130) { x, _ -> if (x % 2 == 0) 0 else 255 }
        val frame = convert(stripes)
        assertTrue(frame.leds().all { it in 118..137 })
    }

    @Test
    fun `left and right halves stay left and right`() {
        val frame = convert(split())
        assertEquals(0, frame[1, 6])
        assertEquals(255, frame[11, 6])
    }

    @Test
    fun `crop takes the centred square of a wide video and stays inside when moved`() {
        val wide = GrayImage.of(200, 100) { _, _ -> 0 }
        assertEquals(FrameConverter.Crop(50f, 0f, 100f), FrameConverter.cropOf(wide, gray))
        assertEquals(FrameConverter.Crop(0f, 0f, 100f), FrameConverter.cropOf(wide, gray.copy(centerX = 0f)))
        assertEquals(FrameConverter.Crop(100f, 0f, 100f), FrameConverter.cropOf(wide, gray.copy(centerX = 1f)))
    }

    @Test
    fun `zoom shrinks the crop around the chosen centre`() {
        val image = GrayImage.of(200, 200) { _, _ -> 0 }
        val crop = FrameConverter.cropOf(image, gray.copy(zoom = 4f, centerX = 0.25f, centerY = 0.75f))
        assertEquals(FrameConverter.Crop(25f, 125f, 50f), crop)

        // Out-of-range zoom is clamped instead of breaking the crop.
        assertEquals(400f, FrameConverter.cropOf(image, gray.copy(zoom = 0f)).side)
    }

    @Test
    fun `zooming out shows the whole wide video with dark bars`() {
        val wide = GrayImage.of(200, 100) { _, _ -> 255 }
        val settings = gray.copy(zoom = 0.5f)
        assertEquals(FrameConverter.Crop(0f, -50f, 200f), FrameConverter.cropOf(wide, settings))
        val frame = convert(wide, settings)
        assertEquals(255, frame[6, 6])
        assertEquals(0, frame[6, 1])
        assertEquals(0, frame[6, 11])
    }

    @Test
    fun `dragging moves the crop, stops at the edge and returns at once`() {
        val wide = GrayImage.of(200, 100) { _, _ -> 0 }
        val right = FrameConverter.moveCrop(wide, gray, dx = 20f, dy = 0f, zoomBy = 1f)
        assertEquals(70f, FrameConverter.cropOf(wide, right).left, 0.01f)
        val edge = FrameConverter.moveCrop(wide, right, dx = 500f, dy = 0f, zoomBy = 1f)
        assertEquals(100f, FrameConverter.cropOf(wide, edge).left, 0.01f)
        val back = FrameConverter.moveCrop(wide, edge, dx = -10f, dy = 0f, zoomBy = 1f)
        assertEquals(90f, FrameConverter.cropOf(wide, back).left, 0.01f)
    }

    @Test
    fun `pinching zooms around the centre within the limits`() {
        val image = GrayImage.of(200, 200) { _, _ -> 0 }
        val zoomed = FrameConverter.moveCrop(image, gray, dx = 0f, dy = 0f, zoomBy = 2f)
        assertEquals(FrameConverter.Crop(50f, 50f, 100f), FrameConverter.cropOf(image, zoomed))
        assertEquals(ConversionSettings.MAX_ZOOM, FrameConverter.moveCrop(image, gray, 0f, 0f, 100f).zoom)
    }

    @Test
    fun `zooming into the white half gives an all-white frame`() {
        val frame = convert(split(), gray.copy(zoom = 3f, centerX = 0.85f))
        assertTrue(frame.leds().all { it == 255 })
    }

    @Test
    fun `tone mapping is monotonic and invert flips it`() {
        val settings = gray.copy(contrast = 1.7f, brightness = 0.1f, gamma = 0.6f)
        val values = (0..20).map { FrameConverter.tone(it / 20f, settings) }
        assertTrue(values.zipWithNext().all { (a, b) -> a <= b })

        val inverted = gray.copy(invert = true)
        assertEquals(1f, FrameConverter.tone(0f, inverted), 1e-6f)
        assertEquals(0f, FrameConverter.tone(1f, inverted), 1e-6f)
    }

    @Test
    fun `contrast and brightness push values to the ends`() {
        assertEquals(0f, FrameConverter.tone(0.2f, gray.copy(contrast = 4f)), 1e-6f)
        assertEquals(1f, FrameConverter.tone(0.5f, gray.copy(brightness = 1f)), 1e-6f)
    }

    @Test
    fun `threshold gives only on and off`() {
        val ramp = GrayImage.of(130, 130) { x, _ -> x * 255 / 129 }
        val frame = convert(ramp, gray.copy(mode = ToneMode.THRESHOLD, threshold = 0.5f))
        assertEquals(setOf(0, 255), frame.leds().toSet())
        assertEquals(0, frame[1, 6])
        assertEquals(255, frame[11, 6])
    }

    @Test
    fun `dither modes only use the allowed levels and keep the average brightness`() {
        val levels = setOf(0, 85, 170, 255)
        for (mode in listOf(ToneMode.ORDERED_DITHER, ToneMode.ERROR_DIFFUSION)) {
            val frame = convert(solid(100), gray.copy(mode = mode, levels = 4))
            val leds = frame.leds()
            assertTrue("$mode used ${leds.toSet()}", levels.containsAll(leds.toSet()))
            assertEquals("$mode average", 100.0, leds.average(), 15.0)
        }
    }

    @Test
    fun `black stays black and white stays white in every mode`() {
        for (mode in ToneMode.entries) {
            val settings = gray.copy(mode = mode, levels = 2)
            assertTrue("$mode black", convert(solid(0), settings).leds().all { it == 0 })
            assertTrue("$mode white", convert(solid(255), settings).leds().all { it == 255 })
        }
    }
}
