package io.github.kubaidk.myglyphs.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.TimerGlyph
import io.github.kubaidk.myglyphs.core.model.Frame
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * @param chosenSeconds length of the next timer
 * @param remainingSeconds null while no timer runs, 0 when the time is up
 */
data class ToolsUiState(
    val chosenSeconds: Int = DEFAULT_SECONDS,
    val remainingSeconds: Int? = null,
    val preview: Frame = preview(DEFAULT_SECONDS * 1_000L, DEFAULT_SECONDS * 1_000L),
) {
    companion object {
        const val DEFAULT_SECONDS = 5 * 60

        fun preview(remainingMs: Long, totalMs: Long) = Frame(TimerGlyph.pixels(remainingMs, totalMs), 1_000)
    }
}

@HiltViewModel
class ToolsViewModel @Inject constructor(
    private val controller: TimerController,
    private val launcher: TimerLauncher,
) : ViewModel() {

    private val chosenSeconds = MutableStateFlow(ToolsUiState.DEFAULT_SECONDS)

    /** Remaining and total time, or null without a timer. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val progress = controller.state.flatMapLatest { state ->
        flow<Pair<Long, Long>?> {
            when (state) {
                TimerState.Idle -> emit(null)
                TimerState.Finished -> emit(0L to 1L)
                is TimerState.Running -> while (true) {
                    emit((state.endsAtMs - controller.nowMs()).coerceAtLeast(0) to state.totalMs)
                    delay(REFRESH_MS)
                }
            }
        }
    }

    val uiState: StateFlow<ToolsUiState> = combine(chosenSeconds, progress) { chosen, running ->
        val chosenMs = chosen * 1_000L
        val (left, total) = running ?: (chosenMs to chosenMs)
        ToolsUiState(
            chosenSeconds = chosen,
            remainingSeconds = running?.let { ((left + 999) / 1000).toInt() },
            preview = ToolsUiState.preview(left, total),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ToolsUiState())

    fun setSeconds(value: Int) {
        chosenSeconds.value = value.coerceIn(TimerGlyph.MIN_SECONDS, TimerGlyph.MAX_SECONDS)
    }

    fun start() = launcher.start(chosenSeconds.value)

    fun cancel() = launcher.cancel()

    private companion object {
        const val REFRESH_MS = 250L
    }
}
