package io.github.kubaidk.myglyphs.volume

import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.data.VolumeGlyph
import io.github.kubaidk.myglyphs.core.data.VolumeStyle
import io.github.kubaidk.myglyphs.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** How a volume looks on the matrix. */
fun interface VolumePictures {
    /** Null while the user does not want an indicator. */
    fun pixels(percent: Int): IntArray?
}

/** Keeps the look chosen in the settings ready, because a volume change should show at once. */
@Singleton
class ChosenVolumePictures @Inject constructor(
    settings: SettingsRepository,
    animations: AnimationRepository,
    @ApplicationScope scope: CoroutineScope,
) : VolumePictures {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val look = settings.observe()
        .distinctUntilChangedBy { Triple(it.volumeIndicator, it.volumeStyle, it.volumeAnimationId) }
        .flatMapLatest { chosen ->
            when {
                !chosen.volumeIndicator -> flowOf(null)
                chosen.volumeStyle == VolumeStyle.CUSTOM -> animations.ownLook(chosen.volumeAnimationId)
                else -> flowOf<(Int) -> IntArray> { VolumeGlyph.pixels(chosen.volumeStyle, it) }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    override fun pixels(percent: Int): IntArray? = look.value?.invoke(percent)

    /** Observed, so that changes made in the editor show up. */
    private fun AnimationRepository.ownLook(id: String?): Flow<(Int) -> IntArray> = observeAll().map { all ->
        val own = all.find { it.id == id }?.animation
        return@map { percent ->
            if (own == null) VolumeGlyph.pixels(VolumeStyle.CUSTOM, percent) else VolumeGlyph.custom(own, percent)
        }
    }
}
