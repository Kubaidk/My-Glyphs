package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import kotlin.math.roundToInt

/** Battery level as a number inside a ring that fills up clockwise from the top. */
object BatteryGlyph {

    private const val FILL_STEPS = 20

    fun animation(percent: Int): Animation {
        val level = percent.coerceIn(0, 100)
        val lit = if (level == 0) 0 else (RingGlyph.size * level / 100.0).roundToInt().coerceAtLeast(1)
        fun frame(litCells: Int, lastBrightness: Int, durationMs: Long) = Frame(
            RingGlyph.pixels(level) { position ->
                when {
                    position < litCells - 1 -> 255
                    position == litCells - 1 -> lastBrightness
                    else -> null
                }
            },
            durationMs,
        )
        val filling = (1..FILL_STEPS).map { frame(lit * it / FILL_STEPS, 255, 50) }
        val blinking = List(3) { listOf(frame(lit, 60, 350), frame(lit, 255, 350)) }.flatten()
        return Animation(filling + blinking + frame(lit, 255, 500), loop = false)
    }
}
