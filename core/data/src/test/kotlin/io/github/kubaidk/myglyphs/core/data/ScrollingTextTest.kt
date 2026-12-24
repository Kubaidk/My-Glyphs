package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollingTextTest {

    private fun text(text: String): Animation = checkNotNull(ScrollingText.animation(text, 80))

    /** Rows of the frame where the first letter is at the left edge. */
    private fun Animation.picture(width: Int): List<String> = frames[MATRIX_SIZE - 1].let { frame ->
        List(MATRIX_SIZE) { y -> (0 until width).joinToString("") { x -> if (frame[x, y] > 0) "#" else "." } }
    }

    @Test
    fun `text enters at the right edge and leaves at the left one`() {
        val animation = text("HI")
        val width = 5 + 1 + 3
        assertEquals(width + MATRIX_SIZE - 1, animation.frames.size)
        assertTrue(animation.loop)
        assertTrue(animation.frames.all { it.durationMs == 80L })
        val first = animation.frames.first()
        assertTrue((0 until MATRIX_SIZE).all { y -> (0 until MATRIX_SIZE - 1).all { x -> first[x, y] == 0 } })
        assertEquals("the left side of H", 7, (0 until MATRIX_SIZE).count { first[MATRIX_SIZE - 1, it] > 0 })
        assertEquals(listOf("#...#.###", "#...#..#."), text("HI").picture(width).subList(3, 5))
    }

    @Test
    fun `lower case looks like upper case`() = assertEquals(text("AHOJ"), text("ahoj"))

    @Test
    fun `Czech letters keep their accents and are all supported`() {
        val czech = "ěščřžýáíéúůďťňó"
        assertFalse(ScrollingText.hasUnsupported(czech))
        for (c in czech) {
            val plain = java.text.Normalizer.normalize(c.toString(), java.text.Normalizer.Form.NFD).take(1)
            assertNotEquals("$c", text(plain), text("$c"))
        }
        assertEquals(listOf(".#.#.", "..#..", ".....", ".####"), text("š").picture(5).subList(1, 5))
    }

    @Test
    fun `unknown characters are left out and reported`() {
        assertTrue(ScrollingText.hasUnsupported("OK😀"))
        assertEquals(text("OK"), text("OK😀"))
        assertNull(ScrollingText.animation("😀", 80))
        assertNull(ScrollingText.animation("  ", 80))
        assertNull(ScrollingText.animation("", 80))
    }

    @Test
    fun `every printable ASCII letter, digit and common sign is complete`() {
        val all = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,!?:;-+=/'\"()%&#*@_<>…♥"
        all.chunked(20).forEach { assertFalse(it, ScrollingText.hasUnsupported(it)); text(it) }
    }

    @Test
    fun `long text is cut`() = assertEquals(text("A".repeat(ScrollingText.MAX_LENGTH)), text("A".repeat(100)))
}
