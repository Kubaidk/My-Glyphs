package io.github.kubaidk.myglyphs.share

import android.content.Intent
import android.net.Uri

/** Something another app sent here with its Share button. */
sealed interface SharedContent {
    /** A GIF or video to convert. */
    data class Media(val uri: String) : SharedContent

    /** An exported animation (.myglyphs.json) for the library. */
    data class AnimationFile(val uri: String) : SharedContent

    companion object {
        /** Plain values instead of an Intent, so it is testable on the JVM. */
        fun of(action: String?, mimeType: String?, uri: String?): SharedContent? {
            // Only content: uris carry the sender's permission; a file: uri could name any path.
            if (action != ACTION_SEND || uri == null || !uri.startsWith("content://")) return null
            return when {
                mimeType == "image/gif" || mimeType?.startsWith("video/") == true -> Media(uri)
                mimeType == "application/json" -> AnimationFile(uri)
                else -> null
            }
        }

        private const val ACTION_SEND = "android.intent.action.SEND"
    }
}

fun Intent.sharedContent(): SharedContent? =
    SharedContent.of(action, type, getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)?.toString())
