package io.github.kubaidk.myglyphs.core.model

/**
 * "When app [packageName] posts a notification, play animation [animationId]."
 *
 * @param channelId only notifications of this channel, null = any channel
 * @param keyword only notifications whose title or text contains it (case-insensitive)
 * @param priority when several rules match, the highest priority wins
 * @param repeatCount how many times the animation is played, 1..[MAX_REPEAT],
 *   [REPEAT_UNTIL_OPENED] or [REMIND_UNTIL_OPENED]
 * @param quietStartMinute start of quiet hours in minutes after midnight (local time), or null
 * @param quietEndMinute end of quiet hours (exclusive); may be before the start (over midnight)
 * @param kind only this kind of notification, e.g. direct messages
 * @param sender only messages/calls from a person whose name contains it (case-insensitive)
 */
data class NotificationRule(
    val id: String,
    val packageName: String,
    val animationId: String,
    val channelId: String? = null,
    val keyword: String? = null,
    val priority: Int = 0,
    val repeatCount: Int = 1,
    val quietStartMinute: Int? = null,
    val quietEndMinute: Int? = null,
    val enabled: Boolean = true,
    val kind: NotificationKind = NotificationKind.ANY,
    val sender: String? = null,
) {
    init {
        require(packageName.isNotBlank()) { "Package must not be blank" }
        require(animationId.isNotBlank()) { "Animation must be set" }
        require(repeatCount in REMIND_UNTIL_OPENED..MAX_REPEAT) { "Repeat count must be in -1..$MAX_REPEAT" }
        require(priority in MIN_PRIORITY..MAX_PRIORITY) { "Priority must be in $MIN_PRIORITY..$MAX_PRIORITY" }
        require((quietStartMinute == null) == (quietEndMinute == null)) { "Quiet hours need start and end" }
        quietStartMinute?.let { require(it in 0 until MINUTES_PER_DAY) { "Invalid quiet hours start" } }
        quietEndMinute?.let { require(it in 0 until MINUTES_PER_DAY) { "Invalid quiet hours end" } }
        require(keyword == null || keyword.isNotBlank()) { "Keyword must be null or not blank" }
        require(sender == null || sender.isNotBlank()) { "Sender must be null or not blank" }
    }

    val hasQuietHours: Boolean get() = quietStartMinute != null
    val repeatsUntilOpened: Boolean get() = repeatCount == REPEAT_UNTIL_OPENED
    val remindsUntilOpened: Boolean get() = repeatCount == REMIND_UNTIL_OPENED

    companion object {
        const val MAX_REPEAT = 10

        /** Loops until the user opens the phone; a count of 0 needs no extra database column. */
        const val REPEAT_UNTIL_OPENED = 0

        /** Plays once and again every few minutes until the user opens the phone. */
        const val REMIND_UNTIL_OPENED = -1
        const val MIN_PRIORITY = -10
        const val MAX_PRIORITY = 10
        const val MINUTES_PER_DAY = 24 * 60
    }
}
