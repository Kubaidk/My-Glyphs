package io.github.kubaidk.myglyphs.testing

import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory repository for ViewModel tests; newest first like the real one. */
class FakeAnimationRepository : AnimationRepository {
    val items = MutableStateFlow<List<SavedAnimation>>(emptyList())
    private var nextId = 0

    override fun observeAll(): Flow<List<SavedAnimation>> = items
    override suspend fun get(id: String) = items.value.find { it.id == id }

    override suspend fun add(name: String, animation: Animation): SavedAnimation {
        val saved = SavedAnimation("id-${++nextId}", name.trim(), animation, Instant.EPOCH, Instant.EPOCH)
        items.value = listOf(saved) + items.value
        return saved
    }

    override suspend fun update(id: String, name: String, animation: Animation): SavedAnimation? {
        val existing = get(id) ?: return null
        val saved = existing.copy(name = name.trim(), animation = animation)
        items.value = listOf(saved) + items.value.filterNot { it.id == id }
        return saved
    }

    override suspend fun rename(id: String, name: String): Boolean {
        if (get(id) == null) return false
        items.value = items.value.map { if (it.id == id) it.copy(name = name.trim()) else it }
        return true
    }

    override suspend fun delete(id: String) {
        items.value = items.value.filterNot { it.id == id }
    }
}
