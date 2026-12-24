package io.github.kubaidk.myglyphs.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store() =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "test.preferences_pb") }

    @Test
    fun `defaults`() = runTest {
        assertEquals(AppSettings(), DataStoreSettingsRepository(store()).observe().first())
    }

    @Test
    fun `values are stored, brightness is clamped`() = runTest {
        val repo = DataStoreSettingsRepository(store())
        repo.setBrightnessPercent(3)
        repo.setDefaultVideoFps(15)
        repo.setRulesEnabled(false)
        repo.setChargingAnimation(true)
        repo.setMusicApps(emptySet())
        repo.setVolumeIndicator(true)
        repo.setVolumeLook(VolumeStyle.CUSTOM, "id")

        val settings = repo.observe().first()
        assertEquals(AppSettings.MIN_BRIGHTNESS, settings.brightnessPercent)
        assertEquals(15, settings.defaultVideoFps)
        assertFalse(settings.rulesEnabled)
        assertTrue(settings.chargingAnimation)
        assertEquals(emptySet<String>(), settings.musicApps) // not the same as never chosen
        assertTrue(settings.volumeIndicator)
        assertEquals(VolumeStyle.CUSTOM to "id", settings.volumeStyle to settings.volumeAnimationId)
    }

    @Test
    fun `settings and favourites share one file without interfering`() = runTest {
        val store = store()
        val settings = DataStoreSettingsRepository(store)
        val favorites = DataStoreFavoritesRepository(store)
        favorites.setFavorite("a", true)
        settings.setBrightnessPercent(50)

        assertEquals(listOf("a"), favorites.observe().first())
        assertEquals(50, settings.observe().first().brightnessPercent)
    }
}
