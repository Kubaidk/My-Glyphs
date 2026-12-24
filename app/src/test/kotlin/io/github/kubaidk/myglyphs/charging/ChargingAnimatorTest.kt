package io.github.kubaidk.myglyphs.charging

import io.github.kubaidk.myglyphs.core.data.AppSettings
import io.github.kubaidk.myglyphs.core.data.BatteryGlyph
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingAnimatorTest {

    private val renderer = FakeGlyphRenderer()
    private var glyphsOn: Boolean? = null

    private fun animator(enabled: Boolean) =
        ChargingAnimator(FakeSettingsRepository(AppSettings(chargingAnimation = enabled)), renderer) { glyphsOn }

    @Test
    fun `plays the battery level once`() = runTest {
        animator(enabled = true).onPowerConnected(80)
        assertEquals(BatteryGlyph.animation(80).frames.size, renderer.renderedFrameCount)
    }

    @Test
    fun `does nothing when turned off here or in the phone settings`() = runTest {
        animator(enabled = false).onPowerConnected(80)
        glyphsOn = false
        animator(enabled = true).onPowerConnected(80)
        assertEquals(0, renderer.renderedFrameCount)
    }

    @Test
    fun `does not interrupt another animation`() = runTest {
        val other = launch { renderer.play(Animation(listOf(Frame.blank(60_000)))) }
        runCurrent()
        animator(enabled = true).onPowerConnected(80)
        assertEquals(1, renderer.renderedFrameCount)
        other.cancel()
    }
}
