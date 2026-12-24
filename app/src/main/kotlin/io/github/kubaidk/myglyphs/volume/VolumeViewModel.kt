package io.github.kubaidk.myglyphs.volume

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.data.VolumeGlyph
import io.github.kubaidk.myglyphs.core.data.VolumeStyle
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VolumeUiState(
    val enabled: Boolean = false,
    val style: VolumeStyle = VolumeStyle.NUMBER,
    val animationId: String? = null,
    val library: List<SavedAnimation> = emptyList(),
    /** The phone's own indicator is on too. */
    val systemIsOn: Boolean = false,
)

@HiltViewModel
class VolumeViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val animations: AnimationRepository,
    private val system: SystemVolumeIndicator,
) : ViewModel() {

    private val systemIsOn = MutableStateFlow(false)
    private val _openEditor = Channel<String>(Channel.BUFFERED)

    /** Ids of animations to open in the editor. */
    val openEditor: Flow<String> = _openEditor.receiveAsFlow()

    val uiState: StateFlow<VolumeUiState> =
        combine(settings.observe(), animations.observeAll(), systemIsOn) { settings, library, systemIsOn ->
            VolumeUiState(
                settings.volumeIndicator, settings.volumeStyle, settings.volumeAnimationId, library, systemIsOn,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VolumeUiState())

    /** The user may come back from the phone settings. */
    fun refresh() {
        systemIsOn.value = system.isOn()
    }

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setVolumeIndicator(enabled) }
    }

    fun setStyle(style: VolumeStyle) {
        viewModelScope.launch { settings.setVolumeLook(style, animationId = null) }
    }

    fun setAnimation(id: String) {
        viewModelScope.launch { settings.setVolumeLook(VolumeStyle.CUSTOM, id) }
    }

    /** Copies a built-in look into the library, so that the user does not start from nothing. */
    fun makeOwn(name: String) {
        viewModelScope.launch {
            val template = uiState.value.style.takeIf { it != VolumeStyle.CUSTOM } ?: VolumeStyle.FILL
            val own = animations.add(name, VolumeGlyph.animation(template))
            settings.setVolumeLook(VolumeStyle.CUSTOM, own.id)
            _openEditor.send(own.id)
        }
    }
}
