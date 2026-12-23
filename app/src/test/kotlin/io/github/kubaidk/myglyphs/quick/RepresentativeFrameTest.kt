package io.github.kubaidk.myglyphs.quick

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import org.junit.Assert.assertSame
import org.junit.Test

class RepresentativeFrameTest {

    private fun frame(litCells: Int, brightness: Int = 255) =
        Frame(IntArray(MATRIX_CELLS) { if (it < litCells) brightness else 0 }, 100)

    @Test
    fun `picks the frame with the most light`() {
        val dim = frame(10)
        val bright = frame(40)
        val half = frame(60, brightness = 100)
        assertSame(bright, representativeFrame(Animation(listOf(dim, bright, half))))
    }

    @Test
    fun `earlier frame wins a tie`() {
        val first = frame(5)
        val second = frame(5)
        assertSame(first, representativeFrame(Animation(listOf(first, second))))
    }
}
