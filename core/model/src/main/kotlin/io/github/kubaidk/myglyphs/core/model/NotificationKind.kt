package io.github.kubaidk.myglyphs.core.model

/**
 * What a notification is about, as far as Android tells us (conversation style, call style,
 * category). A rule with [ANY] matches every kind; a notification is never [ANY].
 */
enum class NotificationKind {
    ANY,

    /** A one-to-one conversation (DM). */
    DIRECT_MESSAGE,

    /** A conversation with several people. */
    GROUP_MESSAGE,

    /** An incoming call that is ringing. */
    CALL,

    /** Anything else: likes, follows, news, reminders… */
    OTHER,
}
