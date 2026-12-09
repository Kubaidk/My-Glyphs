package io.github.kubaidk.myglyphs.debug

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Playback speed for animated patterns; [MAX] sends frames back-to-back. */
enum class TestFps(val fps: Int?) {
    FPS_5(5), FPS_10(10), FPS_20(20), FPS_30(30), MAX(null);

    val frameMs: Long get() = fps?.let { 1000L / it } ?: 1L
}

/**
 * Patterns for measuring the Glyph Matrix (Phase 1, docs/SDK_NOTES.md). Static patterns are
 * re-sent once per second so they stay lit.
 */
enum class TestPattern(val animated: Boolean) {
    /** One dot circling the centre: smoothness / max FPS. */
    ORBIT(animated = true),

    /** Asymmetric "L" + dot: reveals rotation and mirroring. */
    ORIENTATION(animated = false),

    /** Every cell at 255: photograph it to get the circular LED mask. */
    ALL_ON(animated = false),

    /** Brightness 0 → 255 from left to right: value scale and gamma. */
    GRADIENT(animated = false),

    /** One full row at a time, top to bottom: pixel order and mask per row. */
    ROW_SCAN(animated = true),
    ;

    fun build(fps: TestFps): Animation = when (this) {
        ORBIT -> orbit(fps.frameMs)
        ORIENTATION -> still(orientationMarker())
        ALL_ON -> still(IntArray(MATRIX_CELLS) { 255 })
        GRADIENT -> still(IntArray(MATRIX_CELLS) { i -> (i % MATRIX_SIZE) * 255 / (MATRIX_SIZE - 1) })
        ROW_SCAN -> rowScan(fps.frameMs)
    }

    private companion object {
        const val STILL_RESEND_MS = 1_000L

        fun still(pixels: IntArray) = Animation(listOf(Frame(pixels, STILL_RESEND_MS)), loop = true)

        fun orbit(frameMs: Long, steps: Int = 24, radius: Double = 5.0): Animation {
            val center = (MATRIX_SIZE - 1) / 2.0
            val frames = List(steps) { step ->
                val angle = 2 * PI * step / steps
                val x = (center + radius * cos(angle)).roundToInt()
                val y = (center + radius * sin(angle)).roundToInt()
                Frame(IntArray(MATRIX_CELLS).also { it[y * MATRIX_SIZE + x] = 255 }, frameMs)
            }
            return Animation(frames, loop = true)
        }

        fun rowScan(frameMs: Long): Animation {
            val frames = List(MATRIX_SIZE) { row ->
                Frame(IntArray(MATRIX_CELLS) { i -> if (i / MATRIX_SIZE == row) 255 else 0 }, frameMs)
            }
            return Animation(frames, loop = true)
        }

        /** Vertical bar x=4, y=3..9, foot y=9, x=4..8, and a dot at (9,3). */
        fun orientationMarker() = IntArray(MATRIX_CELLS).also { p ->
            for (y in 3..9) p[y * MATRIX_SIZE + 4] = 255
            for (x in 4..8) p[9 * MATRIX_SIZE + x] = 255
            p[3 * MATRIX_SIZE + 9] = 255
        }
    }
}
