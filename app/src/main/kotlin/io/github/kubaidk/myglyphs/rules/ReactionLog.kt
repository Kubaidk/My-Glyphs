package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.NotificationKind
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the user sees about a handled notification. */
enum class ReactionOutcome {
    PLAYED,
    LOOP_REMOVED,
    LOOP_TIMEOUT,
    CALL_ANSWERED,
    CALL_ENDED,
    CALL_LOOKED_AT,
    CALL_STOPPED,
    CALL_TIMEOUT,
    CALL_NOT_RINGING,
    NO_RULE,
    COOLING_DOWN,
    ANIMATION_MISSING,
    RULES_DISABLED,
    GLYPHS_OFF,
    CALL_IN_PROGRESS,
}

/** @param count how many times in a row the same thing happened; [at] is the last time */
data class Reaction(
    val packageName: String,
    val kind: NotificationKind,
    val outcome: ReactionOutcome,
    val at: Instant,
    val count: Int = 1,
)

/**
 * The latest decisions about notifications, so the user can see why an animation did or did not
 * play. In memory only and without any notification content.
 */
@Singleton
class ReactionLog @Inject constructor() {

    private val _reactions = MutableStateFlow<List<Reaction>>(emptyList())

    /** Most recent first. */
    val reactions: StateFlow<List<Reaction>> = _reactions.asStateFlow()

    fun record(packageName: String, kind: NotificationKind, result: HandleResult, at: Instant) {
        val outcome = result.outcome() ?: return
        _reactions.update { list ->
            // Apps like to update a notification many times; that must not push out the rest.
            val last = list.firstOrNull()
                ?.takeIf { it.packageName == packageName && it.kind == kind && it.outcome == outcome }
            val entry = Reaction(packageName, kind, outcome, at, count = (last?.count ?: 0) + 1)
            (listOf(entry) + if (last == null) list else list.drop(1)).take(MAX_ENTRIES)
        }
    }

    /** Null for things that never play and would only be noise, e.g. a music player's controls. */
    private fun HandleResult.outcome(): ReactionOutcome? = when (this) {
        is HandleResult.Played -> ReactionOutcome.PLAYED
        is HandleResult.Looped -> when (end) {
            RingEnd.LOOKED_AT -> ReactionOutcome.CALL_LOOKED_AT
            RingEnd.REMOVED -> ReactionOutcome.LOOP_REMOVED
            RingEnd.TIMEOUT -> ReactionOutcome.LOOP_TIMEOUT
            RingEnd.REPLACED, RingEnd.ANSWERED -> ReactionOutcome.CALL_STOPPED
        }
        is HandleResult.Rang -> when (end) {
            RingEnd.ANSWERED -> ReactionOutcome.CALL_ANSWERED
            RingEnd.REMOVED -> ReactionOutcome.CALL_ENDED
            RingEnd.LOOKED_AT -> ReactionOutcome.CALL_LOOKED_AT
            RingEnd.REPLACED -> ReactionOutcome.CALL_STOPPED
            RingEnd.TIMEOUT -> ReactionOutcome.CALL_TIMEOUT
        }
        HandleResult.NoRule -> ReactionOutcome.NO_RULE
        is HandleResult.CoolingDown -> ReactionOutcome.COOLING_DOWN
        is HandleResult.AnimationMissing -> ReactionOutcome.ANIMATION_MISSING
        is HandleResult.Ignored -> when (reason) {
            IgnoreReason.RULES_DISABLED -> ReactionOutcome.RULES_DISABLED
            IgnoreReason.GLYPHS_OFF -> ReactionOutcome.GLYPHS_OFF
            IgnoreReason.CALL_IN_PROGRESS -> ReactionOutcome.CALL_IN_PROGRESS
            IgnoreReason.CALL_NOT_RINGING -> ReactionOutcome.CALL_NOT_RINGING
            else -> null
        }
    }

    private companion object {
        const val MAX_ENTRIES = 15
    }
}
