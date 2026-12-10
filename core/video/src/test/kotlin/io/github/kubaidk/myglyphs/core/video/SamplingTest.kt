package io.github.kubaidk.myglyphs.core.video

import org.junit.Assert.assertEquals
import org.junit.Test

class SamplingTest {

    @Test
    fun `timestamps start at the trim start and step by one frame`() {
        assertEquals(listOf(1_000_000L, 1_100_000L, 1_200_000L), Sampling.timestampsUs(1000, 1300, 10))
    }

    @Test
    fun `timestamps do not drift for fps that do not divide a second`() {
        val times = Sampling.timestampsUs(0, 10_000, 30)
        assertEquals(300, times.size)
        assertEquals(9_966_666L, times.last())
    }

    @Test
    fun `very short clip still gives one frame`() {
        assertEquals(listOf(5_000_000L), Sampling.timestampsUs(5000, 5010, 5))
    }

    @Test
    fun `frame duration follows fps`() {
        assertEquals(100, Sampling.frameDurationMs(10))
        assertEquals(33, Sampling.frameDurationMs(30))
    }
}
