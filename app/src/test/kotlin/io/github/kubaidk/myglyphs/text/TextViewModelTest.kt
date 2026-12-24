package io.github.kubaidk.myglyphs.text

import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.data.ScrollingText
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.cancelAndJoinScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TextViewModelTest {

    private val repository = FakeAnimationRepository()
    private lateinit var vm: TextViewModel
    private val state get() = vm.uiState.value

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = TextViewModel(repository, FakeGlyphRenderer())
    }

    @After
    fun tearDown() {
        vm.cancelAndJoinScope()
        Dispatchers.resetMain()
    }

    @Test
    fun `typed text is previewed and saved under its own name`() = runTest {
        vm.setText(" Ahoj ")
        vm.setSpeed(10)
        assertEquals(ScrollingText.animation(" Ahoj ", 42), state.animation)
        vm.saved.test {
            vm.save()
            vm.save() // double tap
            awaitItem()
        }
        val saved = repository.items.value.single()
        assertEquals("Ahoj", saved.name)
        assertEquals(state.animation, saved.animation)
    }

    @Test
    fun `nothing to show cannot be saved, skipped characters are reported`() {
        vm.setText("😀")
        assertNull(state.animation)
        assertTrue(state.hasUnsupported)
        vm.save()
        assertTrue(repository.items.value.isEmpty())
        vm.setText("ok")
        assertFalse(state.hasUnsupported)
    }

    @Test
    fun `text and speed stay within their limits`() {
        vm.setText("a\n".repeat(100))
        assertEquals(ScrollingText.MAX_LENGTH, state.text.length)
        assertFalse('\n' in state.text)
        vm.setSpeed(99)
        assertEquals(TextUiState.MAX_SPEED, state.speed)
    }

    @Test
    fun `changing the text stops the playback of the old one`() = runTest {
        vm.setText("one")
        vm.uiState.test {
            awaitItem()
            vm.togglePlay()
            while (!awaitItem().isPlaying) Unit
            vm.setText("two")
            while (awaitItem().isPlaying) Unit
            cancelAndIgnoreRemainingEvents()
        }
    }
}
