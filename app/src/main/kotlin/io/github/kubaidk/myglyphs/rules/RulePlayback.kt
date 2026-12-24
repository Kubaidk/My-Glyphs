package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.Animation

/** @param repeats how many passes [animation] really contains */
class RulePlayback(val animation: Animation, val repeats: Int)

/**
 * One non-looping animation with the frames repeated, instead of several play() calls: each
 * finished play turns the matrix off, which would blink between the passes. The special counts
 * (until opened, reminders) give a single pass.
 */
fun repeated(animation: Animation, repeatCount: Int): RulePlayback {
    val repeats = repeatCount.coerceIn(1, maxOf(1, Animation.MAX_FRAMES / animation.frames.size))
    val frames = List(repeats) { animation.frames }.flatten()
    return RulePlayback(Animation(frames, loop = false), repeats)
}
