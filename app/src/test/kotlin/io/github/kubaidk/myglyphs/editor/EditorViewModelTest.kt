package io.github.kubaidk.myglyphs.editor

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {

    private val repository = FakeAnimationRepository()
    private val renderer = FakeGlyphRenderer()
    private val twoFrames = Animation(listOf(Frame.blank(100), Frame.blank(200)), loop = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(id: String? = null) =
        EditorViewModel(SavedStateHandle(mapOf(EditorViewModel.ARG_ID to id)), repository, renderer)

    /** Live preview loops forever, so playback must be stopped inside runTest. */
    private fun runVmTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            renderer.stop()
        }
    }

    /** uiState only updates while collected (like on screen). */
    private fun TestScope.state(vm: EditorViewModel): () -> EditorUiState {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return { vm.uiState.value }
    }

    private fun matrixFrame(): Frame? = (renderer.state.value as? PlaybackState.Playing)?.frame

    @Test
    fun `new animation needs a name before it can be saved, then is added`() = runVmTest {
        val vm = viewModel()
        val state = state(vm)
        assertTrue(state().isNew)
        assertFalse(state().isDirty)
        assertFalse(state().canSave)

        vm.setName("My first")
        assertTrue(state().canSave)

        vm.events.test {
            vm.save()
            assertEquals(EditorEvent.Saved, awaitItem())
        }
        assertEquals(listOf("My first"), repository.items.value.map { it.name })
        assertFalse(state().isNew)
        assertFalse(state().isDirty)
        assertFalse(state().canSave)
    }

    @Test
    fun `existing animation is loaded, edited and updated in place`() = runVmTest {
        val saved = repository.add("Wave", twoFrames)
        val vm = viewModel(saved.id)
        val state = state(vm)
        assertEquals("Wave", state().name)
        assertEquals(2, state().content.frames.size)

        vm.startStroke(6, 6)
        vm.endStroke()
        assertTrue(state().isDirty)

        vm.save()
        assertEquals(1, repository.items.value.size)
        assertEquals(255, repository.get(saved.id)!!.animation.frames[0][6, 6])
        assertFalse(state().isDirty)
    }

    @Test
    fun `undo back to the saved content is not dirty`() = runVmTest {
        val saved = repository.add("Wave", twoFrames)
        val vm = viewModel(saved.id)
        val state = state(vm)

        vm.addFrame()
        assertTrue(state().isDirty)
        vm.undo()
        assertFalse(state().isDirty)
    }

    @Test
    fun `missing animation shows not found and ignores edits`() = runVmTest {
        val vm = viewModel("missing")
        val state = state(vm)
        assertTrue(state().notFound)

        vm.addFrame()
        vm.setName("x")
        assertFalse(state().canSave)
    }

    @Test
    fun `live preview shows the selected frame on the matrix and follows edits`() = runVmTest {
        val vm = viewModel()
        state(vm)

        vm.startStroke(6, 6)
        assertEquals(255, matrixFrame()!![6, 6])

        vm.selectBrightness(ERASE)
        vm.continueStroke(6, 6) // same cell: nothing changes
        vm.endStroke()
        vm.addFrame()
        assertEquals(0, matrixFrame()!![6, 6]) // the new, empty frame is selected

        vm.setLivePreview(false)
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `playing the animation ends when the user edits`() = runVmTest {
        val vm = viewModel()
        val state = state(vm)
        vm.addFrame()

        vm.togglePlayAnimation()
        assertTrue(state().isPlayingAnimation)
        assertNotNull(matrixFrame())

        vm.startStroke(6, 6)
        vm.endStroke()
        assertFalse(state().isPlayingAnimation)
        assertEquals(255, matrixFrame()!![6, 6]) // back to the live frame
    }

    @Test
    fun `stopping the animation with live preview off turns the matrix off`() = runVmTest {
        val vm = viewModel()
        val state = state(vm)
        vm.setLivePreview(false)

        vm.togglePlayAnimation()
        assertNotNull(matrixFrame())
        vm.togglePlayAnimation()

        assertFalse(state().isPlayingAnimation)
        assertEquals(PlaybackState.Idle, renderer.state.value)
    }

    @Test
    fun `invalid duration text is ignored`() = runVmTest {
        val vm = viewModel()
        val state = state(vm)

        vm.setDuration("abc")
        vm.setDuration("0")
        assertEquals(DEFAULT_FRAME_MS, state().selectedFrame.durationMs)

        vm.setDuration("250")
        assertEquals(250, state().selectedFrame.durationMs)
    }
}
