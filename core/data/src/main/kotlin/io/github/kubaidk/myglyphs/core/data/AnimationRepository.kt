package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.data.db.AnimationDao
import io.github.kubaidk.myglyphs.core.data.db.toEntity
import io.github.kubaidk.myglyphs.core.data.db.toModel
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import java.time.Clock
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The user's animation library. */
interface AnimationRepository {

    /** All animations, most recently changed first. */
    fun observeAll(): Flow<List<SavedAnimation>>

    suspend fun get(id: String): SavedAnimation?

    /** Adds a new animation with a fresh id and timestamps. */
    suspend fun add(name: String, animation: Animation): SavedAnimation

    /**
     * Replaces name and content of an existing animation (keeps its creation time).
     * @return the saved animation, or null if there is no animation with this id.
     */
    suspend fun update(id: String, name: String, animation: Animation): SavedAnimation?

    /** @return false if there is no animation with this id. */
    suspend fun rename(id: String, name: String): Boolean

    suspend fun delete(id: String)
}

internal class RoomAnimationRepository(
    private val dao: AnimationDao,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : AnimationRepository {

    override fun observeAll(): Flow<List<SavedAnimation>> =
        dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun get(id: String): SavedAnimation? = dao.get(id)?.toModel()

    override suspend fun add(name: String, animation: Animation): SavedAnimation {
        val now = clock.instant()
        val saved = SavedAnimation(newId(), name.trim(), animation, now, now)
        dao.upsert(saved.toEntity())
        return saved
    }

    override suspend fun update(id: String, name: String, animation: Animation): SavedAnimation? {
        val existing = dao.get(id) ?: return null
        val saved = SavedAnimation(
            id = id,
            name = name.trim(),
            animation = animation,
            createdAt = Instant.ofEpochMilli(existing.createdAtMillis),
            updatedAt = clock.instant(),
        )
        dao.upsert(saved.toEntity())
        return saved
    }

    override suspend fun rename(id: String, name: String): Boolean {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Name must not be blank" }
        require(trimmed.length <= SavedAnimation.MAX_NAME_LENGTH) { "Name is too long" }
        return dao.rename(id, trimmed, clock.millis()) > 0
    }

    override suspend fun delete(id: String) {
        dao.delete(id)
    }
}
