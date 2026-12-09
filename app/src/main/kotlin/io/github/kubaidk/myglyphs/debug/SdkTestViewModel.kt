package io.github.kubaidk.myglyphs.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.glyph.api.RenderStats
import io.github.kubaidk.myglyphs.glyph.api.RendererDiagnostics
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SdkTestUiState(
    val pattern: TestPattern = TestPattern.ORBIT,
    val fps: TestFps = TestFps.FPS_10,
    val renderModes: List<String> = emptyList(),
    val renderMode: String? = null,
    val frame: Frame? = null,
    val isPlaying: Boolean = false,
    val error: String? = null,
    val stats: RenderStats = RenderStats(),
    val diagnostics: String? = null,
)

/** Phase 1 SDK test screen: play test patterns, switch render modes, read measurements. */
@HiltViewModel
class SdkTestViewModel @Inject constructor(
    private val renderer: GlyphRenderer,
) : ViewModel() {

    private val diagnosticsHooks = renderer as? RendererDiagnostics

    private val selection = MutableStateFlow(TestPattern.ORBIT to TestFps.FPS_10)
    private val diagnosticsText = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SdkTestUiState> = combine(
        selection,
        renderer.state,
        diagnosticsHooks?.stats ?: flowOf(RenderStats()),
        diagnosticsHooks?.renderMode ?: flowOf(null),
        diagnosticsText,
    ) { (pattern, fps), playback, stats, mode, diagnostics ->
        SdkTestUiState(
            pattern = pattern,
            fps = fps,
            renderModes = diagnosticsHooks?.renderModes.orEmpty(),
            renderMode = mode,
            frame = (playback as? PlaybackState.Playing)?.frame,
            isPlaying = playback is PlaybackState.Playing,
            error = (playback as? PlaybackState.Error)?.message,
            stats = stats,
            diagnostics = diagnostics,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SdkTestUiState())

    fun selectPattern(pattern: TestPattern) = updateSelection(pattern, selection.value.second)

    fun selectFps(fps: TestFps) = updateSelection(selection.value.first, fps)

    fun selectRenderMode(mode: String) {
        diagnosticsHooks?.selectRenderMode(mode)
    }

    fun play() {
        val (pattern, fps) = selection.value
        viewModelScope.launch { renderer.play(pattern.build(fps)) }
    }

    fun stop() = renderer.stop()

    fun runDiagnostics() {
        val hooks = diagnosticsHooks ?: return
        viewModelScope.launch { diagnosticsText.value = hooks.diagnostics() }
    }

    /** Changing what is shown while playing restarts playback with the new choice. */
    private fun updateSelection(pattern: TestPattern, fps: TestFps) {
        selection.value = pattern to fps
        if (renderer.state.value is PlaybackState.Playing) play()
    }
}
