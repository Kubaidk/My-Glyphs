package io.github.kubaidk.myglyphs.debug

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SdkTestViewModelTest {

    private val renderer = FakeGlyphRenderer()
    private lateinit var viewModel: SdkTestViewModel

    @Before
    fun setUp() {
        // viewModelScope runs on Dispatchers.Main, which does not exist in plain JVM tests.
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = SdkTestViewModel(renderer)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * Test patterns loop forever, and runTest keeps running scheduled work after the body
     * ends, so playback must be stopped inside runTest, also when an assertion fails.
     */
    private fun runVmTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            renderer.stop()
        }
    }

    /** State changes arrive one upstream at a time (stats, playback...), so wait for a match. */
    private suspend fun ReceiveTurbine<SdkTestUiState>.awaitState(
        predicate: (SdkTestUiState) -> Boolean,
    ): SdkTestUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    @Test
    fun `play shows frames and counts them, stop turns the matrix off`() = runVmTest {
        viewModel.uiState.test {
            assertFalse(awaitItem().isPlaying)

            viewModel.play()
            val playing = awaitState { it.isPlaying }
            assertNotNull(playing.frame)
            assertEquals(1, playing.stats.frames)

            viewModel.stop()
            val stopped = awaitState { !it.isPlaying }
            assertNull(stopped.frame)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing the pattern while playing restarts with the new pattern`() = runVmTest {
        viewModel.uiState.test {
            viewModel.play()
            awaitState { it.isPlaying }

            viewModel.selectPattern(TestPattern.ALL_ON)
            val allOn = TestPattern.ALL_ON.build(TestFps.FPS_10).frames.single()
            val state = awaitState { it.frame == allOn }
            assertEquals(TestPattern.ALL_ON, state.pattern)
            assertTrue(state.isPlaying)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
