package io.github.kubaidk.myglyphs.core.video

import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Turns one video image into one matrix [Frame]: square crop → downscale to 13×13 (area
 * average, so thin details don't flicker in and out) → tone mapping → quantize/dither →
 * LED mask. Pure Kotlin, unit-tested on synthetic images.
 */
object FrameConverter {

    /** Sample points per cell side used to average the source area of a cell. */
    private const val SUPERSAMPLE = 4

    private val BAYER_4X4 = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    fun convert(image: GrayImage, settings: ConversionSettings, durationMs: Long): Frame {
        val values = downscale(image, cropOf(image, settings))
        for (i in values.indices) values[i] = tone(values[i], settings)
        return Frame(quantize(values, settings), durationMs)
    }

    /** Square source region of a crop, in pixels. */
    data class Crop(val left: Float, val top: Float, val side: Float)

    fun cropOf(image: GrayImage, settings: ConversionSettings): Crop {
        val zoom = settings.zoom.coerceIn(ConversionSettings.MIN_ZOOM, ConversionSettings.MAX_ZOOM)
        val side = min(image.width, image.height) / zoom
        // Keep the whole square inside the image.
        val cx = (settings.centerX.coerceIn(0f, 1f) * image.width).coerceIn(side / 2, image.width - side / 2)
        val cy = (settings.centerY.coerceIn(0f, 1f) * image.height).coerceIn(side / 2, image.height - side / 2)
        return Crop(cx - side / 2, cy - side / 2, side)
    }

    /** Average brightness (0..1) of each matrix cell's area of the crop. */
    private fun downscale(image: GrayImage, crop: Crop): FloatArray {
        val cellSide = crop.side / MATRIX_SIZE
        val result = FloatArray(MATRIX_CELLS)
        for (cy in 0 until MATRIX_SIZE) {
            for (cx in 0 until MATRIX_SIZE) {
                var sum = 0f
                for (sy in 0 until SUPERSAMPLE) {
                    for (sx in 0 until SUPERSAMPLE) {
                        val x = crop.left + (cx + (sx + 0.5f) / SUPERSAMPLE) * cellSide
                        val y = crop.top + (cy + (sy + 0.5f) / SUPERSAMPLE) * cellSide
                        sum += bilinear(image, x, y)
                    }
                }
                result[cy * MATRIX_SIZE + cx] = sum / (SUPERSAMPLE * SUPERSAMPLE * 255f)
            }
        }
        return result
    }

    /** Pixel centres are at +0.5; positions outside are clamped to the edge. */
    private fun bilinear(image: GrayImage, x: Float, y: Float): Float {
        val fx = (x - 0.5f).coerceIn(0f, (image.width - 1).toFloat())
        val fy = (y - 0.5f).coerceIn(0f, (image.height - 1).toFloat())
        val x0 = floor(fx).toInt()
        val y0 = floor(fy).toInt()
        val x1 = min(x0 + 1, image.width - 1)
        val y1 = min(y0 + 1, image.height - 1)
        val tx = fx - x0
        val ty = fy - y0
        val top = image[x0, y0] * (1 - tx) + image[x1, y0] * tx
        val bottom = image[x0, y1] * (1 - tx) + image[x1, y1] * tx
        return top * (1 - ty) + bottom * ty
    }

    internal fun tone(value: Float, s: ConversionSettings): Float {
        val contrast = s.contrast.coerceIn(0f, ConversionSettings.MAX_CONTRAST)
        var v = (value - 0.5f) * contrast + 0.5f + s.brightness.coerceIn(-1f, 1f)
        v = v.coerceIn(0f, 1f)
        v = v.pow(s.gamma.coerceIn(ConversionSettings.MIN_GAMMA, ConversionSettings.MAX_GAMMA))
        return if (s.invert) 1f - v else v
    }

    private fun quantize(values: FloatArray, s: ConversionSettings): IntArray {
        val levels = s.levels.coerceIn(2, ConversionSettings.MAX_LEVELS)
        val out = IntArray(MATRIX_CELLS)
        when (s.mode) {
            ToneMode.GRAYSCALE -> for (i in values.indices) out[i] = (values[i] * 255).roundToInt()
            ToneMode.THRESHOLD -> {
                val t = s.threshold.coerceIn(0f, 1f)
                for (i in values.indices) out[i] = if (values[i] >= t && values[i] > 0f) 255 else 0
            }
            ToneMode.ORDERED_DITHER -> for (i in values.indices) {
                val x = i % MATRIX_SIZE
                val y = i / MATRIX_SIZE
                val offset = (BAYER_4X4[(y % 4) * 4 + x % 4] + 0.5f) / 16f - 0.5f
                out[i] = level(values[i] + offset / (levels - 1), levels)
            }
            ToneMode.ERROR_DIFFUSION -> {
                val work = values.copyOf()
                for (i in work.indices) {
                    if (!MatrixMask.isLed(i)) continue // error only spreads between real LEDs
                    out[i] = level(work[i], levels)
                    val error = work[i] - out[i] / 255f
                    val x = i % MATRIX_SIZE
                    spread(work, x + 1, i / MATRIX_SIZE, error * 7 / 16)
                    spread(work, x - 1, i / MATRIX_SIZE + 1, error * 3 / 16)
                    spread(work, x, i / MATRIX_SIZE + 1, error * 5 / 16)
                    spread(work, x + 1, i / MATRIX_SIZE + 1, error * 1 / 16)
                }
            }
        }
        for (i in out.indices) if (!MatrixMask.isLed(i)) out[i] = 0
        return out
    }

    private fun spread(work: FloatArray, x: Int, y: Int, amount: Float) {
        if (MatrixMask.isLed(x, y)) work[y * MATRIX_SIZE + x] += amount
    }

    /** Nearest of [levels] evenly spaced values in 0..255. */
    private fun level(value: Float, levels: Int): Int {
        val step = (value.coerceIn(0f, 1f) * (levels - 1)).roundToInt()
        return (step * 255f / (levels - 1)).roundToInt()
    }
}
