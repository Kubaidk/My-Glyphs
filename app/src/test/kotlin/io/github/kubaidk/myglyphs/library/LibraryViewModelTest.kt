package io.github.kubaidk.myglyphs.library

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.data.file.AnimationFile
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeFavoritesRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private class FakeDocuments : DocumentIo {
        val files = mutableMapOf<String, String>()
        var failSharing = false
        override suspend fun readText(uri: String) = files[uri] ?: throw IOException("missing")
        override suspend fun writeText(uri: String, text: String) {
            files[uri] = text
        }
        override suspend fun createShareable(fileName: String, text: String): String {
            if (failSharing) throw IOException("disk full")
            return "content://shared/$fileName".also { files[it] = text }
        }
    }

    private val looping = Animation(listOf(Frame.blank(100), Frame.blank(100)), loop = true)
    private val repository = FakeAnimationRepository()
    private val documents = FakeDocuments()
    private val renderer = FakeGlyphRenderer()
    private val favorites = FakeFavoritesRepository()
    private lateinit var viewModel: LibraryViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = LibraryViewModel(repository, renderer, documents, favorites)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Looping playback never ends by itself, so it must be stopped inside runTest. */
    private fun runVmTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            renderer.stop()
        }
    }

    private suspend fun ReceiveTurbine<LibraryUiState>.awaitState(
        predicate: (LibraryUiState) -> Boolean,
    ): LibraryUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    @Test
    fun `lists animations from the repository`() = runVmTest {
        repository.add("Wave", looping)
        viewModel.uiState.test {
            val state = awaitState { !it.isLoading }
            assertEquals(listOf("Wave"), state.animations.map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toggle play marks the animation as playing, second toggle stops it`() = runVmTest {
        val saved = repository.add("Wave", looping)
        viewModel.uiState.test {
            awaitState { !it.isLoading }

            viewModel.togglePlay(saved)
            awaitState { it.playingId == saved.id }

            viewModel.togglePlay(saved)
            awaitState { it.playingId == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleting the playing animation stops playback`() = runVmTest {
        val saved = repository.add("Wave", looping)
        viewModel.uiState.test {
            awaitState { !it.isLoading }
            viewModel.togglePlay(saved)
            awaitState { it.playingId == saved.id }

            viewModel.delete(saved.id)
            val state = awaitState { it.animations.isEmpty() }
            assertNull(state.playingId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `favourites are marked and removed again when the animation is deleted`() = runVmTest {
        val saved = repository.add("Wave", looping)
        viewModel.uiState.test {
            awaitState { !it.isLoading }
            viewModel.setFavorite(saved.id, true)
            awaitState { saved.id in it.favoriteIds }

            viewModel.delete(saved.id)
            awaitState { it.animations.isEmpty() && it.favoriteIds.isEmpty() }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptyList<String>(), favorites.ids.value)
    }

    @Test
    fun `export then import adds a copy and reports both`() = runVmTest {
        val saved = repository.add("Wave", looping)
        viewModel.messages.test {
            viewModel.export(saved.id, "content://out")
            assertEquals(LibraryMessage.Exported("Wave"), awaitItem())

            viewModel.import("content://out")
            assertEquals(LibraryMessage.Imported("Wave"), awaitItem())
        }
        assertEquals(2, repository.items.value.size)
        assertEquals(looping, repository.items.value.first().animation)
    }

    @Test
    fun `shared file can be imported again`() = runVmTest {
        val saved = repository.add("Wave", looping)
        viewModel.shareUris.test {
            viewModel.share(saved)
            assertEquals("content://shared/Wave.myglyphs.json", awaitItem())
        }
        viewModel.import("content://shared/Wave.myglyphs.json")
        assertEquals(listOf(looping, looping), repository.items.value.map { it.animation })
    }

    @Test
    fun `sharing that fails is reported`() = runVmTest {
        documents.failSharing = true
        viewModel.messages.test {
            viewModel.share(repository.add("Wave", looping))
            assertEquals(LibraryMessage.ExportFailed, awaitItem())
        }
    }

    @Test
    fun `import reports why a file was rejected`() = runVmTest {
        documents.files["content://bad"] = """{"hello":"world"}"""
        val newer = AnimationFile.export(repository.add("X", looping)).replace("\"version\": 1", "\"version\": 9")
        documents.files["content://newer"] = newer

        viewModel.messages.test {
            viewModel.import("content://bad")
            assertEquals(LibraryMessage.ImportFailed(ImportError.NOT_AN_ANIMATION), awaitItem())
            viewModel.import("content://newer")
            assertEquals(LibraryMessage.ImportFailed(ImportError.NEWER_VERSION), awaitItem())
            viewModel.import("content://missing")
            assertEquals(LibraryMessage.ImportFailed(ImportError.READ_FAILED), awaitItem())
        }
        assertTrue(repository.items.value.size == 1)
    }

    @Test
    fun `blank rename is ignored`() = runVmTest {
        val saved = repository.add("Wave", looping)
        viewModel.rename(saved.id, "   ")
        assertEquals("Wave", repository.get(saved.id)!!.name)
    }
}
