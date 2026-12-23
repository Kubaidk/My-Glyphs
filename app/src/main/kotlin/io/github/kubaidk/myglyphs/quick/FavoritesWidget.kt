package io.github.kubaidk.myglyphs.quick

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.GridCells
import androidx.glance.appwidget.lazy.LazyVerticalGrid
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import io.github.kubaidk.myglyphs.MainActivity
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.model.SavedAnimation

/**
 * Home-screen widget with the favourite animations as still matrix previews. Small: the first
 * favourite as one big matrix. Larger: a grid of all favourites plus a Stop button. Tapping an
 * animation plays it, tapping the playing one stops it.
 */
class FavoritesWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val player = context.quickPlayer()
        provideContent {
            val flow = remember { player.observeFavorites() }
            val favorites by flow.collectAsState(initial = null)
            val playingId by player.playingId.collectAsState()
            WidgetContent(favorites, playingId)
        }
    }

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(250.dp, 110.dp)
        private val LARGE = DpSize(250.dp, 250.dp)
    }
}

// The widget follows the app's look and stays dark in light mode too.
private val Background = ColorProvider(day = Color.Black, night = Color.Black)
private val Tile = ColorProvider(day = Color(0xFF151515), night = Color(0xFF151515))
private val PlayingTile = ColorProvider(day = Color(0xFF3A0E11), night = Color(0xFF3A0E11))
private val TextPrimary = ColorProvider(day = Color(0xFFF2F2F2), night = Color(0xFFF2F2F2))
private val TextSecondary = ColorProvider(day = Color(0xFF9C9C9C), night = Color(0xFF9C9C9C))
private val Accent = ColorProvider(day = Color(0xFFE5242E), night = Color(0xFFE5242E))

/** Preview bitmap size; a few of these must fit into the widget's bitmap memory budget. */
private const val PREVIEW_PX = 168

@Composable
private fun WidgetContent(favorites: List<SavedAnimation>?, playingId: String?) {
    val context = LocalContext.current
    Box(
        GlanceModifier.fillMaxSize().background(Background).cornerRadius(24.dp).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            favorites == null -> Unit
            favorites.isEmpty() -> Text(
                context.getString(R.string.widget_empty),
                style = TextStyle(color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center),
                modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
            )
            LocalSize.current.width < 180.dp -> SingleFavorite(favorites.first(), favorites.first().id == playingId)
            else -> FavoritesGrid(favorites, playingId)
        }
    }
}

@Composable
private fun SingleFavorite(animation: SavedAnimation, isPlaying: Boolean) {
    Column(
        GlanceModifier.fillMaxSize().clickable(toggleAction(animation.id)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Preview(animation, GlanceModifier.defaultWeight())
        Text(
            animation.name,
            maxLines = 1,
            style = TextStyle(
                color = if (isPlaying) Accent else TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
private fun FavoritesGrid(favorites: List<SavedAnimation>, playingId: String?) {
    val context = LocalContext.current
    val columns = if (LocalSize.current.width < 320.dp) 3 else 4
    Column(GlanceModifier.fillMaxSize()) {
        Row(
            GlanceModifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                context.getString(R.string.widget_title),
                style = TextStyle(color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight(),
            )
            if (playingId != null) {
                Box(
                    GlanceModifier
                        .size(32.dp)
                        .background(Accent)
                        .cornerRadius(16.dp)
                        .clickable(actionRunCallback<StopPlaybackAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        ImageProvider(R.drawable.ic_stop),
                        contentDescription = context.getString(R.string.demo_stop),
                        colorFilter = ColorFilter.tint(TextPrimary),
                        modifier = GlanceModifier.size(18.dp),
                    )
                }
            }
        }
        LazyVerticalGrid(gridCells = GridCells.Fixed(columns), modifier = GlanceModifier.defaultWeight()) {
            items(favorites, itemId = { it.id.hashCode().toLong() }) { animation ->
                GridItem(animation, animation.id == playingId)
            }
        }
    }
}

@Composable
private fun GridItem(animation: SavedAnimation, isPlaying: Boolean) {
    Box(GlanceModifier.padding(3.dp)) {
        Column(
            GlanceModifier
                .fillMaxWidth()
                .background(if (isPlaying) PlayingTile else Tile)
                .cornerRadius(16.dp)
                .padding(6.dp)
                .clickable(toggleAction(animation.id)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Preview(animation, GlanceModifier.size(56.dp))
            Spacer(GlanceModifier.height(4.dp))
            Text(
                animation.name,
                maxLines = 1,
                style = TextStyle(
                    color = if (isPlaying) Accent else TextPrimary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

@Composable
private fun Preview(animation: SavedAnimation, modifier: GlanceModifier) {
    // Keyed by updatedAt, so an edited animation gets a new preview.
    val bitmap = remember(animation.id, animation.updatedAt) {
        MatrixBitmap.render(representativeFrame(animation.animation), PREVIEW_PX)
    }
    Image(ImageProvider(bitmap), contentDescription = animation.name, modifier = modifier)
}

private fun toggleAction(animationId: String) =
    actionRunCallback<ToggleFavoriteAction>(actionParametersOf(ToggleFavoriteAction.ANIMATION_ID to animationId))

class ToggleFavoriteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ANIMATION_ID] ?: return
        context.quickPlayer().toggle(id)
    }

    companion object {
        val ANIMATION_ID = ActionParameters.Key<String>("animationId")
    }
}

class StopPlaybackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.quickPlayer().stop()
    }
}

class FavoritesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FavoritesWidget()
}
