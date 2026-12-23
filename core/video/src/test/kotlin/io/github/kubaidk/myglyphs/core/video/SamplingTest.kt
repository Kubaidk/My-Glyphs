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
    fun `own frames are those starting in the range`() {
        val durations = listOf(100L, 50L, 200L)
        assertEquals(listOf(0L, 100_000L, 150_000L), Sampling.ownFrames(durations, 0, 350).map { it.timeUs })
        assertEquals(listOf(Sampling.Sample(100_000, 50)), Sampling.ownFrames(durations, 60, 150))
    }

    @Test
    fun `range inside one own frame gives that frame`() {
        val last = listOf(Sampling.Sample(150_000, 200))
        assertEquals(last, Sampling.ownFrames(listOf(100, 50, 200), 200, 210))
        assertEquals(last, Sampling.ownFrames(listOf(100, 50, 200), 350, 351))
    }

    @Test
    fun `frame duration follows fps`() {
        assertEquals(100, Sampling.frameDurationMs(10))
        assertEquals(33, Sampling.frameDurationMs(30))
    }
}
