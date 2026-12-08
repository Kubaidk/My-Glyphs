package io.github.kubaidk.myglyphs.core.model

/**
 * Minimal animation model for Phase 0. Phase 2 adds id, name, serialization and the
 * format `version` field.
 */
data class Animation(
    val frames: List<Frame>,
    val loop: Boolean = false,
) {
    init {
        require(frames.isNotEmpty()) { "Animation needs at least one frame" }
    }
}
