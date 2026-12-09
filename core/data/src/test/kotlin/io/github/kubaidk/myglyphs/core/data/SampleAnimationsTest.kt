package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleAnimationsTest {

    private val samples = SampleAnimations.all(Instant.EPOCH)

    @Test
    fun `samples have unique ids and loop`() {
        assertEquals(samples.size, samples.map { it.id }.toSet().size)
        assertTrue(samples.all { it.animation.loop })
    }

    @Test
    fun `samples only light cells inside the circular matrix`() {
        val center = (MATRIX_SIZE - 1) / 2.0
        val radius = MATRIX_SIZE / 2.0
        samples.flatMap { it.animation.frames }.forEach { frame ->
            for (y in 0 until MATRIX_SIZE) for (x in 0 until MATRIX_SIZE) {
                if (frame[x, y] > 0) {
                    val dx = x - center
                    val dy = y - center
                    assertTrue("($x,$y) outside circle", dx * dx + dy * dy <= radius * radius)
                }
            }
        }
    }
}
