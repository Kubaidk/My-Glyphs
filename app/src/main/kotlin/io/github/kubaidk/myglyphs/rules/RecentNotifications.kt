package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.NotificationKind
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** An app, channel and kind of a recent notification; no notification content. */
data class RecentSource(
    val packageName: String,
    val channelId: String?,
    val postedAt: Instant,
    val kind: NotificationKind,
)

/**
 * Remembers which apps/channels posted notifications since the app started, so a rule can be
 * created from them (the only practical way to learn a channel id, and it shows which kind the
 * app reports). In memory only.
 */
@Singleton
class RecentNotifications @Inject constructor() {

    private val _sources = MutableStateFlow<List<RecentSource>>(emptyList())

    /** Most recent first, one entry per app + channel + kind. */
    val sources: StateFlow<List<RecentSource>> = _sources.asStateFlow()

    fun record(packageName: String, channelId: String?, postedAt: Instant, kind: NotificationKind) {
        _sources.update { list ->
            val entry = RecentSource(packageName, channelId, postedAt, kind)
            (listOf(entry) + list.filterNot { it.copy(postedAt = postedAt) == entry }).take(MAX_ENTRIES)
        }
    }

    private companion object {
        const val MAX_ENTRIES = 30
    }
}
