package io.github.kubaidk.myglyphs.core.video

/** How the continuous brightness of a cell is turned into LED values. */
enum class ToneMode {
    /** Full 0–255 range (the raw format confirmed on the phone). */
    GRAYSCALE,

    /** Every LED either fully on or off. */
    THRESHOLD,

    /** Bayer pattern dithering to [ConversionSettings.levels]; stable between video frames. */
    ORDERED_DITHER,

    /** Floyd–Steinberg dithering; finer, but the pattern changes from frame to frame. */
    ERROR_DIFFUSION,
}

/**
 * Settings of the video → matrix conversion. All values are clamped by [FrameConverter], so a
 * UI slider slightly out of range can never break the conversion.
 *
 * @param centerX horizontal centre of the square crop, 0 = left edge, 1 = right edge
 * @param centerY vertical centre of the square crop, 0 = top, 1 = bottom
 * @param zoom 1 = the largest square that fits the video, 2 = half of its side, ...; below 1 the
 *   square is larger than the video and the part outside stays dark
 * @param brightness added after contrast, -1..1
 * @param contrast multiplies the distance from middle gray, 0..[MAX_CONTRAST]
 * @param gamma exponent applied to 0..1 values; below 1 brightens dark areas
 * @param levels number of brightness levels for the dither modes, 2..[MAX_LEVELS]
 * @param threshold cut-off for [ToneMode.THRESHOLD], 0..1
 * @param isolateSubject light up what differs from the background instead of what is bright; on
 *   13×13 a lit background hides everything in front of it
 * @param autoLevels stretch the brightness of the clip to the full range
 * @param sharpness emphasises edges after downscaling, 0..[MAX_SHARPNESS]
 */
data class ConversionSettings(
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val zoom: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val gamma: Float = 1f,
    val invert: Boolean = false,
    val mode: ToneMode = ToneMode.GRAYSCALE,
    val levels: Int = 4,
    val threshold: Float = 0.5f,
    val isolateSubject: Boolean = false,
    val autoLevels: Boolean = false,
    val sharpness: Float = 0f,
) {
    companion object {
        const val MIN_ZOOM = 0.5f
        const val MAX_ZOOM = 6f
        const val MAX_CONTRAST = 4f
        const val MIN_GAMMA = 0.2f
        const val MAX_GAMMA = 5f
        const val MAX_LEVELS = 16
        const val MAX_SHARPNESS = 2f

        /** Starting point for new clips; chosen by eye on sample GIFs. */
        val AUTO = ConversionSettings(isolateSubject = true, autoLevels = true, sharpness = 0.6f, gamma = 1.2f)
    }
}
