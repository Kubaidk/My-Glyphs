package io.github.kubaidk.myglyphs.testing

import io.github.kubaidk.myglyphs.core.data.AppSettings
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.data.VolumeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    val settings = MutableStateFlow(initial)

    override fun observe(): Flow<AppSettings> = settings

    override suspend fun setBrightnessPercent(percent: Int) = settings.update { it.copy(brightnessPercent = percent) }

    override suspend fun setDefaultVideoFps(fps: Int) = settings.update { it.copy(defaultVideoFps = fps) }

    override suspend fun setRulesEnabled(enabled: Boolean) = settings.update { it.copy(rulesEnabled = enabled) }

    override suspend fun setChargingAnimation(enabled: Boolean) = settings.update { it.copy(chargingAnimation = enabled) }

    override suspend fun setMusicApps(packageNames: Set<String>) = settings.update { it.copy(musicApps = packageNames) }

    override suspend fun setVolumeIndicator(enabled: Boolean) = settings.update { it.copy(volumeIndicator = enabled) }

    override suspend fun setVolumeLook(style: VolumeStyle, animationId: String?) =
        settings.update { it.copy(volumeStyle = style, volumeAnimationId = animationId) }
}
