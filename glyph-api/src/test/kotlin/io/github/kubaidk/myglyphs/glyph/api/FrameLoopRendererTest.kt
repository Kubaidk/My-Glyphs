package io.github.kubaidk.myglyphs.glyph.api

import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FrameLoopRendererTest {

    private class RecordingRenderer(private val failOnFrame: Int = -1) : FrameLoopRenderer() {
        val rendered = mutableListOf<Frame>()
        var clearCount = 0

        override fun renderFrame(frame: Frame) {
            if (rendered.size == failOnFrame) error("device disconnected")
            rendered += frame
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
    fun `plays all frames in order, honours durations, then clears`() = runTest {
        val renderer = RecordingRenderer()

        renderer.play(Animation(listOf(a, b)))

        assertEquals(listOf(a, b), renderer.rendered)
        assertEquals(400, currentTime)
        assertEquals(1, renderer.clearCount)
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `state reports each frame while playing`() = runTest {
        val renderer = RecordingRenderer()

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
        val renderer = RecordingRenderer()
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
        val renderer = RecordingRenderer()
        val first = launch { renderer.play(Animation(listOf(a), loop = true)) }
        runCurrent()

        val second = launch { renderer.play(Animation(listOf(b))) }
        advanceUntilIdle()

        assertTrue(first.isCompleted)
        assertTrue(second.isCompleted)
        assertEquals(listOf(a, b), renderer.rendered)
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `render failure ends in error state`() = runTest {
        val renderer = RecordingRenderer(failOnFrame = 1)

        renderer.play(Animation(listOf(a, b)))

        assertEquals(PlaybackState.Error("device disconnected"), renderer.state.value)
        assertEquals(1, renderer.clearCount)
    }
}
