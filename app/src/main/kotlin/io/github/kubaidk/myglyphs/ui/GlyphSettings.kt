package io.github.kubaidk.myglyphs.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Not documented by Nothing: the "Glyph Interface" page of the phone settings. Its subpages, e.g.
 * "Flip to Glyph", are closed to other apps, and the documented toys manager closes itself right
 * away on the 4a Pro.
 */
private const val ACTION_GLYPH_SETTINGS = "android.settings.ACTION_GLYPHS_SETTINGS"

/** Opens the phone's Glyph settings, or the main settings where they do not exist. */
fun openGlyphSettings(context: Context) {
    for (action in listOf(ACTION_GLYPH_SETTINGS, Settings.ACTION_SETTINGS)) {
        try {
            context.startActivity(Intent(action))
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}
