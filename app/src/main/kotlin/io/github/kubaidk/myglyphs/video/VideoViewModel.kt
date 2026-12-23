package io.github.kubaidk.myglyphs.video

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.core.video.ClipConverter
import io.github.kubaidk.myglyphs.core.video.ConversionSettings
import io.github.kubaidk.myglyphs.core.video.GrayImage
import io.github.kubaidk.myglyphs.core.video.Sampling
import io.github.kubaidk.myglyphs.core.video.VideoFrameSource
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class VideoStatus { LOADING, EXTRACTING, READY, CANCELLED, ERROR }

data class VideoUiState(
    val status: VideoStatus = VideoStatus.LOADING,
    val durationMs: Long = 0,
    val startMs: Long = 0,
    val endMs: Long = 0,
    val fps: Int = DEFAULT_FPS,
    /** GIFs keep the length of their frames; [fps] is not used then. */
    val hasOwnTiming: Boolean = false,
    /** 0..1 while extracting. */
    val progress: Float = 0f,
    val settings: ConversionSettings = ConversionSettings.AUTO,
    /** A source frame (middle of the clip) for choosing the crop. */
    val source: GrayImage? = null,
    val result: Animation? = null,
    val name: String = "",
    val isPlayingOnMatrix: Boolean = false,
    val playbackError: String? = null,
) {
    val canSave: Boolean get() = status == VideoStatus.READY && result != null && name.isNotBlank()

    companion object {
        const val DEFAULT_FPS = 10
    }
}

sealed interface VideoEvent {
    data object Saved : VideoEvent
}

/**
 * Two stages: extracting frames from the video is slow, so it only runs when the clip (trim,
 * fps) changes; converting them to the matrix is fast and re-runs on every settings change,
 * which gives a live preview while dragging sliders.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VideoViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val source: VideoFrameSource,
    private val repository: AnimationRepository,
    private val renderer: GlyphRenderer,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val uri: String = checkNotNull(savedStateHandle[ARG_URI]) { "video uri missing" }

    private val _uiState = MutableStateFlow(VideoUiState())
    val uiState: StateFlow<VideoUiState> = combine(_uiState, renderer.state) { state, playback ->
        state.copy(playbackError = (playback as? PlaybackState.Error)?.message)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), _uiState.value)

    private val _events = Channel<VideoEvent>(Channel.BUFFERED)
    val events: Flow<VideoEvent> = _events.receiveAsFlow()

    private class Extracted(val images: List<GrayImage>, val durationsMs: List<Long>)

    private val extracted = MutableStateFlow<Extracted?>(null)
    private var ownDurationsMs: List<Long>? = null
    private var extractJob: Job? = null
    private var playRequest = 0L

    init {
        viewModelScope.launch {
            combine(extracted, _uiState.map { it.settings }.distinctUntilChanged()) { clip, settings ->
                clip to settings
            }.mapLatest { (clip, settings) ->
                clip?.let { convert(it, settings) }
            }.flowOn(Dispatchers.Default).collect { result ->
                if (_uiState.value.isPlayingOnMatrix) stopMatrix()
                _uiState.update { it.copy(result = result) }
            }
        }
        viewModelScope.launch {
            try {
                val info = source.info(uri)
                // Read before the first extraction, so the video is not extracted twice.
                val fps = settings.observe().first().defaultVideoFps
                    .takeIf { it in Sampling.FPS_OPTIONS } ?: VideoUiState.DEFAULT_FPS
                ownDurationsMs = info.frameDurationsMs
                val hasOwnTiming = info.frameDurationsMs != null
                // A GIF is usually a finished loop, so it is taken whole if possible.
                val clipMs = if (hasOwnTiming) Sampling.MAX_CLIP_MS else DEFAULT_CLIP_MS
                _uiState.update {
                    it.copy(
                        durationMs = info.durationMs,
                        endMs = minOf(info.durationMs, clipMs),
                        fps = fps,
                        hasOwnTiming = hasOwnTiming,
                    )
                }
                extract()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // VideoReadException, or anything unexpected from the platform decoder.
                _uiState.update { it.copy(status = VideoStatus.ERROR) }
            }
        }
    }

    private fun convert(clip: Extracted, settings: ConversionSettings): Animation {
        val frames = ClipConverter.convert(clip.images.take(Animation.MAX_FRAMES), clip.durationsMs, settings)
        return Animation(frames, loop = true)
    }

    // --- Clip ------------------------------------------------------------------------------

    /**
     * Moves the trim range (while dragging). The clip is limited to [Sampling.MAX_CLIP_MS]:
     * moving one end too far drags the other one along.
     */
    fun setTrim(startMs: Long, endMs: Long) {
        _uiState.update { state ->
            val duration = state.durationMs
            var start = startMs.coerceIn(0, duration)
            var end = endMs.coerceIn(0, duration)
            if (end < start) end = start.also { start = end }
            if (end - start > Sampling.MAX_CLIP_MS) {
                if (start != state.startMs) end = start + Sampling.MAX_CLIP_MS else start = end - Sampling.MAX_CLIP_MS
            }
            state.copy(startMs = start, endMs = end)
        }
    }

    /** Re-extracts after the trim slider is released. */
    fun applyTrim() = extract()

    fun setFps(fps: Int) {
        if (fps == _uiState.value.fps || fps !in Sampling.FPS_OPTIONS) return
        _uiState.update { it.copy(fps = fps) }
        extract()
    }

    fun extract() {
        val state = _uiState.value
        if (state.durationMs <= 0) return
        extractJob?.cancel()
        val endMs = maxOf(state.endMs, state.startMs + 1)
        val samples = ownDurationsMs?.let { Sampling.ownFrames(it, state.startMs, endMs) }
            ?: Sampling.atFps(state.startMs, endMs, state.fps)
        _uiState.update { it.copy(status = VideoStatus.EXTRACTING, progress = 0f) }
        extractJob = viewModelScope.launch {
            try {
                val images = source.extract(uri, samples.map { it.timeUs }) { done, total ->
                    _uiState.update { it.copy(progress = done.toFloat() / total) }
                }
                // Only for the first clip: later the crop may already be set by hand.
                if (extracted.value == null) frameSubject(images)
                extracted.value = Extracted(images, samples.map { it.durationMs })
                _uiState.update {
                    it.copy(status = VideoStatus.READY, source = images[images.size / 2], progress = 1f)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(status = VideoStatus.ERROR) }
            }
        }
    }

    fun cancelExtraction() {
        extractJob?.cancel()
        extractJob = null
        // Keep showing the previous clip if there is one.
        val status = if (extracted.value != null) VideoStatus.READY else VideoStatus.CANCELLED
        _uiState.update { it.copy(status = status) }
    }

    // --- Conversion settings -------------------------------------------------------------

    /** Moves and zooms the crop to the subject of the clip. */
    fun frameSubject() {
        val images = extracted.value?.images ?: return
        viewModelScope.launch { frameSubject(images) }
    }

    private suspend fun frameSubject(images: List<GrayImage>) {
        val framed = withContext(Dispatchers.Default) { ClipConverter.frameSubject(images, ConversionSettings()) }
        updateSettings { it.copy(centerX = framed.centerX, centerY = framed.centerY, zoom = framed.zoom) }
    }

    fun updateSettings(transform: (ConversionSettings) -> ConversionSettings) =
        _uiState.update { it.copy(settings = transform(it.settings)) }

    fun setName(name: String) = _uiState.update { it.copy(name = name.take(SavedAnimation.MAX_NAME_LENGTH)) }

    // --- Matrix and saving ----------------------------------------------------------------

    fun toggleMatrix() {
        if (_uiState.value.isPlayingOnMatrix) {
            stopMatrix()
            return
        }
        val animation = _uiState.value.result ?: return
        val request = ++playRequest
        _uiState.update { it.copy(isPlayingOnMatrix = true) }
        viewModelScope.launch {
            renderer.play(animation)
            if (request == playRequest) _uiState.update { it.copy(isPlayingOnMatrix = false) }
        }
    }

    private fun stopMatrix() {
        ++playRequest
        renderer.stop()
        _uiState.update { it.copy(isPlayingOnMatrix = false) }
    }

    fun save() {
        val state = _uiState.value
        val animation = state.result
        if (!state.canSave || animation == null) return
        viewModelScope.launch {
            repository.add(state.name, animation)
            _events.send(VideoEvent.Saved)
        }
    }

    override fun onCleared() {
        if (_uiState.value.isPlayingOnMatrix) renderer.stop()
    }

    companion object {
        /** Navigation argument: content uri of the picked video or GIF. */
        const val ARG_URI = "uri"
        const val DEFAULT_CLIP_MS = 5_000L
    }
}
