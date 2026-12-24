package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class VolumeStyle {
    NUMBER, RING, FILL, STAIRS,

    /** An animation of the user, see [VolumeGlyph.custom]. */
    CUSTOM,
}

/** Volume indicators, all for 0..100 %. */
object VolumeGlyph {

    private const val CENTER = MATRIX_SIZE / 2
    private const val OFF_BRIGHTNESS = 25
    private const val STAIRS = 6
    private const val STAIRS_BOTTOM = 9

    /** [VolumeStyle.CUSTOM] without an animation, e.g. a deleted one, looks like NUMBER. */
    fun pixels(style: VolumeStyle, percent: Int): IntArray {
        val level = percent.coerceIn(0, 100) / 100f
        return when (style) {
            VolumeStyle.NUMBER, VolumeStyle.CUSTOM -> {
                val lit = (RingGlyph.size * level).roundToInt()
                RingGlyph.pixels(percent.coerceIn(0, 100)) { position -> if (position < lit) 255 else null }
            }
            VolumeStyle.RING -> draw { x, y ->
                val dx = (x - CENTER).toDouble()
                val dy = (y - CENTER).toDouble()
                val turn = atan2(dx, -dy).mod(2 * PI) / (2 * PI)
                if (hypot(dx, dy) < 3.6) null else if (turn < level) 1f else 0f
            }
            VolumeStyle.FILL -> draw { _, y -> level * MATRIX_SIZE - (MATRIX_SIZE - 1 - y) }
            VolumeStyle.STAIRS -> draw { x, y ->
                val step = x / 2 // columns 1, 3, 5...
                val isStep = x % 2 == 1 && y in STAIRS_BOTTOM - 1 - step..STAIRS_BOTTOM
                if (isStep) level * STAIRS - step else null
            }
        }
    }

    /**
     * The user's animation as an indicator: its first frame is silence, the last one full volume.
     * A single picture is uncovered from the bottom instead.
     */
    fun custom(animation: Animation, percent: Int): IntArray {
        val level = percent.coerceIn(0, 100) / 100f
        val frames = animation.frames
        if (frames.size > 1) return frames[(level * (frames.size - 1)).roundToInt()].toIntArray()
        val fill = pixels(VolumeStyle.FILL, percent)
        val picture = frames.single().toIntArray()
        return IntArray(MATRIX_CELLS) { picture[it] * fill[it] / 255 }
    }

    /** From silence to full volume: a preview, and a template for the user's own indicator. */
    fun animation(style: VolumeStyle): Animation =
        Animation((0..100 step 10).map { Frame(pixels(style, it), 200) }, loop = true)

    /** @param level how much of a cell is lit, or null for cells that are not part of the picture */
    private inline fun draw(level: (x: Int, y: Int) -> Float?) = IntArray(MATRIX_CELLS) { cell ->
        val lit = if (MatrixMask.isLed(cell)) level(cell % MATRIX_SIZE, cell / MATRIX_SIZE) else null
        if (lit == null) 0 else maxOf(OFF_BRIGHTNESS, (lit.coerceIn(0f, 1f) * 255).roundToInt())
    }
}
