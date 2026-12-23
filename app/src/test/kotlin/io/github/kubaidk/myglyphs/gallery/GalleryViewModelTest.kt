package io.github.kubaidk.myglyphs.gallery

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.data.GlyphCatalog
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {

    private val repository = FakeAnimationRepository()
    private val renderer = FakeGlyphRenderer()
    private lateinit var viewModel: GalleryViewModel
    private val first = GlyphCatalog.all[0]
    private val second = GlyphCatalog.all[1]

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = GalleryViewModel(repository, renderer)
    }

    @After
    fun tearDown() {
        viewModel.cancelAndJoinScope()
        Dispatchers.resetMain()
    }

    private suspend fun ReceiveTurbine<GalleryUiState>.awaitState(predicate: (GalleryUiState) -> Boolean): GalleryUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    @Test
    fun `adding saves the glyph once and marks it, even when renamed`() = runTest {
        viewModel.uiState.test {
            assertTrue(awaitState { it.items.isNotEmpty() }.items.none { it.isAdded })
            viewModel.add(first)
            viewModel.add(first)
            val added = awaitState { state -> state.items.any { it.isAdded } }
            assertEquals(listOf(first), added.items.filter { it.isAdded }.map { it.glyph })
            cancelAndIgnoreRemainingEvents()
        }
        val saved = repository.items.value.single()
        assertEquals(first.name, saved.name)

        repository.rename(saved.id, "Mine")
        viewModel.add(first)
        assertEquals(1, repository.items.value.size)
    }

    @Test
    fun `playing another glyph replaces the first, second tap stops`() = runTest {
        try {
            viewModel.uiState.test {
                viewModel.togglePlay(first)
                awaitState { state -> state.items.any { it.isPlaying && it.glyph == first } }
                viewModel.togglePlay(second)
                awaitState { state -> state.items.filter { it.isPlaying }.map { it.glyph } == listOf(second) }
                viewModel.togglePlay(second)
                awaitState { state -> state.items.isNotEmpty() && state.items.none { it.isPlaying } }
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            renderer.stop()
        }
    }
}
