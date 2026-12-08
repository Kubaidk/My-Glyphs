package io.github.kubaidk.myglyphs.demo

import app.cash.turbine.test
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DemoViewModelTest {

    @Before
    fun setUp() {
        // viewModelScope runs on Dispatchers.Main, which does not exist in plain JVM tests.
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `play shows frames, stop turns the matrix off`() = runTest {
        val viewModel = DemoViewModel(FakeGlyphRenderer())

        viewModel.uiState.test {
            assertEquals(DemoUiState(), awaitItem())

            viewModel.play()
            val playing = awaitItem()
            assertTrue(playing.isPlaying)
            assertNotNull(playing.frame)

            viewModel.stop()
            assertEquals(DemoUiState(), awaitItem())
        }
    }
}
