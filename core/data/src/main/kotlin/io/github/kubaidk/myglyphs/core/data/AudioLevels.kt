package io.github.kubaidk.myglyphs.core.data

import kotlin.math.hypot
import kotlin.math.pow

/**
 * Turns spectra of the playing sound into [BANDS] levels between 0 and 1, bass first.
 *
 * Every band is compared with its own recent maximum: treble is always much weaker than bass,
 * and quiet songs should move the bars as well.
 *
 * @param captureSize samples per spectrum, i.e. the size of the arrays given to [update]
 */
class AudioLevels(samplingRateHz: Int, captureSize: Int) {

    private val bands: List<IntRange>
    private val peaks = FloatArray(BANDS) { MIN_PEAK }
    private val levels = FloatArray(BANDS)

    init {
        val binHz = samplingRateHz.toDouble() / captureSize
        val lastBin = captureSize / 2 - 1
        var from = 1
        bands = List(BANDS) { band ->
            val endHz = LOWEST_HZ * (HIGHEST_HZ / LOWEST_HZ).pow((band + 1.0) / BANDS)
            val to = (endHz / binHz).toInt().coerceIn(from, maxOf(from, lastBin))
            (from..to).also { from = minOf(to + 1, lastBin) }
        }
    }

    /**
     * @param fft format of android.media.audiofx.Visualizer.getFft: real parts of the first and
     * last bin, then pairs of real and imaginary part
     */
    fun update(fft: ByteArray): FloatArray {
        bands.forEachIndexed { band, bins ->
            val magnitude = bins.maxOf { hypot(fft[2 * it].toFloat(), fft[2 * it + 1].toFloat()) }
            peaks[band] = maxOf(magnitude, peaks[band] * PEAK_DECAY, MIN_PEAK)
            val level = if (magnitude > SILENCE) (magnitude / peaks[band]).pow(CONTRAST) else 0f
            // Up at once, down slowly: otherwise the bars only flicker.
            levels[band] = maxOf(level, levels[band] - FALL)
        }
        return levels.copyOf()
    }

    companion object {
        const val BANDS = 13
        private const val LOWEST_HZ = 50.0
        private const val HIGHEST_HZ = 10_000.0
        private const val SILENCE = 2f
        private const val MIN_PEAK = 10f
        private const val PEAK_DECAY = 0.995f
        private const val CONTRAST = 1.4f
        private const val FALL = 0.12f
    }
}
