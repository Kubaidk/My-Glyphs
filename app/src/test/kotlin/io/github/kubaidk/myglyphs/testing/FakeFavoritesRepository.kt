package io.github.kubaidk.myglyphs.testing

import io.github.kubaidk.myglyphs.core.data.FavoritesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeFavoritesRepository : FavoritesRepository {
    val ids = MutableStateFlow<List<String>>(emptyList())

    override fun observe(): Flow<List<String>> = ids

    override suspend fun setFavorite(animationId: String, favorite: Boolean) {
        ids.value = when {
            favorite && animationId !in ids.value -> ids.value + animationId
            !favorite -> ids.value - animationId
            else -> ids.value
        }
    }
}
