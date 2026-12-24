package io.github.kubaidk.myglyphs.music

import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.rules.AppCatalog
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Apps whose sound counts as music: music players until the user chooses differently. */
class MusicApps @Inject constructor(
    private val settings: SettingsRepository,
    private val catalog: AppCatalog,
) {
    fun chosen(): Flow<Set<String>> = settings.observe()
        .map { it.musicApps }
        .distinctUntilChanged()
        .map { it ?: catalog.musicPlayers() }
        .flowOn(Dispatchers.Default)

    suspend fun setChosen(packageName: String, isChosen: Boolean) {
        val current = chosen().first()
        settings.setMusicApps(if (isChosen) current + packageName else current - packageName)
    }
}
