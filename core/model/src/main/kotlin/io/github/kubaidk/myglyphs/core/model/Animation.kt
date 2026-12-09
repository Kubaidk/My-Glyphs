package io.github.kubaidk.myglyphs.core.model

/**
 * Playable content: frames plus loop setting. Library metadata (id, name, dates) lives in
 * [SavedAnimation].
 */
data class Animation(
    val frames: List<Frame>,
    val loop: Boolean = false,
) {
    init {
        require(frames.isNotEmpty()) { "Animation needs at least one frame" }
        require(frames.size <= MAX_FRAMES) { "Animation has ${frames.size} frames, max is $MAX_FRAMES" }
    }

    companion object {
        /**
         * Keeps one stored animation well below Android's ~2 MB limit for reading a database
         * row (5000 frames ≈ 0.9 MB) – about 2.5 minutes at 30 fps.
         */
        const val MAX_FRAMES = 5000
    }
}
