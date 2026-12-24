package io.github.kubaidk.myglyphs.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kubaidk.myglyphs.core.data.BatteryGlyph
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.di.ApplicationScope
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.rules.GlyphSwitch
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Shows the battery level on the matrix when a charger is connected, if the user wants it. */
class ChargingAnimator @Inject constructor(
    private val settings: SettingsRepository,
    private val renderer: GlyphRenderer,
    private val glyphSwitch: GlyphSwitch,
) {
    suspend fun onPowerConnected(percent: Int) {
        if (!settings.observe().first().chargingAnimation || glyphSwitch.isOn() == false) return
        // Also covers a loose cable or wireless pad that connects several times in a row.
        if (renderer.state.value is PlaybackState.Playing) return
        renderer.play(BatteryGlyph.animation(percent))
    }
}

/**
 * Android delivers this broadcast only to running apps. Ours keeps running while it has
 * notification access; without it, the animation shows only if the app was used recently.
 */
@Singleton
class ChargingMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val animator: ChargingAnimator,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val percent = context.getSystemService(BatteryManager::class.java)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                scope.launch { animator.onPowerConnected(percent) }
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_POWER_CONNECTED), Context.RECEIVER_NOT_EXPORTED)
    }
}
