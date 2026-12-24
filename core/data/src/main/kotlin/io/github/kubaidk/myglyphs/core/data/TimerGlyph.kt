package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import kotlin.math.ceil

/** Countdown: minutes left (seconds in the last minute) inside a ring that empties clockwise. */
object TimerGlyph {

    const val MIN_SECONDS = 5
    const val MAX_SECONDS = 60 * 60

    fun pixels(remainingMs: Long, totalMs: Long): IntArray {
        val seconds = (remainingMs.coerceAtLeast(0) + 999) / 1000
        val number = if (seconds > 60) (seconds + 59) / 60 else seconds
        val lit = ceil(RingGlyph.size * remainingMs.toDouble() / totalMs).toInt().coerceIn(0, RingGlyph.size)
        return RingGlyph.pixels(number.toInt()) { position -> if (position >= RingGlyph.size - lit) 255 else null }
    }

    /** From [remainingMs] to zero; a frame lasts until the picture changes. */
    fun countdown(remainingMs: Long, totalMs: Long): Animation {
        require(remainingMs in 1..totalMs) { "Nothing to count down: $remainingMs of $totalMs ms" }
        val frames = mutableListOf<Frame>()
        var left = remainingMs
        var pixels = pixels(left, totalMs)
        var durationMs = 0L
        while (left > 0) {
            // To the next whole second, where the picture may change.
            val step = (left - 1) % 1000 + 1
            left -= step
            durationMs += step
            val next = pixels(left, totalMs)
            if (left == 0L || !next.contentEquals(pixels)) {
                frames += Frame(pixels, durationMs)
                pixels = next
                durationMs = 0
            }
        }
        return Animation(frames, loop = false)
    }

    fun alarm(): Animation = Animation(
        listOf(Frame(RingGlyph.pixels(0) { 255 }, 300), Frame(IntArray(MATRIX_CELLS), 200)),
        loop = true,
    )
}
