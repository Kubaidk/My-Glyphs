package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.NotificationRule

/**
 * What the listener service hands over about a notification. Title and text are used for
 * keyword matching only and are never stored or logged.
 */
data class NotificationInfo(
    val key: String,
    val packageName: String,
    val channelId: String?,
    val title: String?,
    val text: String?,
    val isOngoing: Boolean = false,
    val isGroupSummary: Boolean = false,
    val isForegroundService: Boolean = false,
)

/** Picks the rule for a notification. Pure logic, see [NotificationHandler] for the side effects. */
object RuleMatcher {

    /**
     * The enabled, matching rule with the highest priority (ties: lowest id, so the result is
     * stable), or null.
     *
     * @param minuteOfDay local time in minutes after midnight, for quiet hours
     */
    fun match(rules: List<NotificationRule>, info: NotificationInfo, minuteOfDay: Int): NotificationRule? =
        rules.asSequence()
            .filter { it.enabled && it.packageName == info.packageName }
            .filter { it.channelId == null || it.channelId == info.channelId }
            .filter { rule -> rule.keyword?.let { info.contains(it) } ?: true }
            .filter { !isQuiet(it, minuteOfDay) }
            .sortedWith(compareByDescending<NotificationRule> { it.priority }.thenBy { it.id })
            .firstOrNull()

    private fun NotificationInfo.contains(keyword: String): Boolean =
        title?.contains(keyword, ignoreCase = true) == true || text?.contains(keyword, ignoreCase = true) == true

    /**
     * Quiet hours are [start, end). An end before the start wraps over midnight (22:00–07:00).
     * Start == end is an empty window, i.e. never quiet.
     */
    fun isQuiet(rule: NotificationRule, minuteOfDay: Int): Boolean {
        val start = rule.quietStartMinute ?: return false
        val end = rule.quietEndMinute ?: return false
        return when {
            start == end -> false
            start < end -> minuteOfDay in start until end
            else -> minuteOfDay >= start || minuteOfDay < end
        }
    }
}
