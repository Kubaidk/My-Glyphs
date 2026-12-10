package io.github.kubaidk.myglyphs.rules

import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** An app + channel that recently posted a notification; no notification content. */
data class RecentSource(val packageName: String, val channelId: String?, val postedAt: Instant)

/**
 * Remembers which apps/channels posted notifications since the app started, so a rule can be
 * created from them (the only practical way to learn a channel id). In memory only.
 */
@Singleton
class RecentNotifications @Inject constructor() {

    private val _sources = MutableStateFlow<List<RecentSource>>(emptyList())

    /** Most recent first, one entry per app + channel. */
    val sources: StateFlow<List<RecentSource>> = _sources.asStateFlow()

    fun record(packageName: String, channelId: String?, postedAt: Instant) {
        _sources.update { list ->
            val entry = RecentSource(packageName, channelId, postedAt)
            (listOf(entry) + list.filterNot { it.packageName == packageName && it.channelId == channelId })
                .take(MAX_ENTRIES)
        }
    }

    private companion object {
        const val MAX_ENTRIES = 30
    }
}
