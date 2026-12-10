package io.github.kubaidk.myglyphs.core.video

/** Which video timestamps to take for a clip, and how long each resulting frame lasts. */
object Sampling {

    /** Longest clip that can be converted; keeps memory and extraction time reasonable. */
    const val MAX_CLIP_MS = 30_000L

    val FPS_OPTIONS = listOf(5, 10, 15, 20, 30)

    /**
     * Timestamps in µs from [startMs] (inclusive) to [endMs] (exclusive) at [fps]. Computed
     * from the index, so rounding never accumulates. Always at least one frame.
     */
    fun timestampsUs(startMs: Long, endMs: Long, fps: Int): List<Long> {
        require(fps > 0) { "fps must be positive" }
        require(endMs >= startMs) { "end before start" }
        val count = maxOf(1L, (endMs - startMs) * fps / 1000).toInt()
        return List(count) { i -> startMs * 1000 + i * 1_000_000L / fps }
    }

    fun frameDurationMs(fps: Int): Long = maxOf(1L, 1000L / fps)
}
