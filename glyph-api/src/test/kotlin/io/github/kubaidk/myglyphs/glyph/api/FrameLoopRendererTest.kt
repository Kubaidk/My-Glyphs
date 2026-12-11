package io.github.kubaidk.myglyphs.glyph.api

import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FrameLoopRendererTest {

    /** Virtual test time plus simulated time spent inside renderFrame (which can't delay). */
    private class TestClock(private val virtualMs: () -> Long) {
        var extraNanos = 0L
        fun nanos(): Long = virtualMs() * 1_000_000 + extraNanos
    }

    private fun TestScope.testClock() = TestClock { currentTime }

    private class RecordingRenderer(
        private val clock: TestClock,
        private val failOnFrame: Int = -1,
        private val renderCostMs: Long = 0,
        private val stopAfterFrames: Int = -1,
    ) : FrameLoopRenderer(clock::nanos) {
        val rendered = mutableListOf<Frame>()
        var clearCount = 0

        override fun renderFrame(frame: Frame) {
            if (rendered.size == failOnFrame) error("device disconnected")
            clock.extraNanos += renderCostMs * 1_000_000
            rendered += frame
            if (rendered.size == stopAfterFrames) stop()
        }

        override fun clear() {
            clearCount++
        }
    }

    private fun frame(brightness: Int, durationMs: Long) =
        Frame(IntArray(MATRIX_CELLS) { brightness }, durationMs)

    private val a = frame(10, 100)
    private val b = frame(20, 300)

    @Test
    fun `brightness scales only what is sent to the matrix`() = runTest {
        val renderer = RecordingRenderer(testClock())
        val bright = frame(200, 100)
        renderer.setBrightness(50)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            renderer.play(Animation(listOf(bright, frame(255, 100)), loop = false))
        }
        runCurrent()

        assertEquals("state keeps the animation's frame", bright, (renderer.state.value as PlaybackState.Playing).frame)
        assertEquals(frame(100, 100), renderer.rendered.first())

        renderer.setBrightness(10)
        advanceTimeBy(100)
        runCurrent()
        assertEquals("applies from the next frame", frame(26, 100), renderer.rendered[1])
    }

    @Test
    fun `full brightness sends the frames unchanged`() {
        val f = frame(77, 100)
        assertSame(f, scaled(f, 100))
        assertEquals(frame(0, 100), scaled(f, 0))
    }

    @Test
    fun `plays all frames in order, honours durations, then clears`() = runTest {
        val renderer = RecordingRenderer(testClock())

        renderer.play(Animation(listOf(a, b)))

        assertEquals(listOf(a, b), renderer.rendered)
        assertEquals(400, currentTime)
        assertEquals(1, renderer.clearCount)
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `state reports each frame while playing`() = runTest {
        val renderer = RecordingRenderer(testClock())

        renderer.state.test {
            assertEquals(PlaybackState.Idle, awaitItem())
            launch { renderer.play(Animation(listOf(a, b))) }
            assertEquals(PlaybackState.Playing(a, 0), awaitItem())
            assertEquals(PlaybackState.Playing(b, 1), awaitItem())
            assertEquals(PlaybackState.Idle, awaitItem())
        }
    }

    @Test
    fun `looping animation repeats until stop`() = runTest {
        val renderer = RecordingRenderer(testClock())
        val job = launch { renderer.play(Animation(listOf(a, b), loop = true)) }

        advanceTimeBy(850) // a(0) b(100) a(400) b(500) a(800)
        runCurrent()
        assertEquals(listOf(a, b, a, b, a), renderer.rendered)

        renderer.stop()
        advanceUntilIdle()

        assertTrue(job.isCompleted)
        assertEquals(1, renderer.clearCount)
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `new play replaces the running one`() = runTest {
        val renderer = RecordingRenderer(testClock())
        val first = launch { renderer.play(Animation(listOf(a), loop = true)) }
        runCurrent()

        val second = launch { renderer.play(Animation(listOf(b))) }
        advanceUntilIdle()

        assertTrue(first.isCompleted)
        assertTrue(second.isCompleted)
        assertEquals(listOf(a, b), renderer.rendered)
        assertEquals(PlaybackState.Idle, renderer.state.value)
        assertEquals("matrix is not turned off between the two", 1, renderer.clearCount)
    }

    @Test
    fun `cancelling the caller of play turns the matrix off`() = runTest {
        val renderer = RecordingRenderer(testClock())
        val job = launch { renderer.play(Animation(listOf(a), loop = true)) }
        runCurrent()

        job.cancel()
        runCurrent()

        assertEquals(1, renderer.clearCount)
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `stop while a new play waits for the old one to finish cancels both`() = runTest {
        val renderer = RecordingRenderer(testClock())
        val first = launch { renderer.play(Animation(listOf(a), loop = true)) }
        runCurrent()

        // The new play starts (and waits for the old loop to end), then the user presses Stop
        // before the new animation got its turn.
        val second = launch(start = CoroutineStart.UNDISPATCHED) {
            renderer.play(Animation(listOf(b), loop = true))
        }
        renderer.stop()
        advanceTimeBy(10_000)
        runCurrent()

        assertTrue(first.isCompleted)
        assertTrue(second.isCompleted)
        assertEquals(listOf(a), renderer.rendered) // b never started
        assertEquals(PlaybackState.Idle, renderer.state.value)
        assertEquals("the left-over frame of a is turned off", 1, renderer.clearCount)
    }

    @Test
    fun `render failure ends in error state`() = runTest {
        val renderer = RecordingRenderer(testClock(), failOnFrame = 1)

        renderer.play(Animation(listOf(a, b)))

        assertEquals(PlaybackState.Error("device disconnected"), renderer.state.value)
        assertEquals(1, renderer.clearCount)
    }

    @Test
    fun `time spent rendering does not stretch frames and is reported in stats`() = runTest {
        val renderer = RecordingRenderer(testClock(), renderCostMs = 30)

        renderer.play(Animation(listOf(a, b, a)))

        // Frames start at clock 0, 100 and 400 ms (not 0, 130, 460): the 30 ms render cost
        // is taken from the wait. Virtual time excludes the simulated render cost (3 x 30).
        assertEquals(100 + 300 + 100 - 3 * 30L, currentTime)
        val stats = renderer.stats.value
        assertEquals(3, stats.frames)
        assertEquals(30.0, stats.avgRenderMs, 0.001)
        assertEquals(30.0, stats.maxRenderMs, 0.001)
        assertEquals(2 / 0.4, stats.fps, 0.001) // 2 intervals over 400 ms
    }

    @Test
    fun `frames shorter than the render time are sent back-to-back and can be stopped`() =
        runTest {
            // 1 ms frames but 5 ms per render: the loop never delays, only yields.
            val renderer = RecordingRenderer(testClock(), renderCostMs = 5, stopAfterFrames = 3)

            renderer.play(Animation(listOf(frame(1, 1)), loop = true))

            assertEquals(3, renderer.rendered.size)
            assertEquals(0, currentTime)
            assertEquals(PlaybackState.Idle, renderer.state.value)
        }
}
