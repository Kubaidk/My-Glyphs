package io.github.kubaidk.myglyphs.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FavoritesRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.repository() = DataStoreFavoritesRepository(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "test.preferences_pb") },
    )

    @Test
    fun `empty by default`() = runTest {
        assertEquals(emptyList<String>(), repository().observe().first())
    }

    @Test
    fun `keeps the order of adding, without duplicates`() = runTest {
        val repo = repository()
        repo.setFavorite("b", true)
        repo.setFavorite("a", true)
        repo.setFavorite("b", true)
        assertEquals(listOf("b", "a"), repo.observe().first())
    }

    @Test
    fun `removing a favourite`() = runTest {
        val repo = repository()
        repo.setFavorite("a", true)
        repo.setFavorite("b", true)
        repo.setFavorite("a", false)
        repo.setFavorite("missing", false)
        assertEquals(listOf("b"), repo.observe().first())
    }
}
