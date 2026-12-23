package io.github.kubaidk.myglyphs.quick

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeFavoritesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuickPlayerTest {

    private val animations = FakeAnimationRepository()
    private val favorites = FakeFavoritesRepository()
    private val renderer = FakeGlyphRenderer()
    private val looping = Animation(listOf(Frame.blank(100), Frame.blank(100)), loop = true)

    /**
     * The player's "app scope" is the test's backgroundScope, cancelled when the test ends.
     * advanceUntilIdle ignores backgroundScope work, so tests advance time explicitly.
     */
    private fun TestScope.player() = QuickPlayer(animations, favorites, renderer, backgroundScope)

    @Test
    fun `widget plays a looping animation until stopped`() = runTest {
        val saved = animations.add("Loop", looping)
        val player = player()
        player.play(saved.id)
        advanceTimeBy(1_000)
        runCurrent()

        assertTrue("keeps looping", renderer.renderedFrameCount > 2)
        assertTrue(renderer.state.value is PlaybackState.Playing)

        player.stop()
        runCurrent()
        assertTrue(renderer.state.value is PlaybackState.Idle)
    }

    @Test
    fun `widget plays a non-looping animation once`() = runTest {
        val saved = animations.add("Once", looping.copy(loop = false))
        player().play(saved.id)
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(2, renderer.renderedFrameCount)
        assertTrue(renderer.state.value is PlaybackState.Idle)
    }

    @Test
    fun `tile plays the first favourite as saved and stops it on the second click`() = runTest {
        val first = animations.add("First", looping)
        val second = animations.add("Second", looping)
        favorites.setFavorite(first.id, true)
        favorites.setFavorite(second.id, true)
        val player = player()

        assertTrue(player.toggleFavorite())
        runCurrent()
        assertTrue("keeps looping", renderer.state.value is PlaybackState.Playing)
        assertEquals(first.animation.frames.first(), (renderer.state.value as PlaybackState.Playing).frame)

        assertTrue(player.toggleFavorite())
        runCurrent()
        assertFalse(renderer.state.value is PlaybackState.Playing)
    }

    @Test
    fun `widget toggle plays, reports and stops the animation`() = runTest {
        val saved = animations.add("Loop", looping)
        val player = player()

        player.toggle(saved.id)
        advanceTimeBy(150)
        runCurrent()
        assertEquals(saved.id, player.playingId.value)

        player.toggle(saved.id)
        runCurrent()
        assertTrue(renderer.state.value is PlaybackState.Idle)
        assertEquals(null, player.playingId.value)
    }

    @Test
    fun `finished animation is no longer reported as playing`() = runTest {
        val saved = animations.add("Once", looping.copy(loop = false))
        val player = player()
        player.play(saved.id)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(null, player.playingId.value)
    }

    @Test
    fun `tile without favourites does nothing`() = runTest {
        assertFalse(player().toggleFavorite())
    }

    @Test
    fun `deleted favourites are skipped`() = runTest {
        val kept = animations.add("Kept", looping)
        favorites.setFavorite("deleted", true)
        favorites.setFavorite(kept.id, true)

        assertEquals(listOf(kept.id), player().observeFavorites().first().map { it.id })
    }

    @Test
    fun `widget button of a deleted animation is ignored`() = runTest {
        player().play("deleted")
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(0, renderer.renderedFrameCount)
    }
}
