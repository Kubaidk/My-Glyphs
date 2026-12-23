package io.github.kubaidk.myglyphs.video

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.video.ConversionSettings
import io.github.kubaidk.myglyphs.core.video.GrayImage
import io.github.kubaidk.myglyphs.core.video.ToneMode
import io.github.kubaidk.myglyphs.core.video.VideoFrameSource
import io.github.kubaidk.myglyphs.core.video.VideoInfo
import io.github.kubaidk.myglyphs.core.video.VideoReadException
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeSettingsRepository
import io.github.kubaidk.myglyphs.testing.cancelAndJoinScope
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoViewModelTest {

    private class FakeSource(private val durationMs: Long = 60_000) : VideoFrameSource {
        val requests = mutableListOf<List<Long>>()
        var failInfo = false
        var ownDurations: List<Long>? = null
        var image = GrayImage.of(32, 18) { _, _ -> 40 }
        /** When set, extraction waits for it (to test cancelling). */
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun info(uri: String): VideoInfo {
            if (failInfo) throw VideoReadException("broken")
            return VideoInfo(ownDurations?.sum() ?: durationMs, 32, 18, ownDurations)
        }

        override suspend fun extract(
            uri: String,
            timestampsUs: List<Long>,
            onProgress: (done: Int, total: Int) -> Unit,
        ): List<GrayImage> {
            requests += timestampsUs
            gate?.await()
            onProgress(timestampsUs.size, timestampsUs.size)
            return timestampsUs.map { image }
        }
    }

    private val source = FakeSource()
    private val repository = FakeAnimationRepository()
    private val renderer = FakeGlyphRenderer()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        created.forEach { it.cancelAndJoinScope() }
        Dispatchers.resetMain()
    }

    private val created = mutableListOf<VideoViewModel>()

    private fun viewModel() =
        VideoViewModel(SavedStateHandle(mapOf(VideoViewModel.ARG_URI to "content://video")), source, repository, renderer, settings)
            .also { created += it }

    private fun runVmTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            renderer.stop()
        }
    }

    /** Conversion runs on Dispatchers.Default, so states arrive asynchronously. */
    private suspend fun ReceiveTurbine<VideoUiState>.awaitState(predicate: (VideoUiState) -> Boolean): VideoUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    @Test
    fun `opening extracts the first 5 seconds at 10 fps and converts them`() = runVmTest {
        val vm = viewModel()
        vm.uiState.test {
            val state = awaitState { it.status == VideoStatus.READY && it.result != null }
            assertEquals(0L, state.startMs)
            assertEquals(5_000L, state.endMs)
            assertEquals(50, state.result!!.frames.size)
            assertEquals(100L, state.result!!.frames[0].durationMs)
            assertEquals(ConversionSettings.AUTO, state.settings)

            vm.updateSettings { ConversionSettings() }
            awaitState { it.result?.frames?.get(0)?.get(6, 6) == 40 }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, source.requests.size)
    }

    @Test
    fun `the default frame rate from settings is used for the first and only extraction`() = runVmTest {
        settings.setDefaultVideoFps(5)
        val vm = viewModel()
        vm.uiState.test {
            val state = awaitState { it.status == VideoStatus.READY && it.result != null }
            assertEquals(5, state.fps)
            assertEquals(25, state.result!!.frames.size)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, source.requests.size)
    }

    @Test
    fun `trim is limited to 30 seconds and only extracts when applied`() = runVmTest {
        val vm = viewModel()
        vm.uiState.test {
            awaitState { it.status == VideoStatus.READY }

            vm.setTrim(1_000, 45_000) // start moved: end follows
            var state = awaitState { it.startMs == 1_000L }
            assertEquals(31_000L, state.endMs)

            vm.setTrim(1_000, 50_000) // end moved: start follows
            state = awaitState { it.endMs == 50_000L }
            assertEquals(20_000L, state.startMs)
            assertEquals(1, source.requests.size) // dragging does not extract

            vm.applyTrim()
            awaitState { it.status == VideoStatus.READY && it.result?.frames?.size == 300 }
            assertEquals(2, source.requests.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing fps re-extracts, changing the look only re-converts`() = runVmTest {
        val vm = viewModel()
        vm.uiState.test {
            awaitState { it.result != null }

            vm.updateSettings { ConversionSettings(invert = true, mode = ToneMode.GRAYSCALE) }
            val inverted = awaitState { it.result?.frames?.get(0)?.get(6, 6) == 215 }
            assertEquals(50, inverted.result!!.frames.size)
            assertEquals(1, source.requests.size)

            vm.setFps(20)
            val faster = awaitState { it.result?.frames?.size == 100 }
            assertEquals(50L, faster.result!!.frames[0].durationMs)
            assertEquals(2, source.requests.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `cancelling the first extraction shows cancelled, retry extracts again`() = runVmTest {
        source.gate = CompletableDeferred()
        val vm = viewModel()
        vm.uiState.test {
            awaitState { it.status == VideoStatus.EXTRACTING }
            vm.cancelExtraction()
            awaitState { it.status == VideoStatus.CANCELLED }

            source.gate = null
            vm.extract()
            awaitState { it.status == VideoStatus.READY && it.result != null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `crop is set to the subject once, then only on request`() = runVmTest {
        source.image = GrayImage.of(32, 18) { x, y -> if (x in 22..27 && y in 6..11) 255 else 40 }
        val vm = viewModel()
        vm.uiState.test {
            val framed = awaitState { it.status == VideoStatus.READY && it.result != null }.settings
            assertTrue("$framed", framed.centerX > 0.7f && framed.zoom > 1f)

            vm.updateSettings { it.copy(centerX = 0.1f) }
            awaitState { it.settings.centerX == 0.1f }
            vm.setFps(20)
            val again = awaitState { it.status == VideoStatus.READY && it.result?.frames?.size == 100 }
            assertEquals(0.1f, again.settings.centerX)

            vm.frameSubject()
            awaitState { it.settings.centerX == framed.centerX }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `gif is taken whole and keeps the length of its frames`() = runVmTest {
        source.ownDurations = listOf(3_000L, 70L, 4_000L)
        val vm = viewModel()
        vm.uiState.test {
            val state = awaitState { it.status == VideoStatus.READY && it.result != null }
            assertTrue(state.hasOwnTiming)
            assertEquals(7_070L, state.endMs)
            assertEquals(listOf(3_000L, 70L, 4_000L), state.result!!.frames.map { it.durationMs })

            vm.setTrim(3_000, 7_070)
            vm.applyTrim()
            val trimmed = awaitState { it.result?.frames?.size == 2 }
            assertEquals(listOf(70L, 4_000L), trimmed.result!!.frames.map { it.durationMs })
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(0L, 3_000_000L, 3_070_000L), source.requests.first())
    }

    @Test
    fun `video that cannot be opened shows an error`() = runVmTest {
        source.failInfo = true
        val vm = viewModel()
        vm.uiState.test {
            awaitState { it.status == VideoStatus.ERROR }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `save needs a name and adds the animation to the library`() = runVmTest {
        val vm = viewModel()
        vm.uiState.test {
            val ready = awaitState { it.status == VideoStatus.READY && it.result != null }
            assertFalse(ready.canSave)

            vm.setName("Clip")
            assertTrue(awaitState { it.name == "Clip" }.canSave)
            cancelAndIgnoreRemainingEvents()
        }
        vm.events.test {
            vm.save()
            assertEquals(VideoEvent.Saved, awaitItem())
        }
        val saved = repository.items.value.single()
        assertEquals("Clip", saved.name)
        assertEquals(50, saved.animation.frames.size)
    }

    @Test
    fun `play on matrix toggles and stops when the look changes`() = runVmTest {
        val vm = viewModel()
        vm.uiState.test {
            awaitState { it.result != null }
            vm.toggleMatrix()
            awaitState { it.isPlayingOnMatrix }
            assertTrue(renderer.renderedFrameCount > 0)

            vm.updateSettings { it.copy(contrast = 2f) }
            awaitState { !it.isPlayingOnMatrix }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
