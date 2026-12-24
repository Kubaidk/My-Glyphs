package io.github.kubaidk.myglyphs.music

import io.github.kubaidk.myglyphs.core.data.AudioLevels
import io.github.kubaidk.myglyphs.core.data.MusicGlyph
import io.github.kubaidk.myglyphs.core.data.MusicStyle
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.tools.awaitFree
import io.github.kubaidk.myglyphs.volume.MediaVolume
import io.github.kubaidk.myglyphs.volume.VolumePictures
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

enum class MusicState {
    OFF,

    /** Turned on, but no music plays or the matrix is not visible. */
    WAITING,
    SHOWING,
    NO_NOTIFICATION_ACCESS,
    FAILED,
    ;

    val isOn: Boolean get() = this == WAITING || this == SHOWING
}

/** Music on the matrix. [run] needs [MusicService], which lets it work in the background. */
@Singleton
class MusicController @Inject constructor(
    private val renderer: GlyphRenderer,
    private val capture: AudioCapture.Factory,
    private val volume: MediaVolume,
    private val volumePictures: VolumePictures,
    private val condition: MusicCondition,
) {
    private val _state = MutableStateFlow(MusicState.OFF)
    val state: StateFlow<MusicState> = _state.asStateFlow()

    val style = MutableStateFlow(MusicStyle.BARS)

    /** Shows music whenever the condition is met; suspends until cancelled or it fails. */
    suspend fun run(onFailure: (RuntimeException) -> Unit = {}) {
        var end = MusicState.OFF
        _state.value = MusicState.WAITING
        try {
            condition.observe().collectLatest { isMet ->
                _state.value = MusicState.WAITING
                // The audio is open only while needed, for the battery and for privacy.
                if (isMet) capture.open().use { show(it) }
                _state.value = MusicState.WAITING
            }
        } catch (e: CancellationException) {
            throw e // a RuntimeException too, but only means that the user turned it off
        } catch (e: SecurityException) {
            end = MusicState.NO_NOTIFICATION_ACCESS
            onFailure(e)
        } catch (e: RuntimeException) {
            end = MusicState.FAILED
            onFailure(e)
        } finally {
            _state.value = end
        }
    }

    /** Returns when stopped elsewhere, e.g. with the tile: dark until the condition is met anew. */
    private suspend fun show(audio: AudioCapture) {
        val levels = AudioLevels(audio.samplingRateHz, audio.size)
        val fft = ByteArray(audio.size)
        val volumeChange = VolumeChange(volume)
        while (true) {
            // Notifications go first, whether they were here before or came in between.
            if (renderer.state.value is PlaybackState.Playing) renderer.awaitFree()
            _state.value = MusicState.SHOWING
            renderer.playLive {
                audio.read(fft)
                val music = MusicGlyph.pixels(style.value, levels.update(fft))
                Frame(volumeChange.percentToShow()?.let(volumePictures::pixels) ?: music, FRAME_MS)
            }
            when (val playback = renderer.state.value) {
                is PlaybackState.Playing -> Unit
                is PlaybackState.Error -> error(playback.message)
                PlaybackState.Idle -> return
            }
        }
    }

    companion object {
        const val FRAME_MS = 50L
    }
}

/** Which volume to show instead of the music, if it has just changed. Asked once per frame. */
private class VolumeChange(private val volume: MediaVolume) {
    private var percent = volume.percent()
    private var frame = 0
    private var shownUntil = 0

    fun percentToShow(): Int? {
        if (++frame % CHECK_EVERY == 0) {
            val current = volume.percent()
            if (current != percent) shownUntil = frame + SHOWN_FRAMES
            percent = current
        }
        return percent.takeIf { frame < shownUntil }
    }

    private companion object {
        const val CHECK_EVERY = 3 // asking the system 20 times a second would be a waste
        const val SHOWN_FRAMES = 40 // 2 s
    }
}
