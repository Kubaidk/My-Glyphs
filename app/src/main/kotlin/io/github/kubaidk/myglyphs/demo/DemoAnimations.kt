package io.github.kubaidk.myglyphs.demo

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Test animations for the Phase 0 demo screen. */
object DemoAnimations {

    /** A single bright dot circling around the centre of the matrix, looping. */
    fun orbitingDot(steps: Int = 24, radius: Double = 5.0, frameMs: Long = 80): Animation {
        val center = (MATRIX_SIZE - 1) / 2.0
        val frames = List(steps) { step ->
            val angle = 2 * PI * step / steps
            val x = (center + radius * cos(angle)).roundToInt()
            val y = (center + radius * sin(angle)).roundToInt()
            val pixels = IntArray(MATRIX_CELLS).also { it[y * MATRIX_SIZE + x] = 255 }
            Frame(pixels, frameMs)
        }
        return Animation(frames, loop = true)
    }
}
