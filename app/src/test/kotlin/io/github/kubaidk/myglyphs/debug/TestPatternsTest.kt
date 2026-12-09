package io.github.kubaidk.myglyphs.debug

import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestPatternsTest {

    private fun Frame.lit(): List<Pair<Int, Int>> = (0 until MATRIX_SIZE).flatMap { y ->
        (0 until MATRIX_SIZE).filter { x -> this[x, y] > 0 }.map { x -> x to y }
    }

    @Test
    fun `every pattern loops so the matrix stays lit`() {
        TestPattern.entries.forEach { assertTrue(it.name, it.build(TestFps.FPS_10).loop) }
    }

    @Test
    fun `animated patterns follow the selected fps, static ones resend every second`() {
        assertEquals(100L, TestPattern.ORBIT.build(TestFps.FPS_10).frames[0].durationMs)
        assertEquals(33L, TestPattern.ROW_SCAN.build(TestFps.FPS_30).frames[0].durationMs)
        assertEquals(1L, TestPattern.ORBIT.build(TestFps.MAX).frames[0].durationMs)
        assertEquals(1000L, TestPattern.ALL_ON.build(TestFps.FPS_30).frames.single().durationMs)
    }

    @Test
    fun `orbit lights one pixel per frame, inside the matrix circle`() {
        val center = (MATRIX_SIZE - 1) / 2.0
        TestPattern.ORBIT.build(TestFps.FPS_10).frames.forEach { frame ->
            val (x, y) = frame.lit().single()
            val dx = x - center
            val dy = y - center
            assertTrue("($x,$y) outside circle", dx * dx + dy * dy <= center * center)
        }
    }

    @Test
    fun `row scan lights exactly one full row per frame, top to bottom`() {
        val frames = TestPattern.ROW_SCAN.build(TestFps.FPS_5).frames
        assertEquals(MATRIX_SIZE, frames.size)
        frames.forEachIndexed { row, frame ->
            assertEquals((0 until MATRIX_SIZE).map { it to row }, frame.lit())
        }
    }

    @Test
    fun `orientation marker is not symmetric`() {
        val lit = TestPattern.ORIENTATION.build(TestFps.FPS_10).frames.single().lit().toSet()
        val mirroredX = lit.map { (x, y) -> MATRIX_SIZE - 1 - x to y }.toSet()
        val mirroredY = lit.map { (x, y) -> x to MATRIX_SIZE - 1 - y }.toSet()
        assertTrue(lit != mirroredX && lit != mirroredY)
    }

    @Test
    fun `gradient goes from 0 on the left to 255 on the right`() {
        val frame = TestPattern.GRADIENT.build(TestFps.FPS_10).frames.single()
        assertEquals(0, frame[0, 6])
        assertEquals(255, frame[MATRIX_SIZE - 1, 6])
        assertTrue((1 until MATRIX_SIZE).all { x -> frame[x, 0] > frame[x - 1, 0] })
    }
}
