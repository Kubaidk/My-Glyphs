package io.github.kubaidk.myglyphs.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicGlyphTest {

    private val levels = AudioLevels(samplingRateHz = 48_000, captureSize = 1024)

    private fun tone(hz: Int, strength: Int) = ByteArray(1024).also { it[2 * (hz * 1024 / 48_000)] = strength.toByte() }

    @Test
    fun `low tones move the left bars, high tones the right ones`() {
        assertEquals(0, levels.update(tone(60, 100)).indices.maxBy { levels.update(tone(60, 100))[it] })
        val high = AudioLevels(48_000, 1024).update(tone(9_000, 100))
        assertEquals(12, high.indices.maxBy { high[it] })
    }

    @Test
    fun `works for every usual rate and size`() {
        for (rate in listOf(8_000, 44_100, 48_000, 192_000)) for (size in listOf(128, 256, 512, 1024)) {
            val result = AudioLevels(rate, size).update(ByteArray(size) { 50 })
            assertTrue(result.all { it in 0f..1f })
        }
    }

    @Test
    fun `quiet music reaches the top too, once the loud part is over`() {
        levels.update(tone(60, 120))
        val before = levels.update(tone(60, 20))[0]
        repeat(400) { levels.update(tone(60, 20)) }
        assertTrue(before < 1f)
        assertEquals(1f, levels.update(tone(60, 20))[0], 0.01f)
    }

    @Test
    fun `bars fall slowly in silence`() {
        levels.update(tone(60, 100))
        assertEquals(0.88f, levels.update(ByteArray(1024))[0], 0.01f)
        repeat(10) { levels.update(ByteArray(1024)) }
        assertEquals(0f, levels.update(ByteArray(1024))[0], 0f)
    }

    @Test
    fun `louder music lights more in every style`() {
        for (style in MusicStyle.entries) {
            val sums = listOf(0f, 0.5f, 1f).map { level -> MusicGlyph.pixels(style, FloatArray(13) { level }).sum() }
            assertTrue("$style: $sums", sums[0] in 1 until sums[1] && sums[1] < sums[2])
        }
    }
}
