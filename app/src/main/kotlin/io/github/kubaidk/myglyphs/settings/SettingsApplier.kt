package io.github.kubaidk.myglyphs.settings

import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.di.ApplicationScope
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Pushes settings that affect playback (brightness) into the renderer for the whole app. */
@Singleton
class SettingsApplier @Inject constructor(
    private val settings: SettingsRepository,
    private val renderer: GlyphRenderer,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            settings.observe()
                .map { it.brightnessPercent }
                .distinctUntilChanged()
                .collect { renderer.setBrightness(it) }
        }
    }
}
