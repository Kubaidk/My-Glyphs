package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Built-in animations added to a new library, so it is not empty on first start. */
object SampleAnimations {

    fun all(now: Instant): List<SavedAnimation> = listOf(
        SavedAnimation("sample-heartbeat", "Heartbeat", heartbeat(), now, now),
        SavedAnimation("sample-pulse", "Pulse", pulse(), now, now),
        SavedAnimation("sample-spinner", "Spinner", spinner(), now, now),
    )

    private const val CENTER = (MATRIX_SIZE - 1) / 2.0

    private val HEART = listOf(
        ".............",
        ".............",
        "..###...###..",
        ".#####.#####.",
        ".###########.",
        ".###########.",
        "..#########..",
        "...#######...",
        "....#####....",
        ".....###.....",
        "......#......",
        ".............",
        ".............",
    )

    fun heartbeat(): Animation {
        fun heart(brightness: Int, durationMs: Long) = Frame(
            IntArray(MATRIX_CELLS) { i ->
                if (HEART[i / MATRIX_SIZE][i % MATRIX_SIZE] == '#') brightness else 0
            },
            durationMs,
        )
        return Animation(
            listOf(heart(255, 150), heart(90, 100), heart(255, 150), heart(40, 600)),
            loop = true,
        )
    }

    /** A ring growing from the centre to the edge. */
    fun pulse(): Animation {
        val frames = (0..6).map { radius ->
            Frame(
                IntArray(MATRIX_CELLS) { i ->
                    val distance = hypot(i % MATRIX_SIZE - CENTER, i / MATRIX_SIZE - CENTER)
                    if ((distance - radius).let { it > -0.5 && it <= 0.5 }) 255 - radius * 25 else 0
                },
                durationMs = 90,
            )
        }
        return Animation(frames, loop = true)
    }

    /** A dot with a fading tail circling the centre. */
    fun spinner(steps: Int = 24, radius: Double = 5.0): Animation {
        fun cell(step: Int): Int {
            val angle = 2 * PI * (step % steps) / steps
            val x = (CENTER + radius * cos(angle)).roundToInt()
            val y = (CENTER + radius * sin(angle)).roundToInt()
            return y * MATRIX_SIZE + x
        }
        val frames = List(steps) { step ->
            val pixels = IntArray(MATRIX_CELLS)
            pixels[cell(step + steps - 2)] = 40
            pixels[cell(step + steps - 1)] = 110
            pixels[cell(step)] = 255
            Frame(pixels, durationMs = 50)
        }
        return Animation(frames, loop = true)
    }
}
