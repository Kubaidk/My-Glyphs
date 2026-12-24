package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.SmallDigits
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/** A number inside a progress ring; shared by the battery level and the timer. */
internal object RingGlyph {

    private const val CENTER = MATRIX_SIZE / 2
    private const val OFF_BRIGHTNESS = 25

    /** Cells of the outermost circle, clockwise from the top. */
    private val ring: List<Int> = (0 until MATRIX_CELLS)
        .filter { hypot(dx(it), dy(it)) in 5.6..6.6 }
        .sortedBy { atan2(dx(it), -dy(it)).mod(2 * PI) }

    val size: Int = ring.size

    /** @param brightness of the ring cell with the given position, or null for an unlit one */
    fun pixels(number: Int, brightness: (position: Int) -> Int?): IntArray {
        val pixels = IntArray(MATRIX_CELLS)
        SmallDigits.draw(pixels, number.toString(), top = CENTER - SmallDigits.HEIGHT / 2)
        ring.forEachIndexed { position, cell -> pixels[cell] = brightness(position) ?: OFF_BRIGHTNESS }
        return pixels
    }

    private fun dx(cell: Int) = (cell % MATRIX_SIZE - CENTER).toDouble()
    private fun dy(cell: Int) = (cell / MATRIX_SIZE - CENTER).toDouble()
}
