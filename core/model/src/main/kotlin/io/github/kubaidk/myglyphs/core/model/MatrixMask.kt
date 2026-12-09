package io.github.kubaidk.myglyphs.core.model

/**
 * Which cells of the 13×13 grid have a physical LED.
 *
 * UNVERIFIED: the official README only shows a diagram. A circle of radius 6.5 cells around
 * the centre gives 137 cells, which matches the believed LED count. Replace this with the
 * measured mask once the "All on" test pattern has been photographed (docs/SDK_NOTES.md).
 */
object MatrixMask {

    private const val CENTER = (MATRIX_SIZE - 1) / 2
    private const val RADIUS_SQUARED_X4 = 13 * 13 // (2 × 6.5)², kept in integers

    private val cells = BooleanArray(MATRIX_CELLS) { i ->
        val dx = i % MATRIX_SIZE - CENTER
        val dy = i / MATRIX_SIZE - CENTER
        4 * (dx * dx + dy * dy) <= RADIUS_SQUARED_X4
    }

    /** Number of LEDs. */
    val ledCount: Int = cells.count { it }

    fun isLed(x: Int, y: Int): Boolean =
        x in 0 until MATRIX_SIZE && y in 0 until MATRIX_SIZE && cells[y * MATRIX_SIZE + x]

    fun isLed(index: Int): Boolean = index in 0 until MATRIX_CELLS && cells[index]
}
