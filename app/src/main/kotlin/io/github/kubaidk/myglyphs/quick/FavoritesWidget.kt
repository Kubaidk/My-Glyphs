package io.github.kubaidk.myglyphs.quick

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.kubaidk.myglyphs.MainActivity
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.model.SavedAnimation

/** Home-screen widget: one button per favourite animation, plus Stop. */
class FavoritesWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val player = context.quickPlayer()
        provideContent {
            val flow = remember { player.observeFavorites() }
            val favorites by flow.collectAsState(initial = null)
            GlanceTheme { WidgetContent(favorites) }
        }
    }
}

@Composable
private fun WidgetContent(favorites: List<SavedAnimation>?) {
    val context = LocalContext.current
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(12.dp),
    ) {
        Text(
            context.getString(R.string.widget_title),
            style = TextStyle(fontWeight = FontWeight.Bold, color = GlanceTheme.colors.onSurface),
        )
        Spacer(GlanceModifier.height(8.dp))
        when {
            favorites == null -> Unit
            favorites.isEmpty() -> Text(
                context.getString(R.string.widget_empty),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
                modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
            )
            else -> LazyColumn(GlanceModifier.defaultWeight()) {
                items(favorites, itemId = { it.id.hashCode().toLong() }) { animation ->
                    Column {
                        Button(
                            text = animation.name,
                            onClick = actionRunCallback<PlayFavoriteAction>(
                                actionParametersOf(PlayFavoriteAction.ANIMATION_ID to animation.id),
                            ),
                            modifier = GlanceModifier.fillMaxWidth(),
                        )
                        Spacer(GlanceModifier.height(4.dp))
                    }
                }
            }
        }
        if (!favorites.isNullOrEmpty()) {
            Button(
                text = context.getString(R.string.demo_stop),
                onClick = actionRunCallback<StopPlaybackAction>(),
                modifier = GlanceModifier.fillMaxWidth(),
            )
        }
    }
}

class PlayFavoriteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ANIMATION_ID] ?: return
        context.quickPlayer().playOnce(id)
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
