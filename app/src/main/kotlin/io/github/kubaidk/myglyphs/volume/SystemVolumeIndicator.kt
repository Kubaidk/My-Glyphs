package io.github.kubaidk.myglyphs.volume

import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The phone's own volume indicator on the matrix, which would show next to ours. */
fun interface SystemVolumeIndicator {
    fun isOn(): Boolean
}

/** Undocumented setting of Nothing OS, see docs/SDK_NOTES.md; unknown counts as off. */
class NothingVolumeIndicator @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : SystemVolumeIndicator {

    override fun isOn(): Boolean = try {
        Settings.Global.getInt(context.contentResolver, "led_effect_volume_indicator_enable", 0) != 0
    } catch (_: SecurityException) {
        false
    }
}
