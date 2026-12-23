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

    /** A frame to take from the source and how long it lasts in the result. */
    data class Sample(val timeUs: Long, val durationMs: Long)

    /** [timestampsUs] with the matching frame length. */
    fun atFps(startMs: Long, endMs: Long, fps: Int): List<Sample> =
        timestampsUs(startMs, endMs, fps).map { Sample(it, frameDurationMs(fps)) }

    /**
     * Frames of a source with its own timing that start in [startMs] (inclusive) to [endMs]
     * (exclusive), or the one shown at [startMs] if none does.
     */
    fun ownFrames(durationsMs: List<Long>, startMs: Long, endMs: Long): List<Sample> {
        var time = 0L
        val all = durationsMs.map { duration -> Sample(time * 1000, duration).also { time += duration } }
        return all.filter { it.timeUs in startMs * 1000 until endMs * 1000 }
            .ifEmpty { listOf(all.last { it.timeUs <= startMs * 1000 }) }
    }

    fun frameDurationMs(fps: Int): Long = maxOf(1L, 1000L / fps)
}
