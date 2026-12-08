package io.github.kubaidk.myglyphs.demo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DemoUiState(
    val frame: Frame? = null,
    val isPlaying: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class DemoViewModel @Inject constructor(
    private val renderer: GlyphRenderer,
) : ViewModel() {

    val uiState: StateFlow<DemoUiState> = renderer.state
        .map { it.toUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DemoUiState())

    fun play() {
        viewModelScope.launch { renderer.play(DemoAnimations.orbitingDot()) }
    }

    fun stop() = renderer.stop()

    private fun PlaybackState.toUiState(): DemoUiState = when (this) {
        PlaybackState.Idle -> DemoUiState()
        is PlaybackState.Playing -> DemoUiState(frame = frame, isPlaying = true)
        is PlaybackState.Error -> DemoUiState(error = message)
    }
}
