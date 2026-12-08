package io.github.kubaidk.myglyphs.demo

import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoAnimationsTest {

    @Test
    fun `orbiting dot lights exactly one pixel per frame, inside the matrix circle`() {
        val animation = DemoAnimations.orbitingDot(steps = 24)
        val center = (MATRIX_SIZE - 1) / 2.0

        assertEquals(24, animation.frames.size)
        assertTrue(animation.loop)
        animation.frames.forEach { frame ->
            val lit = (0 until MATRIX_SIZE).flatMap { y ->
                (0 until MATRIX_SIZE).filter { x -> frame[x, y] > 0 }.map { x -> x to y }
            }
            assertEquals(1, lit.size)
            val (x, y) = lit.single()
            val dx = x - center
            val dy = y - center
            assertTrue("($x,$y) outside circle", dx * dx + dy * dy <= center * center)
        }
    }
}
