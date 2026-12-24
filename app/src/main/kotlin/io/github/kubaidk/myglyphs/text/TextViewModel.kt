package io.github.kubaidk.myglyphs.text

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.ScrollingText
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TextUiState(
    val text: String = "",
    val speed: Int = DEFAULT_SPEED,
    /** Null while there is nothing to show. */
    val animation: Animation? = null,
    /** Some characters, e.g. emoji, are left out. */
    val hasUnsupported: Boolean = false,
    val isPlaying: Boolean = false,
    val isSaving: Boolean = false,
) {
    companion object {
        const val MIN_SPEED = 1
        const val MAX_SPEED = 10
        const val DEFAULT_SPEED = 6

        /** How long the text stays on one column: 150 ms at the slowest, 42 ms at the fastest. */
        fun columnMs(speed: Int): Long = 150L - (speed - MIN_SPEED) * 12
    }
}

@HiltViewModel
class TextViewModel @Inject constructor(
    private val repository: AnimationRepository,
    private val renderer: GlyphRenderer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TextUiState())
    val uiState: StateFlow<TextUiState> = _uiState.asStateFlow()

    /** Sent once the animation is in the library. */
    private val _saved = Channel<Unit>(Channel.BUFFERED)
    val saved: Flow<Unit> = _saved.receiveAsFlow()

    private var playJob: Job? = null

    fun setText(text: String) = change(text.replace('\n', ' ').take(ScrollingText.MAX_LENGTH), _uiState.value.speed)

    fun setSpeed(speed: Int) =
        change(_uiState.value.text, speed.coerceIn(TextUiState.MIN_SPEED, TextUiState.MAX_SPEED))

    // Synchronous (a few hundred small frames), so the text field never sees an older text.
    private fun change(text: String, speed: Int) {
        _uiState.update {
            it.copy(
                text = text,
                speed = speed,
                animation = ScrollingText.animation(text, TextUiState.columnMs(speed)),
                hasUnsupported = ScrollingText.hasUnsupported(text),
            )
        }
        playJob?.cancel() // it would keep showing the old text
    }

    fun togglePlay() {
        val previous = playJob
        if (previous?.isActive == true) {
            previous.cancel()
            return
        }
        val animation = _uiState.value.animation ?: return
        playJob = viewModelScope.launch {
            previous?.join()
            _uiState.update { it.copy(isPlaying = true) }
            try {
                renderer.play(animation)
            } finally {
                _uiState.update { it.copy(isPlaying = false) }
            }
        }
    }

    fun save() {
        val state = _uiState.value
        val animation = state.animation ?: return
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.add(state.text.trim().take(SavedAnimation.MAX_NAME_LENGTH), animation)
            _saved.send(Unit)
        }
    }
}
