package io.github.kubaidk.myglyphs.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AudioLevels
import io.github.kubaidk.myglyphs.core.data.MusicGlyph
import io.github.kubaidk.myglyphs.core.data.MusicStyle
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.rules.AppCatalog
import io.github.kubaidk.myglyphs.rules.AppEntry
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MusicUiState(
    val state: MusicState = MusicState.OFF,
    val style: MusicStyle = MusicStyle.BARS,
    /** All installed apps, null while loading. */
    val apps: List<AppEntry>? = null,
    val chosenApps: Set<String> = emptySet(),
) {
    /** The matrix only shows music face down, so the screen always shows a sample. */
    val sample: Frame
        get() {
            val levels = FloatArray(AudioLevels.BANDS) { floatArrayOf(.7f, 1f, .6f, .85f, .5f, .75f, .4f, .65f)[it % 8] }
            return Frame(MusicGlyph.pixels(style, levels), 1_000)
        }

    val chosenLabels: List<String> get() = apps.orEmpty().filter { it.packageName in chosenApps }.map { it.label }
}

@HiltViewModel
class MusicViewModel @Inject constructor(
    private val controller: MusicController,
    private val launcher: MusicLauncher,
    private val musicApps: MusicApps,
    catalog: AppCatalog,
) : ViewModel() {

    private val installed = flow<List<AppEntry>?> {
        emit(null)
        emit(catalog.launcherApps())
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<MusicUiState> =
        combine(controller.state, controller.style, installed, musicApps.chosen(), ::MusicUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MusicUiState())

    fun setStyle(style: MusicStyle) {
        controller.style.value = style
    }

    fun setAppChosen(packageName: String, isChosen: Boolean) {
        viewModelScope.launch { musicApps.setChosen(packageName, isChosen) }
    }

    fun start() = launcher.start()

    fun stop() = launcher.stop()
}
