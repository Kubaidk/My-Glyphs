package io.github.kubaidk.myglyphs.quick

import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.FavoritesRepository
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.di.ApplicationScope
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Playback for the widget and the Quick Settings tile. Both only live for a moment, while
 * [GlyphRenderer.play] suspends for the whole animation, and cancelling it turns the matrix
 * off. So playback runs in the app-wide [scope] instead of the caller's.
 */
@Singleton
class QuickPlayer @Inject constructor(
    private val animations: AnimationRepository,
    private val favorites: FavoritesRepository,
    private val renderer: GlyphRenderer,
    @param:ApplicationScope private val scope: CoroutineScope,
) {

    private val _playingId = MutableStateFlow<String?>(null)

    /** Animation started here that is still on the matrix; the widget highlights it. */
    val playingId: StateFlow<String?> = _playingId.asStateFlow()

    /** Favourite animations that still exist, in favourite order. */
    fun observeFavorites(): Flow<List<SavedAnimation>> =
        combine(favorites.observe(), animations.observeAll()) { ids, all ->
            val byId = all.associateBy { it.id }
            ids.mapNotNull { byId[it] }
        }

    /** The animation the tile plays, or null if there is no favourite. */
    suspend fun firstFavorite(): SavedAnimation? = observeFavorites().first().firstOrNull()

    /**
     * Plays [animationId] as saved, so a looping animation keeps going until [stop] or another
     * playback replaces it. A deleted animation (e.g. still on a widget) is skipped. Playback
     * errors end up in renderer.state; the scope's SupervisorJob keeps them from affecting
     * other playbacks.
     */
    fun play(animationId: String) {
        scope.launch {
            val saved = animations.get(animationId) ?: return@launch
            _playingId.value = animationId
            try {
                renderer.play(saved.animation)
            } finally {
                // Ended, stopped or replaced (also from the app): no longer ours.
                _playingId.compareAndSet(animationId, null)
            }
        }
    }

    /** Widget item: stops [animationId] if it is the one playing, otherwise plays it. */
    fun toggle(animationId: String) {
        if (_playingId.value == animationId && renderer.state.value is PlaybackState.Playing) stop() else play(animationId)
    }

    /**
     * Tile: stops whatever is playing, otherwise plays the first favourite as saved.
     * @return false if nothing was playing and there is no favourite to play
     */
    suspend fun toggleFavorite(): Boolean {
        if (renderer.state.value is PlaybackState.Playing) {
            renderer.stop()
            return true
        }
        val favorite = firstFavorite() ?: return false
        play(favorite.id)
        return true
    }

    fun stop() = renderer.stop()
}
