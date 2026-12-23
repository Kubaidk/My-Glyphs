package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import java.time.Clock
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What happened with a notification; logged by the service (no notification content). */
sealed interface HandleResult {
    data class Ignored(val reason: IgnoreReason) : HandleResult
    data object NoRule : HandleResult
    data class CoolingDown(val ruleId: String) : HandleResult
    data class AnimationMissing(val ruleId: String) : HandleResult
    data class Played(val ruleId: String, val repeats: Int) : HandleResult
    data class Rang(val ruleId: String, val end: RingEnd) : HandleResult
}

/** Why a notification was not even matched against the rules. */
enum class IgnoreReason {
    OWN_NOTIFICATION,
    ONGOING,
    GROUP_SUMMARY,
    FOREGROUND_SERVICE,
    RULES_DISABLED,

    /** Another notification came while a call was ringing. */
    CALL_IN_PROGRESS,

    /** Outgoing or answered call. */
    CALL_NOT_RINGING,

    /** The app updated the notification of the ringing call. */
    ALREADY_RINGING,

    /** The user already looked at the phone, or the time limit passed. */
    CALL_ALREADY_HANDLED,
}

/** Why the animation of an incoming call ended. */
enum class RingEnd { ANSWERED, REMOVED, LOOKED_AT, REPLACED, TIMEOUT }

/**
 * Decides whether a notification plays an animation, and plays it. Plain Kotlin with injected
 * clock, so it is unit-tested without a real NotificationListenerService.
 *
 * @param ownPackage notifications of this app itself are ignored
 * @param cooldownMs after a rule played, further notifications matching it are ignored for this
 *   long (chat apps often post or update several at once)
 */
class NotificationHandler(
    private val rules: RuleRepository,
    private val animations: AnimationRepository,
    private val renderer: GlyphRenderer,
    private val settings: SettingsRepository,
    private val lookDetector: LookDetector,
    private val clock: Clock,
    private val ownPackage: String,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
) {
    private class Ringing(val key: String, val end: CompletableDeferred<RingEnd> = CompletableDeferred())

    private val lock = Any()
    private val lastPlayedAt = HashMap<String, Long>()
    private var ringing: Ringing? = null

    /** Calls that already played: apps update the notification while it rings. */
    private val finishedCalls = HashSet<String>()

    /**
     * Calls are registered before the first suspension point, so if the service starts this
     * undispatched, a quick [onRemoved] cannot get ahead of it.
     */
    suspend fun onPosted(info: NotificationInfo): HandleResult {
        if (info.packageName == ownPackage) return HandleResult.Ignored(IgnoreReason.OWN_NOTIFICATION)
        if (info.kind == NotificationKind.CALL) return onCall(info)
        when {
            info.isOngoing -> return HandleResult.Ignored(IgnoreReason.ONGOING)
            info.isGroupSummary -> return HandleResult.Ignored(IgnoreReason.GROUP_SUMMARY)
            info.isForegroundService -> return HandleResult.Ignored(IgnoreReason.FOREGROUND_SERVICE)
            synchronized(lock) { ringing != null } -> return HandleResult.Ignored(IgnoreReason.CALL_IN_PROGRESS)
        }
        if (!settings.observe().first().rulesEnabled) return HandleResult.Ignored(IgnoreReason.RULES_DISABLED)
        val rule = matchingRule(info) ?: return HandleResult.NoRule

        val nowMs = clock.instant().toEpochMilli()
        synchronized(lock) {
            val last = lastPlayedAt[rule.id]
            if (last != null && nowMs - last in 0 until cooldownMs) return HandleResult.CoolingDown(rule.id)
            lastPlayedAt[rule.id] = nowMs
        }

        val saved = animations.get(rule.animationId) ?: return HandleResult.AnimationMissing(rule.id)
        val playback = repeated(saved.animation, rule.repeatCount)
        renderer.play(playback.animation)
        return HandleResult.Played(rule.id, playback.repeats)
    }

    /** The notification is gone; a call that was still ringing was declined, missed or answered. */
    fun onRemoved(key: String) {
        synchronized(lock) {
            finishedCalls.remove(key)
            ringing?.takeIf { it.key == key }?.end?.complete(RingEnd.REMOVED)
        }
    }

    private suspend fun onCall(info: NotificationInfo): HandleResult {
        val call = synchronized(lock) {
            val current = ringing
            when {
                !info.isRinging -> {
                    current?.takeIf { it.key == info.key }?.end?.complete(RingEnd.ANSWERED)
                    return HandleResult.Ignored(IgnoreReason.CALL_NOT_RINGING)
                }
                current != null -> return HandleResult.Ignored(IgnoreReason.ALREADY_RINGING)
                info.key in finishedCalls -> return HandleResult.Ignored(IgnoreReason.CALL_ALREADY_HANDLED)
            }
            Ringing(info.key).also { ringing = it }
        }
        try {
            if (!settings.observe().first().rulesEnabled) return HandleResult.Ignored(IgnoreReason.RULES_DISABLED)
            val rule = matchingRule(info) ?: return HandleResult.NoRule
            val saved = animations.get(rule.animationId) ?: return HandleResult.AnimationMissing(rule.id)
            val end = ring(call, saved.animation.copy(loop = true))
            // After a removal the same key may belong to the next call.
            if (end != RingEnd.REMOVED) synchronized(lock) { finishedCalls += info.key }
            return HandleResult.Rang(rule.id, end)
        } finally {
            synchronized(lock) { ringing = null }
        }
    }

    /** Loops [animation] until the call ends, the user looks at the phone, or a time limit. */
    private suspend fun ring(call: Ringing, animation: Animation): RingEnd = coroutineScope {
        val playback = launch {
            renderer.play(animation)
            call.end.complete(RingEnd.REPLACED) // stopped or replaced from the app, widget or tile
        }
        val look = launch {
            lookDetector.awaitLook()
            call.end.complete(RingEnd.LOOKED_AT)
        }
        val end = withTimeoutOrNull(MAX_RING_MS) { call.end.await() } ?: RingEnd.TIMEOUT
        look.cancel()
        playback.cancelAndJoin() // cancelling the caller of play() turns the matrix off
        end
    }

    private suspend fun matchingRule(info: NotificationInfo): NotificationRule? {
        val minuteOfDay = LocalTime.ofInstant(clock.instant(), clock.zone).let { it.hour * 60 + it.minute }
        return RuleMatcher.match(rules.enabledFor(info.packageName), info, minuteOfDay)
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

        /** Safety net in case the app never updates or removes its call notification. */
        const val MAX_RING_MS = 60_000L
    }
}
