package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.NotificationKind

/**
 * Plain facts the listener copies out of a notification (no content), enough to tell
 * messages and calls apart.
 *
 * @param category Notification.category, e.g. "msg" or "call"
 * @param isMessaging the notification uses the (compat) MessagingStyle
 * @param isGroupConversation MessagingStyle says it is a group conversation
 * @param callType Notification.EXTRA_CALL_TYPE of a CallStyle notification, 0 if none
 * @param hasFullScreenIntent it wants to open a full-screen activity, as incoming calls do
 */
data class NotificationTraits(
    val category: String? = null,
    val isMessaging: Boolean = false,
    val isGroupConversation: Boolean = false,
    val callType: Int = CALL_TYPE_NONE,
    val hasFullScreenIntent: Boolean = false,
) {
    companion object {
        // Values of Notification.CallStyle.CALL_TYPE_*, copied so this stays plain Kotlin.
        const val CALL_TYPE_NONE = 0
        const val CALL_TYPE_INCOMING = 1
        const val CALL_TYPE_ONGOING = 2

        const val CATEGORY_CALL = "call"
        const val CATEGORY_MESSAGE = "msg"
    }
}

/** Pure logic: decides the [NotificationKind] from [NotificationTraits]. */
object NotificationClassifier {

    fun kind(traits: NotificationTraits): NotificationKind = when {
        isCall(traits) -> NotificationKind.CALL
        traits.isMessaging || traits.category == NotificationTraits.CATEGORY_MESSAGE ->
            if (traits.isGroupConversation) NotificationKind.GROUP_MESSAGE else NotificationKind.DIRECT_MESSAGE
        else -> NotificationKind.OTHER
    }

    /** A call notification: CallStyle, or the "call" category of apps without CallStyle. */
    private fun isCall(traits: NotificationTraits): Boolean =
        traits.callType != NotificationTraits.CALL_TYPE_NONE || traits.category == NotificationTraits.CATEGORY_CALL

    /**
     * True while an incoming call rings. CallStyle says so directly. Without it, only a "call"
     * notification with a full-screen intent counts: outgoing and answered calls have none.
     */
    fun isRinging(traits: NotificationTraits): Boolean = when (traits.callType) {
        NotificationTraits.CALL_TYPE_INCOMING -> true
        NotificationTraits.CALL_TYPE_NONE ->
            traits.category == NotificationTraits.CATEGORY_CALL && traits.hasFullScreenIntent
        else -> false
    }
}
