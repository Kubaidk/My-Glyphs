package io.github.kubaidk.myglyphs.volume

import io.github.kubaidk.myglyphs.core.data.AppSettings
import io.github.kubaidk.myglyphs.core.data.VolumeGlyph
import io.github.kubaidk.myglyphs.core.data.VolumeStyle
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VolumeIndicatorTest {

    private val renderer = FakeGlyphRenderer()
    private val shown get() = (renderer.state.value as? PlaybackState.Playing)?.frame?.toIntArray()
    private val indicator = VolumeIndicator({ percent -> VolumeGlyph.pixels(VolumeStyle.FILL, percent) }, renderer, { null })

    @Test
    fun `follows quick changes, then turns off`() = runTest {
        launch { indicator.show(20) }
        runCurrent()
        launch { indicator.show(30) }
        runCurrent()
        assertArrayEquals(VolumeGlyph.pixels(VolumeStyle.FILL, 30), shown)
        advanceUntilIdle()
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `never replaces a notification`() = runTest {
        val notification = launch { renderer.play(Animation(listOf(Frame.blank(60_000)))) }
        runCurrent()
        indicator.show(20)
        assertEquals(1, renderer.renderedFrameCount)
        notification.cancel()
    }

    private suspend fun TestScope.pictures(settings: AppSettings, animations: FakeAnimationRepository) =
        ChosenVolumePictures(FakeSettingsRepository(settings), animations, backgroundScope).also { runCurrent() }

    @Test
    fun `uses the chosen look, own animations included`() = runTest {
        val animations = FakeAnimationRepository()
        val picture = Frame(IntArray(MATRIX_CELLS) { 200 }, 100)
        val own = animations.add("own", Animation(listOf(Frame.blank(100), picture)))

        assertNull(pictures(AppSettings(volumeStyle = VolumeStyle.RING), animations).pixels(50))
        val on = AppSettings(volumeIndicator = true, volumeStyle = VolumeStyle.RING)
        assertArrayEquals(VolumeGlyph.pixels(VolumeStyle.RING, 50), pictures(on, animations).pixels(50))
        val custom = on.copy(volumeStyle = VolumeStyle.CUSTOM, volumeAnimationId = own.id)
        assertArrayEquals(picture.toIntArray(), pictures(custom, animations).pixels(100))
        val deleted = custom.copy(volumeAnimationId = "gone")
        assertArrayEquals(VolumeGlyph.pixels(VolumeStyle.NUMBER, 50), pictures(deleted, animations).pixels(50))
    }
}
