package io.github.kubaidk.myglyphs.volume

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.di.ApplicationScope
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.rules.GlyphSwitch
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Shows a changed media volume on the matrix; music draws it itself, see MusicController. */
@Singleton
class VolumeIndicator @Inject constructor(
    private val pictures: VolumePictures,
    private val renderer: GlyphRenderer,
    private val glyphSwitch: GlyphSwitch,
) {
    /** Pictures of ours on the matrix; a newer one replaces the older while it still counts. */
    private val showing = AtomicInteger()

    /** Suspends while the picture is on; call it again right away for the next change. */
    suspend fun show(percent: Int) {
        val pixels = pictures.pixels(percent) ?: return
        if (glyphSwitch.isOn() == false) return
        // Replacing a waiting notification would count as the user dismissing it.
        if (renderer.state.value is PlaybackState.Playing && showing.get() == 0) return
        showing.incrementAndGet()
        try {
            renderer.play(Animation(listOf(Frame(pixels, SHOWN_MS))))
        } finally {
            showing.decrementAndGet()
        }
    }

    companion object {
        const val SHOWN_MS = 2_000L
    }
}

/** Like the charging animation, this needs the app to be running, i.e. notification access. */
@Singleton
class VolumeMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val volume: MediaVolume,
    private val indicator: VolumeIndicator,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        var last = volume.percent()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getIntExtra(EXTRA_STREAM, -1) != AudioManager.STREAM_MUSIC) return
                val percent = volume.percent()
                if (percent == last) return
                last = percent
                scope.launch { indicator.show(percent) }
            }
        }
        context.registerReceiver(receiver, IntentFilter(ACTION_VOLUME_CHANGED), Context.RECEIVER_NOT_EXPORTED)
    }

    // Hidden in the SDK, but sent by every Android version; there is no public replacement.
    private companion object {
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        const val EXTRA_STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE"
    }
}
