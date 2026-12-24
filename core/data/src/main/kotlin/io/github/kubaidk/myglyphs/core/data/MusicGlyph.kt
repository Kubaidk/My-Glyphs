package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class MusicStyle { BARS, PULSE }

/** Draws the levels of [AudioLevels]. */
object MusicGlyph {

    private const val CENTER = MATRIX_SIZE / 2
    private const val IDLE_BRIGHTNESS = 40

    fun pixels(style: MusicStyle, levels: FloatArray): IntArray {
        require(levels.size == AudioLevels.BANDS) { "Expected ${AudioLevels.BANDS} levels, got ${levels.size}" }
        return when (style) {
            MusicStyle.BARS -> draw { x, y -> bar(levels[x], x, abs(y - CENTER)) }
            MusicStyle.PULSE -> {
                val bass = levels.take(4).average().toFloat()
                val treble = levels.drop(7).average().toFloat()
                draw { x, y -> pulse(bass, treble, hypot((x - CENTER).toFloat(), (y - CENTER).toFloat())) }
            }
        }
    }

    /** One column per band, growing from the middle to both edges of the round matrix. */
    private fun bar(level: Float, x: Int, distance: Int): Int {
        val longest = (0..CENTER).last { MatrixMask.isLed(x, CENTER + it) }
        val covered = (level * (longest + 1) - distance).coerceIn(0f, 1f)
        val brightness = (covered * (255 - 18 * distance)).roundToInt()
        return if (distance == 0) maxOf(brightness, IDLE_BRIGHTNESS) else brightness
    }

    /** A disc as big as the bass, with the outer circle lit by the treble. */
    private fun pulse(bass: Float, treble: Float, distance: Float): Int {
        val disc = (1 + bass * 4.5f - distance).coerceIn(0f, 1f) * 255
        val edge = if (distance > 5.6f) treble * 255 else 0f
        val brightness = maxOf(disc, edge).roundToInt()
        return if (distance == 0f) maxOf(brightness, IDLE_BRIGHTNESS) else brightness
    }

    private inline fun draw(brightness: (x: Int, y: Int) -> Int) = IntArray(MATRIX_CELLS) { cell ->
        if (MatrixMask.isLed(cell)) brightness(cell % MATRIX_SIZE, cell / MATRIX_SIZE) else 0
    }
}
