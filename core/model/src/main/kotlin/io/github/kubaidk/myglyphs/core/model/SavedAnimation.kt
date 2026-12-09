package io.github.kubaidk.myglyphs.core.model

import java.time.Instant

/**
 * An animation in the user's library. The playable part ([animation]) is kept separate, so
 * renderers and the video pipeline never need to know about ids or names.
 */
data class SavedAnimation(
    val id: String,
    val name: String,
    val animation: Animation,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    init {
        require(name.isNotBlank()) { "Name must not be blank" }
        require(name.length <= MAX_NAME_LENGTH) { "Name is longer than $MAX_NAME_LENGTH" }
    }

    val frameCount: Int get() = animation.frames.size

    /** Length of one pass through all frames. */
    val durationMs: Long get() = animation.frames.sumOf { it.durationMs }

    companion object {
        const val MAX_NAME_LENGTH = 60
    }
}
