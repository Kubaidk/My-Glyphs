package io.github.kubaidk.myglyphs.quick

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dagger.hilt.android.AndroidEntryPoint
import io.github.kubaidk.myglyphs.MainActivity
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Quick Settings tile: plays the first favourite, or stops whatever is playing. */
@AndroidEntryPoint
class GlyphTileService : TileService() {

    @Inject lateinit var player: QuickPlayer
    @Inject lateinit var renderer: GlyphRenderer

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listening: Job? = null

    // Only while the Quick Settings panel shows the tile.
    override fun onStartListening() {
        listening?.cancel()
        listening = scope.launch {
            combine(renderer.state, player.observeFavorites()) { state, favorites ->
                (state is PlaybackState.Playing) to favorites.firstOrNull()?.name
            }.collect { (playing, favoriteName) -> render(playing, favoriteName) }
        }
    }

    override fun onStopListening() {
        listening?.cancel()
        listening = null
    }

    override fun onClick() {
        scope.launch {
            // No favourite yet: open the app, where one can be chosen.
            if (!player.toggleFavorite()) openApp()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun render(playing: Boolean, favoriteName: String?) {
        val tile = qsTile ?: return
        tile.state = if (playing) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            playing -> getString(R.string.tile_playing)
            favoriteName != null -> favoriteName
            else -> getString(R.string.tile_no_favorite)
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
    }
}
