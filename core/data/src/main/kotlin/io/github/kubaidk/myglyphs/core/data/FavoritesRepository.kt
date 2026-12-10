package io.github.kubaidk.myglyphs.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Favourite animations for the widget and the Quick Settings tile, in the order they were
 * added. Ids of deleted animations may stay here; callers skip ids they cannot resolve.
 */
interface FavoritesRepository {

    fun observe(): Flow<List<String>>

    suspend fun setFavorite(animationId: String, favorite: Boolean)
}

internal class DataStoreFavoritesRepository(
    private val store: DataStore<Preferences>,
) : FavoritesRepository {

    override fun observe(): Flow<List<String>> =
        store.data.map { prefs -> decode(prefs[KEY]) }.distinctUntilChanged()

    override suspend fun setFavorite(animationId: String, favorite: Boolean) {
        store.edit { prefs ->
            val current = decode(prefs[KEY])
            val updated = when {
                favorite && animationId !in current -> current + animationId
                !favorite -> current - animationId
                else -> current
            }
            prefs[KEY] = updated.joinToString(SEPARATOR)
        }
    }

    private fun decode(value: String?): List<String> =
        value?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()

    private companion object {
        // Ordered list in one string (a string set would lose the order). Ids are UUIDs.
        val KEY = stringPreferencesKey("favorite_animation_ids")
        const val SEPARATOR = ","
    }
}
