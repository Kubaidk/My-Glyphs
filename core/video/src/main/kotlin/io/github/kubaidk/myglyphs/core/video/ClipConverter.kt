package io.github.kubaidk.myglyphs.core.video

import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * Converts all images of a clip together. Background, contrast range and framing are decided
 * once for the whole clip: deciding them per frame would make the result flicker.
 */
object ClipConverter {

    /** Pixels closer to the background than this (of 255) don't count as the subject. */
    private const val SUBJECT_THRESHOLD = 30

    /** Share of the subject cut off at each side when looking for its edges, i.e. stray specks. */
    private const val FRAMING_TAIL = 0.05

    /** Automatic framing never zooms in further; tiny details have too few pixels anyway. */
    private const val MAX_AUTO_ZOOM = 4f

    /** Smallest contrast range that is stretched, so noise in a flat clip isn't blown up. */
    private const val MIN_RANGE = 0.08f

    fun convert(images: List<GrayImage>, durationsMs: List<Long>, settings: ConversionSettings): List<Frame> {
        if (images.isEmpty()) return emptyList()
        val background = if (settings.isolateSubject) background(images) else null
        val cells = images.map { sharpen(FrameConverter.cells(it, settings, background), settings.sharpness) }
        if (settings.autoLevels) stretch(cells, isolated = background != null)
        return cells.zip(durationsMs) { values, duration -> FrameConverter.toFrame(values, settings, duration) }
    }

    /** [settings] with the crop moved and zoomed so that the subject fills the circle. */
    fun frameSubject(images: List<GrayImage>, settings: ConversionSettings): ConversionSettings {
        val first = images.firstOrNull() ?: return settings
        val background = background(images)
        val columns = LongArray(first.width)
        val rows = LongArray(first.height)
        for (y in 0 until first.height) {
            for (x in 0 until first.width) {
                // Strongest difference over time, so the whole path of a moving subject counts.
                val difference = images.maxOf { abs(it[x, y] - background) }
                if (difference < SUBJECT_THRESHOLD) continue
                columns[x] += difference.toLong()
                rows[y] += difference.toLong()
            }
        }
        if (columns.sum() == 0L) return settings
        val (left, right) = extent(columns)
        val (top, bottom) = extent(rows)
        val width = (right - left).toFloat()
        val height = (bottom - top).toFloat()
        // Rather tight: a slightly cut-off edge hurts less on 13×13 than LEDs wasted on a margin.
        val side = maxOf(maxOf(width, height), hypot(width, height) * 0.8f)
        return settings.copy(
            centerX = (left + right) / 2f / first.width,
            centerY = (top + bottom) / 2f / first.height,
            zoom = (min(first.width, first.height) / side).coerceIn(ConversionSettings.MIN_ZOOM, MAX_AUTO_ZOOM),
        )
    }

    /** Median brightness along the edges of the images. */
    internal fun background(images: List<GrayImage>): Int {
        val histogram = IntArray(256)
        for (image in images) {
            for (x in 0 until image.width) {
                histogram[image[x, 0]]++
                histogram[image[x, image.height - 1]]++
            }
            for (y in 0 until image.height) {
                histogram[image[0, y]]++
                histogram[image[image.width - 1, y]]++
            }
        }
        val half = histogram.sum() / 2
        var seen = 0
        return histogram.indices.first { value ->
            seen += histogram[value]
            seen > half
        }
    }

    /** First (inclusive) and last (exclusive) index holding all but the tails of [weights]. */
    private fun extent(weights: LongArray): Pair<Int, Int> {
        val tail = weights.sum() * FRAMING_TAIL
        var sum = 0L
        val start = weights.indices.first { sum += weights[it]; sum > tail }
        sum = 0L
        val end = weights.indices.reversed().first { sum += weights[it]; sum > tail }
        return start to end + 1
    }

    /** Unsharp mask on the 13×13 result: every cell moves away from the average around it. */
    private fun sharpen(cells: FloatArray, sharpness: Float): FloatArray {
        val amount = sharpness.coerceIn(0f, ConversionSettings.MAX_SHARPNESS)
        if (amount == 0f) return cells
        return FloatArray(MATRIX_CELLS) { i ->
            var sum = 0f
            var count = 0
            for (y in i / MATRIX_SIZE - 1..i / MATRIX_SIZE + 1) {
                for (x in i % MATRIX_SIZE - 1..i % MATRIX_SIZE + 1) {
                    if (x !in 0 until MATRIX_SIZE || y !in 0 until MATRIX_SIZE) continue
                    sum += cells[y * MATRIX_SIZE + x]
                    count++
                }
            }
            cells[i] + amount * (cells[i] - sum / count)
        }
    }

    /** Stretches the used brightness range to 0..1, in place. */
    private fun stretch(clip: List<FloatArray>, isolated: Boolean) {
        val leds = (0 until MATRIX_CELLS).filter { MatrixMask.isLed(it) }
        val sorted = FloatArray(clip.size * leds.size) { clip[it / leds.size][leds[it % leds.size]] }
        sorted.sort()
        fun percentile(p: Float) = sorted[(p * (sorted.size - 1)).toInt()]
        // With the background removed, the darkest part is its leftover noise: turn it off.
        val low = percentile(if (isolated) 0.3f else 0.02f)
        val range = maxOf(percentile(0.97f) - low, MIN_RANGE)
        for (cells in clip) for (i in cells.indices) cells[i] = ((cells[i] - low) / range).coerceIn(0f, 1f)
    }
}
