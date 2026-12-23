package io.github.kubaidk.myglyphs.quick

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kubaidk.myglyphs.MainActivity
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the quick-access entry points in sync: refreshes the widget whenever the favourites
 * or the animation playing from it change, and publishes the launcher shortcuts.
 */
@Singleton
class QuickAccessUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val player: QuickPlayer,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            // The widget shows names, previews (updatedAt) and which one is playing.
            combine(
                player.observeFavorites().map { list -> list.map { Triple(it.id, it.name, it.updatedAt) } },
                player.playingId,
            ) { favorites, playing -> favorites to playing }
                .distinctUntilChanged()
                .collect { FavoritesWidget().updateAll(context) }
        }
        publishShortcuts()
    }

    private fun publishShortcuts() {
        fun shortcut(id: String, label: Int, icon: Int, uri: String) =
            ShortcutInfoCompat.Builder(context, id)
                .setShortLabel(context.getString(label))
                .setIcon(IconCompat.createWithResource(context, icon))
                .setIntent(Intent(Intent.ACTION_VIEW, uri.toUri(), context, MainActivity::class.java))
                .build()

        ShortcutManagerCompat.setDynamicShortcuts(
            context,
            listOf(
                shortcut("new_animation", R.string.shortcut_new_animation, R.drawable.ic_shortcut_new, DeepLinks.NEW_ANIMATION),
                shortcut("rules", R.string.shortcut_rules, R.drawable.ic_shortcut_rules, DeepLinks.RULES),
            ),
        )
    }
}

/** In-app deep links, used by the launcher shortcuts (explicit intents, no intent filter). */
object DeepLinks {
    const val NEW_ANIMATION = "myglyphs://editor"
    const val RULES = "myglyphs://rules"
}
