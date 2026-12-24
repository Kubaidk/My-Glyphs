package io.github.kubaidk.myglyphs.music

import android.media.audiofx.Visualizer
import android.util.Log
import javax.inject.Inject

/** Spectrum of what the phone is playing right now. */
interface AudioCapture : AutoCloseable {
    val samplingRateHz: Int
    val size: Int

    /** Fills [fft] (of [size]), see [Visualizer.getFft]. */
    fun read(fft: ByteArray)

    fun interface Factory {
        /** @throws RuntimeException if the phone does not allow it */
        fun open(): AudioCapture
    }
}

/**
 * Android's visualizer of the global output: works with headphones and records nothing, but
 * Android guards it with the microphone permission all the same.
 */
class VisualizerCapture private constructor(private val visualizer: Visualizer) : AudioCapture {

    override val samplingRateHz = visualizer.samplingRate / 1000 // reported in mHz
    override val size = visualizer.captureSize

    override fun read(fft: ByteArray) {
        val status = visualizer.getFft(fft)
        check(status == Visualizer.SUCCESS) { "Visualizer.getFft returned $status" }
    }

    override fun close() {
        runCatching { visualizer.enabled = false }
        visualizer.release()
    }

    class Factory @Inject constructor() : AudioCapture.Factory {
        override fun open(): AudioCapture {
            val visualizer = Visualizer(OUTPUT_MIX)
            try {
                visualizer.captureSize = Visualizer.getCaptureSizeRange()[1]
                // Independent of the volume the user has set.
                visualizer.scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                val status = visualizer.setEnabled(true)
                check(status == Visualizer.SUCCESS) { "Visualizer.setEnabled returned $status" }
                return VisualizerCapture(visualizer).also {
                    Log.i(TAG, "capturing ${it.size} samples at ${it.samplingRateHz} Hz")
                }
            } catch (e: RuntimeException) {
                visualizer.release()
                throw e
            }
        }
    }

    private companion object {
        const val TAG = "MusicGlyph"
        const val OUTPUT_MIX = 0
    }
}
