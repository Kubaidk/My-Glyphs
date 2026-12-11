package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import java.time.Clock
import java.time.LocalTime
import kotlinx.coroutines.flow.first

/** What happened with a notification; logged by the service (no notification content). */
sealed interface HandleResult {
    data class Ignored(val reason: String) : HandleResult
    data object NoRule : HandleResult
    data class CoolingDown(val ruleId: String) : HandleResult
    data class AnimationMissing(val ruleId: String) : HandleResult
    data class Played(val ruleId: String, val repeats: Int) : HandleResult
}

/**
 * Decides whether a notification plays an animation, and plays it. Plain Kotlin with injected
 * clock, so it is unit-tested without a real NotificationListenerService.
 *
 * @param ownPackage notifications of this app itself are ignored
 * @param cooldownMs after an app triggered an animation, further notifications of the same
 *   app are ignored for this long (chat apps often post or update several at once)
 */
class NotificationHandler(
    private val rules: RuleRepository,
    private val animations: AnimationRepository,
    private val renderer: GlyphRenderer,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val ownPackage: String,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
) {
    private val lastPlayedAt = HashMap<String, Long>()

    suspend fun onPosted(info: NotificationInfo): HandleResult {
        when {
            info.packageName == ownPackage -> return HandleResult.Ignored("own notification")
            info.isOngoing -> return HandleResult.Ignored("ongoing")
            info.isGroupSummary -> return HandleResult.Ignored("group summary")
            info.isForegroundService -> return HandleResult.Ignored("foreground service")
        }
        if (!settings.observe().first().rulesEnabled) return HandleResult.Ignored("rules disabled")
        val now = clock.instant()
        val minuteOfDay = LocalTime.ofInstant(now, clock.zone).let { it.hour * 60 + it.minute }
        val rule = RuleMatcher.match(rules.enabledFor(info.packageName), info, minuteOfDay)
            ?: return HandleResult.NoRule

        val nowMs = now.toEpochMilli()
        synchronized(lastPlayedAt) {
            val last = lastPlayedAt[info.packageName]
            if (last != null && nowMs - last in 0 until cooldownMs) return HandleResult.CoolingDown(rule.id)
            lastPlayedAt[info.packageName] = nowMs
        }

        val saved = animations.get(rule.animationId) ?: return HandleResult.AnimationMissing(rule.id)
        val playback = repeated(saved.animation, rule.repeatCount)
        renderer.play(playback.animation)
        return HandleResult.Played(rule.id, playback.repeats)
    }

    private class Playback(val animation: Animation, val repeats: Int)

    /**
     * One non-looping animation with the frames repeated, instead of several play() calls:
     * each finished play turns the matrix off, which would blink between the passes.
     */
    private fun repeated(animation: Animation, repeatCount: Int): Playback {
        val repeats = repeatCount.coerceIn(1, maxOf(1, Animation.MAX_FRAMES / animation.frames.size))
        val frames = List(repeats) { animation.frames }.flatten()
        return Playback(Animation(frames, loop = false), repeats)
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 5_000L
    }
}
