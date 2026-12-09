package io.github.kubaidk.myglyphs.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Brightness levels offered by the editor, brightest first. [ERASE] is the eraser. */
val BRIGHTNESS_LEVELS = listOf(255, 170, 85, 35)

data class EditorUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val isNew: Boolean = true,
    val name: String = "",
    val content: EditorContent = EditorContent.blank(),
    val selected: Int = 0,
    val brightness: Int = BRIGHTNESS_LEVELS.first(),
    val onionSkin: Boolean = true,
    val livePreview: Boolean = true,
    val isPlayingAnimation: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val canAddFrame: Boolean = true,
    val canDeleteFrame: Boolean = false,
    /** Changes since the last save (or since opening). */
    val isDirty: Boolean = false,
    val playbackError: String? = null,
) {
    val selectedFrame: Frame get() = content.frames[selected]

    /** Frame shown faintly under the selected one (onion skin), if any. */
    val onionFrame: Frame? get() = if (onionSkin) content.frames.getOrNull(selected - 1) else null

    val canSave: Boolean get() = !isLoading && !notFound && name.isNotBlank() && (isDirty || isNew)
}

sealed interface EditorEvent {
    data object Saved : EditorEvent
}

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: AnimationRepository,
    private val renderer: GlyphRenderer,
) : ViewModel() {

    private var animationId: String? = savedStateHandle[ARG_ID]
    private var session = EditorSession(EditorContent.blank())
    private var savedName = ""
    private var savedContent = session.content

    private val _uiState = MutableStateFlow(EditorUiState(isNew = animationId == null))
    val uiState: StateFlow<EditorUiState> = combine(_uiState, renderer.state) { state, playback ->
        state.copy(playbackError = (playback as? PlaybackState.Error)?.message)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), _uiState.value)

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events: Flow<EditorEvent> = _events.receiveAsFlow()

    /** What the editor last sent to the matrix, so unchanged frames are not sent again. */
    private var liveFrameOnMatrix: Frame? = null

    /** Identifies the latest matrix request; a finished animation only counts if still current. */
    private var matrixRequest = 0L

    init {
        val id = animationId
        if (id == null) {
            publish(isLoading = false)
        } else {
            viewModelScope.launch {
                val saved = repository.get(id)
                if (saved == null) {
                    _uiState.update { it.copy(isLoading = false, notFound = true) }
                } else {
                    load(saved)
                }
            }
        }
    }

    private fun load(saved: SavedAnimation) {
        session = EditorSession(EditorContent.from(saved.animation))
        savedName = saved.name
        savedContent = session.content
        _uiState.update { it.copy(name = saved.name) }
        publish(isLoading = false)
    }

    // --- Drawing (cell coordinates come from the canvas) -------------------------------------

    fun startStroke(x: Int, y: Int) = edit { session.startStroke(x, y, _uiState.value.brightness) }
    fun continueStroke(x: Int, y: Int) = edit { session.continueStroke(x, y) }
    fun endStroke() = edit { session.endStroke() }

    fun selectBrightness(brightness: Int) = _uiState.update { it.copy(brightness = brightness) }
    fun clearFrame() = edit { session.clearFrame() }
    fun fillFrame() = edit { session.fillFrame(_uiState.value.brightness.coerceAtLeast(1)) }

    // --- Timeline ----------------------------------------------------------------------------

    fun selectFrame(index: Int) = edit { session.select(index) }
    fun addFrame() = edit { session.addFrame() }
    fun duplicateFrame() = edit { session.duplicateFrame() }
    fun deleteFrame() = edit { session.deleteFrame() }
    fun moveFrame(offset: Int) = edit { session.moveFrame(offset) }

    /** Ignores text that is not a valid duration; the screen shows the error itself. */
    fun setDuration(text: String, allFrames: Boolean = false) {
        val ms = parseDurationMs(text) ?: return
        edit { session.setDuration(ms, allFrames) }
    }

    fun setLoop(loop: Boolean) = edit { session.setLoop(loop) }
    fun undo() = edit { session.undo() }
    fun redo() = edit { session.redo() }

    fun setName(name: String) {
        _uiState.update { it.copy(name = name.take(SavedAnimation.MAX_NAME_LENGTH)) }
        publish()
    }

    fun setOnionSkin(enabled: Boolean) = _uiState.update { it.copy(onionSkin = enabled) }

    // --- Matrix ------------------------------------------------------------------------------

    fun setLivePreview(enabled: Boolean) {
        _uiState.update { it.copy(livePreview = enabled) }
        updateMatrix()
    }

    /** Plays the whole animation on the matrix, or stops it. */
    fun togglePlayAnimation() {
        if (_uiState.value.isPlayingAnimation) {
            stopAnimationPlayback()
            updateMatrix()
            return
        }
        _uiState.update { it.copy(isPlayingAnimation = true) }
        liveFrameOnMatrix = null
        val request = ++matrixRequest
        val animation = session.content.toAnimation()
        viewModelScope.launch {
            renderer.play(animation)
            // Ended by itself (not replaced by a newer request): back to the live frame.
            if (request == matrixRequest) {
                _uiState.update { it.copy(isPlayingAnimation = false) }
                updateMatrix()
            }
        }
    }

    /** Ends whole-animation playback; with live preview off the matrix is turned off. */
    private fun stopAnimationPlayback() {
        _uiState.update { it.copy(isPlayingAnimation = false) }
        ++matrixRequest
        if (!_uiState.value.livePreview) renderer.stop()
    }

    /** Shows the selected frame on the matrix while live preview is on. */
    private fun updateMatrix() {
        val state = _uiState.value
        if (state.isPlayingAnimation || state.isLoading) return
        if (state.livePreview) {
            val frame = session.selectedFrame
            if (frame == liveFrameOnMatrix) return
            liveFrameOnMatrix = frame
            ++matrixRequest
            // A long frame that loops: re-sent every few seconds in case something else
            // (e.g. the Glyph Toy carousel) took over the matrix in between.
            val live = Animation(listOf(Frame(frame.toIntArray(), LIVE_RESEND_MS)), loop = true)
            viewModelScope.launch { renderer.play(live) }
        } else if (liveFrameOnMatrix != null) {
            liveFrameOnMatrix = null
            ++matrixRequest
            renderer.stop()
        }
    }

    // --- Saving ------------------------------------------------------------------------------

    fun save() {
        if (!_uiState.value.canSave) return
        val name = _uiState.value.name.trim()
        val content = session.content
        viewModelScope.launch {
            val animation = content.toAnimation()
            val saved = animationId?.let { repository.update(it, name, animation) }
                ?: repository.add(name, animation) // new, or deleted in the meantime
            animationId = saved.id
            savedStateHandle[ARG_ID] = saved.id
            savedName = saved.name
            savedContent = content
            _uiState.update { it.copy(isNew = false, name = saved.name) }
            publish()
            _events.send(EditorEvent.Saved)
        }
    }

    override fun onCleared() {
        // Leaving the editor turns the matrix off (cancelling viewModelScope would too).
        if (liveFrameOnMatrix != null || _uiState.value.isPlayingAnimation) renderer.stop()
    }

    private inline fun edit(action: () -> Unit) {
        if (_uiState.value.isLoading || _uiState.value.notFound) return
        action()
        if (_uiState.value.isPlayingAnimation) stopAnimationPlayback()
        publish()
    }

    private fun publish(isLoading: Boolean = _uiState.value.isLoading) {
        _uiState.update {
            it.copy(
                isLoading = isLoading,
                content = session.content,
                selected = session.selected,
                canUndo = session.canUndo,
                canRedo = session.canRedo,
                canAddFrame = session.canAddFrame,
                canDeleteFrame = session.canDeleteFrame,
                isDirty = session.content != savedContent || it.name.trim() != savedName,
            )
        }
        updateMatrix()
    }

    companion object {
        /** Navigation argument: id of the animation to edit, absent for a new one. */
        const val ARG_ID = "id"
        private const val LIVE_RESEND_MS = 3_000L
    }
}
