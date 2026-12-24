package io.github.kubaidk.myglyphs.tools

import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.data.TimerGlyph
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.rules.PhoneUse
import io.github.kubaidk.myglyphs.testing.cancelAndJoinScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ToolsViewModelTest {

    private val started = mutableListOf<Int>()
    private val launcher = object : TimerLauncher {
        override fun start(seconds: Int) { started += seconds }
        override fun cancel() = Unit
    }
    private val phoneUse = object : PhoneUse {
        override val isInUse = true
        override suspend fun awaitScreenOn() = awaitCancellation()
    }
    private lateinit var viewModel: ToolsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = ToolsViewModel(TimerController(FakeGlyphRenderer(), { awaitCancellation() }, phoneUse) { 0 }, launcher)
    }

    @After
    fun tearDown() {
        viewModel.cancelAndJoinScope()
        Dispatchers.resetMain()
    }

    @Test
    fun `starts a timer shorter than a minute`() = runTest {
        viewModel.setSeconds(15)
        viewModel.start()
        assertEquals(listOf(15), started)
    }

    @Test
    fun `length stays between the limits`() = runTest {
        viewModel.uiState.test {
            assertEquals(ToolsUiState.DEFAULT_SECONDS, awaitItem().chosenSeconds)
            viewModel.setSeconds(0)
            assertEquals(TimerGlyph.MIN_SECONDS, awaitItem().chosenSeconds)
            viewModel.setSeconds(60 * 60 + 30)
            assertEquals(TimerGlyph.MAX_SECONDS, awaitItem().chosenSeconds)
        }
    }
}
