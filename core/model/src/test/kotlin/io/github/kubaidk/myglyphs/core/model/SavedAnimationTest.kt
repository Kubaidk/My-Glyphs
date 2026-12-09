package io.github.kubaidk.myglyphs.core.model

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedAnimationTest {

    private fun saved(name: String) = SavedAnimation(
        id = "id",
        name = name,
        animation = Animation(listOf(Frame.blank(100), Frame.blank(250)), loop = true),
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )

    @Test
    fun `frame count and duration are derived from the frames`() {
        val anim = saved("Pulse")
        assertEquals(2, anim.frameCount)
        assertEquals(350, anim.durationMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `too many frames are rejected`() {
        Animation(List(Animation.MAX_FRAMES + 1) { Frame.blank(10) })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `too long frame is rejected`() {
        Frame.blank(Frame.MAX_DURATION_MS + 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `blank name is rejected`() {
        saved("   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `too long name is rejected`() {
        saved("x".repeat(SavedAnimation.MAX_NAME_LENGTH + 1))
    }
}
