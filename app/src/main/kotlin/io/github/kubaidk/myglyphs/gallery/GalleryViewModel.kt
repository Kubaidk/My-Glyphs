package io.github.kubaidk.myglyphs.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.CatalogGlyph
import io.github.kubaidk.myglyphs.core.data.GlyphCatalog
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** @param isAdded the library has an animation with the same content, whatever its name */
data class GalleryItem(val glyph: CatalogGlyph, val isAdded: Boolean, val isPlaying: Boolean)

data class GalleryUiState(val items: List<GalleryItem> = emptyList(), val playbackError: String? = null)

@HiltViewModel
class GalleryViewModel @Inject constructor(
    private val repository: AnimationRepository,
    private val renderer: GlyphRenderer,
) : ViewModel() {

    private val requestedId = MutableStateFlow<String?>(null)
    private val adding = Mutex()

    val uiState: StateFlow<GalleryUiState> = combine(
        repository.observeAll(),
        requestedId,
        renderer.state,
    ) { library, requested, playback ->
        val owned = library.mapTo(HashSet()) { it.animation }
        GalleryUiState(
            items = GlyphCatalog.all.map { glyph ->
                GalleryItem(
                    glyph = glyph,
                    isAdded = glyph.animation in owned,
                    isPlaying = playback is PlaybackState.Playing && requested == glyph.id,
                )
            },
            playbackError = (playback as? PlaybackState.Error)?.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GalleryUiState())

    fun add(glyph: CatalogGlyph) {
        viewModelScope.launch {
            // One at a time, so a double tap finds the first copy already saved.
            adding.withLock {
                val owned = repository.observeAll().first().any { it.animation == glyph.animation }
                if (!owned) repository.add(glyph.name, glyph.animation)
            }
        }
    }

    /** Plays [glyph] on the matrix, or stops it if it is the one playing. */
    fun togglePlay(glyph: CatalogGlyph) {
        if (requestedId.value == glyph.id) {
            renderer.stop()
            return
        }
        requestedId.value = glyph.id
        viewModelScope.launch {
            try {
                renderer.play(glyph.animation)
            } finally {
                // Ended, stopped or replaced: no longer ours.
                requestedId.compareAndSet(glyph.id, null)
            }
        }
    }

    override fun onCleared() {
        if (requestedId.value != null) renderer.stop()
    }
}
