package io.github.kubaidk.myglyphs.core.video

/** ITU-R BT.601 luma of an RGB colour, in integers. */
internal fun luma(r: Int, g: Int, b: Int): Int = (299 * r + 587 * g + 114 * b) / 1000

/**
 * This image with its long side close to [side]: larger ones are averaged down, small ones
 * enlarged by a whole number without smoothing, so pixel art keeps its sharp edges.
 */
internal fun GrayImage.scaledTo(side: Int): GrayImage {
    val long = maxOf(width, height)
    if (long <= side) {
        val factor = side / long
        if (factor == 1) return this
        return GrayImage.of(width * factor, height * factor) { x, y -> this[x / factor, y / factor] }
    }
    val w = maxOf(1, width * side / long)
    val h = maxOf(1, height * side / long)
    return GrayImage.of(w, h) { x, y ->
        val x0 = x * width / w
        val y0 = y * height / h
        val x1 = maxOf(x0 + 1, (x + 1) * width / w)
        val y1 = maxOf(y0 + 1, (y + 1) * height / h)
        var sum = 0
        for (sy in y0 until y1) for (sx in x0 until x1) sum += this[sx, sy]
        sum / ((x1 - x0) * (y1 - y0))
    }
}
