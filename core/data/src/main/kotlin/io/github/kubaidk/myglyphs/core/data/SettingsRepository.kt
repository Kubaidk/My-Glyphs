package io.github.kubaidk.myglyphs.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** App-wide settings. */
data class AppSettings(
    /** Scales every frame sent to the matrix, [MIN_BRIGHTNESS]..100 %. */
    val brightnessPercent: Int = 100,
    /** Frame rate preselected when converting a video. */
    val defaultVideoFps: Int = DEFAULT_VIDEO_FPS,
    /** Master switch for all notification rules. */
    val rulesEnabled: Boolean = true,
    /** Battery level on the matrix when a charger is connected. */
    val chargingAnimation: Boolean = false,
    /** Packages whose sound is shown as music; null until the user chooses some. */
    val musicApps: Set<String>? = null,
    /** Our own volume indicator on the matrix. */
    val volumeIndicator: Boolean = false,
    val volumeStyle: VolumeStyle = VolumeStyle.NUMBER,
    /** Library animation used by [VolumeStyle.CUSTOM]. */
    val volumeAnimationId: String? = null,
) {
    companion object {
        const val MIN_BRIGHTNESS = 10
        const val DEFAULT_VIDEO_FPS = 10
    }
}

interface SettingsRepository {

    fun observe(): Flow<AppSettings>

    suspend fun setBrightnessPercent(percent: Int)

    suspend fun setDefaultVideoFps(fps: Int)

    suspend fun setRulesEnabled(enabled: Boolean)

    suspend fun setChargingAnimation(enabled: Boolean)

    suspend fun setMusicApps(packageNames: Set<String>)

    suspend fun setVolumeIndicator(enabled: Boolean)

    /** @param animationId only for [VolumeStyle.CUSTOM] */
    suspend fun setVolumeLook(style: VolumeStyle, animationId: String?)
}

internal class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
) : SettingsRepository {

    override fun observe(): Flow<AppSettings> = store.data.map { prefs ->
        val defaults = AppSettings()
        AppSettings(
            brightnessPercent = (prefs[BRIGHTNESS] ?: defaults.brightnessPercent)
                .coerceIn(AppSettings.MIN_BRIGHTNESS, 100),
            defaultVideoFps = prefs[VIDEO_FPS] ?: defaults.defaultVideoFps,
            rulesEnabled = prefs[RULES_ENABLED] ?: defaults.rulesEnabled,
            chargingAnimation = prefs[CHARGING_ANIMATION] ?: defaults.chargingAnimation,
            musicApps = prefs[MUSIC_APPS],
            volumeIndicator = prefs[VOLUME_INDICATOR] ?: defaults.volumeIndicator,
            volumeStyle = VolumeStyle.entries.find { it.name == prefs[VOLUME_STYLE] } ?: defaults.volumeStyle,
            volumeAnimationId = prefs[VOLUME_ANIMATION],
        )
    }.distinctUntilChanged()

    override suspend fun setBrightnessPercent(percent: Int) {
        store.edit { it[BRIGHTNESS] = percent.coerceIn(AppSettings.MIN_BRIGHTNESS, 100) }
    }

    override suspend fun setDefaultVideoFps(fps: Int) {
        require(fps > 0) { "fps must be positive" }
        store.edit { it[VIDEO_FPS] = fps }
    }

    override suspend fun setRulesEnabled(enabled: Boolean) {
        store.edit { it[RULES_ENABLED] = enabled }
    }

    override suspend fun setChargingAnimation(enabled: Boolean) {
        store.edit { it[CHARGING_ANIMATION] = enabled }
    }

    override suspend fun setMusicApps(packageNames: Set<String>) {
        store.edit { it[MUSIC_APPS] = packageNames }
    }

    override suspend fun setVolumeIndicator(enabled: Boolean) {
        store.edit { it[VOLUME_INDICATOR] = enabled }
    }

    override suspend fun setVolumeLook(style: VolumeStyle, animationId: String?) {
        store.edit {
            it[VOLUME_STYLE] = style.name
            if (animationId == null) it.remove(VOLUME_ANIMATION) else it[VOLUME_ANIMATION] = animationId
        }
    }

    private companion object {
        val BRIGHTNESS = intPreferencesKey("brightness_percent")
        val VIDEO_FPS = intPreferencesKey("default_video_fps")
        val RULES_ENABLED = booleanPreferencesKey("rules_enabled")
        val CHARGING_ANIMATION = booleanPreferencesKey("charging_animation")
        val MUSIC_APPS = stringSetPreferencesKey("music_apps")
        val VOLUME_INDICATOR = booleanPreferencesKey("volume_indicator")
        val VOLUME_STYLE = stringPreferencesKey("volume_style")
        val VOLUME_ANIMATION = stringPreferencesKey("volume_animation")
    }
}
