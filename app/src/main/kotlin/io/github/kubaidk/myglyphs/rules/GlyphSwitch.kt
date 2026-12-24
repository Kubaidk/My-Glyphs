package io.github.kubaidk.myglyphs.rules

import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Whether Glyphs are turned on in the phone's own settings (or by its bedtime schedule). */
fun interface GlyphSwitch {
    /** Null if this phone does not tell; treat it as on. */
    fun isOn(): Boolean?
}

/**
 * Reads an undocumented setting of Nothing OS, found by comparing a phone with Glyphs on and off
 * (docs/SDK_NOTES.md). While it is off the SDK accepts frames without an error, but no LED lights.
 */
class SystemGlyphSwitch @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : GlyphSwitch {

    override fun isOn(): Boolean? = try {
        Settings.Global.getInt(context.contentResolver, KEY) != 0
    } catch (_: Settings.SettingNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private companion object {
        const val KEY = "led_effect_enable"
    }
}
