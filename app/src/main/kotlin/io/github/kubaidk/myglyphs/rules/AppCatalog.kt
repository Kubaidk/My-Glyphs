package io.github.kubaidk.myglyphs.rules

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

data class AppEntry(val packageName: String, val label: String)

/** Installed apps a rule can be created for. */
interface AppCatalog {
    /** Apps with a launcher icon, sorted by label. Blocking, call off the main thread. */
    fun launcherApps(): List<AppEntry>

    /** Packages of the launcher apps that present themselves as music players. Blocking. */
    fun musicPlayers(): Set<String>

    /** Human-readable name of [packageName], or the package itself if it is not visible. */
    fun label(packageName: String): String
}

/** Launcher apps only (declared in the manifest's <queries>), no QUERY_ALL_PACKAGES. */
class PackageManagerAppCatalog @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppCatalog {

    private val pm: PackageManager get() = context.packageManager

    override fun launcherApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { AppEntry(it, label(it)) }
            .sortedBy { it.label.lowercase() }
    }

    override fun musicPlayers(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        val players = pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }
        return launcherApps().map { it.packageName }.filterTo(mutableSetOf()) { it in players || isAudioApp(it) }
    }

    private fun isAudioApp(packageName: String): Boolean = try {
        val info = pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        info.category == ApplicationInfo.CATEGORY_AUDIO
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    override fun label(packageName: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }
}
