package io.github.kubaidk.myglyphs.tools

import android.os.SystemClock
import io.github.kubaidk.myglyphs.core.data.TimerGlyph
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.rules.LookDetector
import io.github.kubaidk.myglyphs.rules.PhoneUse
import io.github.kubaidk.myglyphs.rules.ScreenPhoneUse
import io.github.kubaidk.myglyphs.rules.SensorLookDetector
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface TimerState {
    data object Idle : TimerState

    /** @param endsAtMs on the clock of [TimerController.nowMs] */
    data class Running(val totalMs: Long, val endsAtMs: Long) : TimerState

    data object Finished : TimerState
}

/**
 * The countdown on the matrix. [run] has to be called from something that keeps the app alive
 * and the phone awake, see [TimerService].
 */
@Singleton
class TimerController(
    private val renderer: GlyphRenderer,
    private val lookDetector: LookDetector,
    private val phoneUse: PhoneUse,
    val nowMs: () -> Long,
) {
    @Inject
    constructor(renderer: GlyphRenderer, lookDetector: SensorLookDetector, phoneUse: ScreenPhoneUse) :
        this(renderer, lookDetector, phoneUse, SystemClock::elapsedRealtime)

    private val _state = MutableStateFlow<TimerState>(TimerState.Idle)
    val state: StateFlow<TimerState> = _state.asStateFlow()

    /** Suspends until the time is up and the user noticed; cancel it to cancel the timer. */
    suspend fun run(totalMs: Long, onTimeUp: () -> Unit) {
        val running = TimerState.Running(totalMs, nowMs() + totalMs)
        _state.value = running
        try {
            coroutineScope {
                val display = launch { showCountdown(running) }
                delay(totalMs)
                display.cancelAndJoin()
            }
            _state.value = TimerState.Finished
            onTimeUp()
            flashUntilSeen()
        } finally {
            _state.value = TimerState.Idle
        }
    }

    private suspend fun showCountdown(timer: TimerState.Running) {
        while (true) {
            val remainingMs = timer.endsAtMs - nowMs()
            if (remainingMs <= 0) return
            renderer.play(TimerGlyph.countdown(remainingMs, timer.totalMs))
            // Not playing: turned off by the user (e.g. with the tile). Keep counting in the dark.
            if (renderer.state.value !is PlaybackState.Playing) return
            renderer.awaitFree()
        }
    }

    private suspend fun flashUntilSeen() {
        // With the screen on nothing tells when the user noticed, so it is just short.
        val maxMs = if (phoneUse.isInUse) SHORT_ALARM_MS else ALARM_MS
        withTimeoutOrNull(maxMs) {
            coroutineScope {
                val alarm = launch { renderer.play(TimerGlyph.alarm()) }
                val watchers = listOf(
                    launch { lookDetector.awaitLook(); alarm.cancel() },
                    launch { phoneUse.awaitScreenOn(); alarm.cancel() },
                )
                alarm.join()
                watchers.forEach { it.cancel() }
            }
        }
    }

    companion object {
        const val ALARM_MS = 60_000L
        const val SHORT_ALARM_MS = 10_000L
    }
}
