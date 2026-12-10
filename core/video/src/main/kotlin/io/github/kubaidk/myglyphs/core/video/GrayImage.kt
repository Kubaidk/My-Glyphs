package io.github.kubaidk.myglyphs.core.video

/** 8-bit grayscale image, row-major. Small on purpose: one decoded and downscaled video frame. */
class GrayImage(val width: Int, val height: Int, private val pixels: ByteArray) {

    init {
        require(width > 0 && height > 0) { "Image must not be empty" }
        require(pixels.size == width * height) { "Expected ${width * height} pixels, got ${pixels.size}" }
    }

    /** Luminance 0–255. */
    operator fun get(x: Int, y: Int): Int = pixels[y * width + x].toInt() and 0xFF

    companion object {
        fun of(width: Int, height: Int, luminance: (x: Int, y: Int) -> Int) = GrayImage(
            width,
            height,
            ByteArray(width * height) { i -> luminance(i % width, i / width).coerceIn(0, 255).toByte() },
        )
    }
}
