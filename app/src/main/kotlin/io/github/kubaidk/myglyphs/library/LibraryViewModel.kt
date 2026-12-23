package io.github.kubaidk.myglyphs.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.FavoritesRepository
import io.github.kubaidk.myglyphs.core.data.file.AnimationFile
import io.github.kubaidk.myglyphs.core.data.file.AnimationFileException
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import java.io.IOException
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

data class LibraryUiState(
    val animations: List<SavedAnimation> = emptyList(),
    val isLoading: Boolean = true,
    /** Animation currently shown on the Glyph Matrix, if it was started from the library. */
    val playingId: String? = null,
    val playbackError: String? = null,
    /** Shown on the widget and played by the Quick Settings tile. */
    val favoriteIds: Set<String> = emptySet(),
)

/** One-off events shown as a snackbar. */
sealed interface LibraryMessage {
    data class Imported(val name: String) : LibraryMessage
    data class ImportFailed(val reason: ImportError) : LibraryMessage
    data class Exported(val name: String) : LibraryMessage
    data object ExportFailed : LibraryMessage
}

enum class ImportError { NOT_AN_ANIMATION, NEWER_VERSION, UNSUPPORTED_SIZE, INVALID_CONTENT, READ_FAILED }

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: AnimationRepository,
    private val renderer: GlyphRenderer,
    private val documents: DocumentIo,
    private val favorites: FavoritesRepository,
) : ViewModel() {

    private val requestedId = MutableStateFlow<String?>(null)
    private val _messages = Channel<LibraryMessage>(Channel.BUFFERED)
    val messages: Flow<LibraryMessage> = _messages.receiveAsFlow()

    private val _shareUris = Channel<String>(Channel.BUFFERED)

    /** Files ready to be handed to the system share sheet. */
    val shareUris: Flow<String> = _shareUris.receiveAsFlow()

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeAll(),
        requestedId,
        renderer.state,
        favorites.observe(),
    ) { animations, requested, playback, favoriteIds ->
        LibraryUiState(
            animations = animations,
            isLoading = false,
            playingId = requested.takeIf { playback is PlaybackState.Playing },
            playbackError = (playback as? PlaybackState.Error)?.message,
            favoriteIds = favoriteIds.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    /** Plays [animation] on the matrix, or stops it if it is the one playing. */
    fun togglePlay(animation: SavedAnimation) {
        if (uiState.value.playingId == animation.id) {
            renderer.stop()
        } else {
            requestedId.value = animation.id
            viewModelScope.launch {
                try {
                    renderer.play(animation.animation)
                } finally {
                    // Ended, stopped or replaced (also by another screen): no longer ours.
                    requestedId.compareAndSet(animation.id, null)
                }
            }
        }
    }

    fun rename(id: String, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.rename(id, name.take(SavedAnimation.MAX_NAME_LENGTH)) }
    }

    fun setFavorite(id: String, favorite: Boolean) {
        viewModelScope.launch { favorites.setFavorite(id, favorite) }
    }

    fun delete(id: String) {
        if (uiState.value.playingId == id) renderer.stop()
        viewModelScope.launch {
            repository.delete(id)
            favorites.setFavorite(id, false)
        }
    }

    fun import(uri: String) {
        viewModelScope.launch {
            val message = try {
                val imported = AnimationFile.import(documents.readText(uri))
                repository.add(imported.name, imported.animation)
                LibraryMessage.Imported(imported.name)
            } catch (e: AnimationFileException) {
                LibraryMessage.ImportFailed(e.toImportError())
            } catch (e: IOException) {
                LibraryMessage.ImportFailed(ImportError.READ_FAILED)
            } catch (e: SecurityException) {
                // A file shared by another app without the permission to read it.
                LibraryMessage.ImportFailed(ImportError.READ_FAILED)
            }
            _messages.send(message)
        }
    }

    fun export(id: String, uri: String) {
        viewModelScope.launch {
            val animation = repository.get(id)
            val message = try {
                checkNotNull(animation)
                documents.writeText(uri, AnimationFile.export(animation))
                LibraryMessage.Exported(animation.name)
            } catch (e: IOException) {
                LibraryMessage.ExportFailed
            } catch (e: IllegalStateException) {
                LibraryMessage.ExportFailed
            }
            _messages.send(message)
        }
    }

    fun share(animation: SavedAnimation) {
        viewModelScope.launch {
            try {
                val name = AnimationFile.suggestedFileName(animation.name)
                _shareUris.send(documents.createShareable(name, AnimationFile.export(animation)))
            } catch (e: IOException) {
                _messages.send(LibraryMessage.ExportFailed)
            }
        }
    }

    private fun AnimationFileException.toImportError() = when (this) {
        is AnimationFileException.NotAnAnimationFile -> ImportError.NOT_AN_ANIMATION
        is AnimationFileException.NewerVersion -> ImportError.NEWER_VERSION
        is AnimationFileException.UnsupportedSize -> ImportError.UNSUPPORTED_SIZE
        is AnimationFileException.InvalidContent -> ImportError.INVALID_CONTENT
    }
}
