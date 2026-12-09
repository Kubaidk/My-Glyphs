package io.github.kubaidk.myglyphs.core.model

/** Side length of the Glyph Matrix on Phone (4a) Pro. */
const val MATRIX_SIZE = 13

/** Number of cells in one frame (including cells outside the circular LED mask). */
const val MATRIX_CELLS = MATRIX_SIZE * MATRIX_SIZE

/**
 * One animation frame: [MATRIX_CELLS] brightness values 0–255 in row-major order.
 *
 * Not a data class: data classes compare arrays by reference, so equals/hashCode are
 * implemented by content here. The array is copied, so a Frame is effectively immutable.
 */
class Frame(pixels: IntArray, val durationMs: Long) {

    private val pixels: IntArray = pixels.copyOf()

    init {
        require(pixels.size == MATRIX_CELLS) {
            "Frame needs $MATRIX_CELLS pixels, got ${pixels.size}"
        }
        require(pixels.all { it in 0..255 }) { "Pixel brightness must be in 0..255" }
        require(durationMs in 1..MAX_DURATION_MS) {
            "Frame duration must be in 1..$MAX_DURATION_MS ms, got $durationMs"
        }
    }

    operator fun get(x: Int, y: Int): Int = pixels[y * MATRIX_SIZE + x]

    fun toIntArray(): IntArray = pixels.copyOf()

    override fun equals(other: Any?): Boolean =
        other is Frame && durationMs == other.durationMs && pixels.contentEquals(other.pixels)

    override fun hashCode(): Int = 31 * pixels.contentHashCode() + durationMs.hashCode()

    override fun toString(): String = "Frame(durationMs=$durationMs)"

    companion object {
        /** One hour; longer frames make no sense and would not fit storage formats. */
        const val MAX_DURATION_MS: Long = 60 * 60 * 1000

        fun blank(durationMs: Long): Frame = Frame(IntArray(MATRIX_CELLS), durationMs)
    }
}
