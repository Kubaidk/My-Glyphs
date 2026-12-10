package io.github.kubaidk.myglyphs.quick

import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.FavoritesRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.di.ApplicationScope
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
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

    /** Favourite animations that still exist, in favourite order. */
    fun observeFavorites(): Flow<List<SavedAnimation>> =
        combine(favorites.observe(), animations.observeAll()) { ids, all ->
            val byId = all.associateBy { it.id }
            ids.mapNotNull { byId[it] }
        }

    /** The animation the tile plays, or null if there is no favourite. */
    suspend fun firstFavorite(): SavedAnimation? = observeFavorites().first().firstOrNull()

    /** Widget button: one pass of [animationId], even if the animation itself loops. */
    fun playOnce(animationId: String) {
        launchPlayback(animationId) { it.animation.copy(loop = false) }
    }

    /**
     * Tile: stops whatever is playing, otherwise plays the first favourite as saved
     * (a looping animation keeps going until stopped).
     * @return false if nothing was playing and there is no favourite to play
     */
    suspend fun toggleFavorite(): Boolean {
        if (renderer.state.value is PlaybackState.Playing) {
            renderer.stop()
            return true
        }
        val favorite = firstFavorite() ?: return false
        launchPlayback(favorite.id) { it.animation }
        return true
    }

    fun stop() = renderer.stop()

    // A deleted animation (e.g. still on a widget) is skipped. Playback errors end up in
    // renderer.state; the scope's SupervisorJob keeps them from affecting other playbacks.
    private fun launchPlayback(animationId: String, select: (SavedAnimation) -> Animation) {
        scope.launch {
            val saved = animations.get(animationId) ?: return@launch
            renderer.play(select(saved))
        }
    }
}
