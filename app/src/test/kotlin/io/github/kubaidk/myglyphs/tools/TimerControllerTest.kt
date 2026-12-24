package io.github.kubaidk.myglyphs.tools

import io.github.kubaidk.myglyphs.core.data.TimerGlyph
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.rules.PhoneUse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerControllerTest {

    private val renderer = FakeGlyphRenderer()
    private val screenOn = CompletableDeferred<Unit>()
    private var timeUp = 0
    private val phoneUse = object : PhoneUse {
        override val isInUse = false
        override suspend fun awaitScreenOn() = screenOn.await()
    }

    private fun TestScope.controller() = TimerController(renderer, { awaitCancellation() }, phoneUse) { currentTime }

    private fun TestScope.pass(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private val shown get() = (renderer.state.value as? PlaybackState.Playing)?.frame?.toIntArray()

    @Test
    fun `counts down, announces the end and flashes until the phone is opened`() = runTest {
        val controller = controller()
        val job = launch { controller.run(60_000) { timeUp++ } }
        runCurrent()
        assertEquals(TimerState.Running(60_000, 60_000), controller.state.value)
        assertArrayEquals(TimerGlyph.pixels(60_000, 60_000), shown)
        pass(59_000)
        assertEquals(0, timeUp)

        pass(2_000)
        assertEquals(1, timeUp)
        assertEquals(TimerState.Finished, controller.state.value)
        pass(20_000)
        assertTrue(job.isActive)
        screenOn.complete(Unit)
        pass(1_000)
        assertFalse(job.isActive)
        assertEquals(TimerState.Idle, controller.state.value)
        assertTrue(renderer.state.value is PlaybackState.Idle)
    }

    @Test
    fun `comes back with the right time after a notification`() = runTest {
        val controller = controller()
        val job = launch { controller.run(300_000) { timeUp++ } }
        pass(10_000)
        launch { renderer.play(Animation(listOf(Frame.blank(5_000)))) }
        pass(1_000)
        assertTrue(shown!!.all { it == 0 })
        pass(9_000)
        assertArrayEquals(TimerGlyph.pixels(280_000, 300_000), shown)
        job.cancel()
    }

    @Test
    fun `turning the matrix off hides the countdown, the end is still announced`() = runTest {
        val controller = controller()
        val job = launch { controller.run(60_000) { timeUp++ } }
        pass(5_000)
        renderer.stop()
        pass(5_000)
        assertTrue(renderer.state.value is PlaybackState.Idle)
        pass(51_000)
        assertEquals(1, timeUp)
        job.cancel()
    }

    @Test
    fun `cancelling ends everything without an alarm`() = runTest {
        val controller = controller()
        val job = launch { controller.run(60_000) { timeUp++ } }
        pass(5_000)
        job.cancel()
        pass(120_000)
        assertEquals(0, timeUp)
        assertEquals(TimerState.Idle, controller.state.value)
        assertTrue(renderer.state.value is PlaybackState.Idle)
    }
}
