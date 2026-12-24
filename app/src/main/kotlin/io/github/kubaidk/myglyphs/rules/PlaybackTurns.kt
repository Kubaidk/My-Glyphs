package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/**
 * Shares the matrix between notifications: whoever wants to play waits for a turn, and because
 * [Mutex] serves its queue in order, looping animations alternate by themselves.
 */
class PlaybackTurns(private val renderer: GlyphRenderer) {

    private val turn = Mutex()
    private val waiting = MutableStateFlow(0)

    /** An incoming call plays outside the queue; everyone else waits until it is over. */
    val isPaused = MutableStateFlow(false)

    /** Whether what is on the matrix now belongs to a notification. */
    val isTaken: Boolean get() = turn.isLocked

    suspend fun playOnce(animation: Animation) = inTurn { renderer.play(animation) }

    /**
     * Loops [animation], giving way whenever another one waits. Returns only when [isOver], or
     * when the playback was stopped or replaced from the app, widget or tile; then
     * [onStoppedElsewhere] is called before anyone else gets a turn.
     */
    suspend fun loop(animation: Animation, isOver: () -> Boolean, onStoppedElsewhere: () -> Unit) {
        val looping = animation.copy(loop = true)
        var isFinished = false
        while (!isFinished) {
            inTurn {
                if (isOver()) {
                    isFinished = true
                } else if (playUntilNeeded(looping) && !isPaused.value) {
                    isFinished = true
                    onStoppedElsewhere()
                }
            }
        }
    }

    /** @return true if the playback ended without us ending it */
    private suspend fun playUntilNeeded(animation: Animation): Boolean = coroutineScope {
        var endedElsewhere = false
        val playback = launch {
            renderer.play(animation)
            endedElsewhere = true
        }
        val giveWay = launch {
            // Alone: a newcomer is shown at once. Otherwise everyone gets a whole turn.
            if (waiting.value > 0) delay(TURN_MS)
            waiting.first { it > 0 }
            playback.cancel()
        }
        playback.join()
        giveWay.cancel()
        endedElsewhere
    }

    private suspend fun inTurn(block: suspend () -> Unit) {
        waiting.update { it + 1 }
        try {
            turn.lock()
        } finally {
            waiting.update { it - 1 }
        }
        try {
            isPaused.first { !it }
            block()
        } finally {
            turn.unlock()
        }
    }

    companion object {
        /** The same for every animation, however long it is. */
        const val TURN_MS = 3_000L
    }
}
