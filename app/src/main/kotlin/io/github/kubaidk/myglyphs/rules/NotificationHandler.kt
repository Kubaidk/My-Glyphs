package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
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

    /** Looped, or kept reminding, until the user opened the phone or something else ended it. */
    data class Looped(val ruleId: String, val end: RingEnd) : HandleResult
    data class Rang(val ruleId: String, val end: RingEnd) : HandleResult
}

/** Why a notification was not even matched against the rules. */
enum class IgnoreReason {
    OWN_NOTIFICATION,
    ONGOING,
    GROUP_SUMMARY,
    FOREGROUND_SERVICE,
    RULES_DISABLED,

    /** Turned off in the phone's settings, nothing would light up. */
    GLYPHS_OFF,

    /** Another notification came while a call was ringing. */
    CALL_IN_PROGRESS,

    /** Outgoing or answered call. */
    CALL_NOT_RINGING,

    /** The app updated the notification of the ringing call. */
    ALREADY_RINGING,

    /** The user already looked at the phone, or the time limit passed. */
    CALL_ALREADY_HANDLED,
}

/** Why the looping animation of a call or another notification ended. */
enum class RingEnd { ANSWERED, REMOVED, LOOKED_AT, REPLACED, TIMEOUT }

/**
 * Decides whether a notification plays an animation, and plays it. Plain Kotlin with injected
 * clock, so it is unit-tested without a real NotificationListenerService.
 *
 * @param phoneUse tells when the screen turns on; not used for calls, which turn it on themselves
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
    private val phoneUse: PhoneUse,
    private val glyphSwitch: GlyphSwitch,
    private val reminderTimer: ReminderTimer,
    private val clock: Clock,
    private val ownPackage: String,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
) {
    private class Ringing(val key: String, val end: CompletableDeferred<RingEnd> = CompletableDeferred())

    private val lock = Any()
    private val lastPlayedAt = HashMap<String, Long>()
    private var ringing: Ringing? = null
    private val turns = PlaybackTurns(renderer)

    /** A notification whose animation is playing or waiting for its turn. */
    private class Active(
        val key: String,
        val ruleId: String,
        val loops: Boolean,
        val end: CompletableDeferred<RingEnd> = CompletableDeferred(),
    )

    private val active = mutableListOf<Active>()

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
        if (glyphSwitch.isOn() == false) return HandleResult.Ignored(IgnoreReason.GLYPHS_OFF)

        val nowMs = clock.instant().toEpochMilli()
        synchronized(lock) {
            val last = lastPlayedAt[rule.id]
            if (last != null && nowMs - last in 0 until cooldownMs) return HandleResult.CoolingDown(rule.id)
            lastPlayedAt[rule.id] = nowMs
        }

        val saved = animations.get(rule.animationId) ?: return HandleResult.AnimationMissing(rule.id)
        // With the screen on there would be no "opening the phone" to end the loop or reminders.
        val inUse = phoneUse.isInUse
        val loops = rule.repeatsUntilOpened && !inUse
        val reminds = rule.remindsUntilOpened && !inUse
        val playback = repeated(saved.animation, rule.repeatCount)
        val current = Active(info.key, rule.id, loops)
        synchronized(lock) {
            // One loop or series of reminders per rule, however many messages are waiting.
            if (reminds || loops) active.filter { it.ruleId == rule.id }.forEach { it.end.complete(RingEnd.REPLACED) }
            active += current
        }
        try {
            if (reminds) return HandleResult.Looped(rule.id, remind(rule, playback.animation, current.end))
            val end = playUntilEnd(current.end, MAX_LOOP_MS, { lookDetector.awaitLook() }, { phoneUse.awaitScreenOn() }) {
                if (loops) {
                    turns.loop(saved.animation, isOver = { current.end.isCompleted }, onStoppedElsewhere = ::endAllLoops)
                } else {
                    turns.playOnce(playback.animation)
                }
            }
            return if (loops) HandleResult.Looped(rule.id, end) else HandleResult.Played(rule.id, playback.repeats)
        } finally {
            synchronized(lock) { active -= current }
        }
    }

    /** The user started or stopped something in the app: no waiting loop may take over again. */
    private fun endAllLoops() {
        synchronized(lock) { active.filter { it.loops }.forEach { it.end.complete(RingEnd.REPLACED) } }
    }

    /**
     * The notification is gone: dismissed or read elsewhere, or a call that was still ringing was
     * declined, missed or answered.
     */
    fun onRemoved(key: String) {
        synchronized(lock) {
            finishedCalls.remove(key)
            ringing?.takeIf { it.key == key }?.end?.complete(RingEnd.REMOVED)
            active.filter { it.key == key }.forEach {
                it.end.complete(RingEnd.REMOVED)
                // Some apps remove a notification and post it again; the new one has to play.
                lastPlayedAt.remove(it.ruleId)
            }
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
            if (glyphSwitch.isOn() == false) return HandleResult.Ignored(IgnoreReason.GLYPHS_OFF)
            val saved = animations.get(rule.animationId) ?: return HandleResult.AnimationMissing(rule.id)
            turns.isPaused.value = true
            val end = playUntilEnd(call.end, MAX_RING_MS, { lookDetector.awaitLook() }) {
                renderer.play(saved.animation.copy(loop = true))
            }
            // After a removal the same key may belong to the next call.
            if (end != RingEnd.REMOVED) synchronized(lock) { finishedCalls += info.key }
            return HandleResult.Rang(rule.id, end)
        } finally {
            synchronized(lock) { ringing = null }
            turns.isPaused.value = false
        }
    }

    /** Runs [play] until it returns, [end] is completed, one of [seen] returns, or a time limit. */
    private suspend fun playUntilEnd(
        end: CompletableDeferred<RingEnd>,
        maxMs: Long,
        vararg seen: suspend () -> Unit,
        play: suspend () -> Unit,
    ): RingEnd = coroutineScope {
        val watchers = seen.map { awaitSeen ->
            launch {
                awaitSeen()
                end.complete(RingEnd.LOOKED_AT)
            }
        }
        val playback = launch {
            play()
            end.complete(RingEnd.REPLACED) // finished, or stopped or replaced from elsewhere
        }
        val result = withTimeoutOrNull(maxMs) { end.await() } ?: RingEnd.TIMEOUT
        watchers.forEach { it.cancel() }
        playback.cancelAndJoin() // cancelling the caller of play() turns the matrix off
        result
    }

    /** Plays [animation] now and then every [REMINDER_INTERVAL_MS] until [end] is completed. */
    private suspend fun remind(
        rule: NotificationRule,
        animation: Animation,
        end: CompletableDeferred<RingEnd>,
    ): RingEnd = coroutineScope {
        val screen = launch {
            phoneUse.awaitScreenOn()
            end.complete(RingEnd.LOOKED_AT)
        }
        val reminders = launch {
            turns.playOnce(animation)
            repeat(MAX_REMINDERS) {
                reminderTimer.await(REMINDER_INTERVAL_MS)
                // The rule may have been switched off or deleted since.
                val isActive = settings.observe().first().rulesEnabled && rules.get(rule.id)?.enabled == true
                if (!isActive) {
                    end.complete(RingEnd.REPLACED)
                    return@launch
                }
                // Wait for a turn among notifications, but never interrupt the app, widget or a call.
                val skip = (renderer.state.value is PlaybackState.Playing && !turns.isTaken) ||
                    RuleMatcher.isQuiet(rule, minuteOfDay()) ||
                    glyphSwitch.isOn() == false
                if (!skip) turns.playOnce(animation)
            }
            end.complete(RingEnd.TIMEOUT)
        }
        val result = end.await()
        screen.cancel()
        reminders.cancelAndJoin()
        result
    }

    private fun minuteOfDay(): Int = LocalTime.ofInstant(clock.instant(), clock.zone).let { it.hour * 60 + it.minute }

    private suspend fun matchingRule(info: NotificationInfo): NotificationRule? =
        RuleMatcher.match(rules.enabledFor(info.packageName), info, minuteOfDay())

    companion object {
        const val DEFAULT_COOLDOWN_MS = 5_000L

        /** Safety net in case the app never updates or removes its call notification. */
        const val MAX_RING_MS = 60_000L

        /** The phone stays awake while playing, so a forgotten one must not lose its battery. */
        const val MAX_LOOP_MS = 30 * 60_000L

        /** Android does not wake an idle phone much more often than this. */
        const val REMINDER_INTERVAL_MS = 10 * 60_000L

        /** About eight hours. */
        const val MAX_REMINDERS = 48
    }
}
