package io.github.kubaidk.myglyphs.core.data

import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.data.db.AnimationDao
import io.github.kubaidk.myglyphs.core.data.db.AnimationEntity
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomAnimationRepositoryTest {

    /** In-memory stand-in for the Room DAO (Room itself needs a device). */
    private class FakeDao : AnimationDao {
        val rows = MutableStateFlow<Map<String, AnimationEntity>>(emptyMap())

        override fun observeAll(): Flow<List<AnimationEntity>> =
            rows.map { it.values.sortedByDescending(AnimationEntity::updatedAtMillis) }

        override suspend fun get(id: String) = rows.value[id]

        override suspend fun upsert(animation: AnimationEntity) {
            rows.value += animation.id to animation
        }

        override suspend fun rename(id: String, name: String, updatedAtMillis: Long): Int {
            val row = rows.value[id] ?: return 0
            rows.value += id to row.copy(name = name, updatedAtMillis = updatedAtMillis)
            return 1
        }

        override suspend fun delete(id: String): Int {
            val existed = id in rows.value
            rows.value -= id
            return if (existed) 1 else 0
        }
    }

    private var now = Instant.parse("2026-12-09T10:00:00Z")
    private val clock = object : Clock() {
        override fun instant(): Instant = now
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId?) = this
    }
    private var nextId = 0
    private val dao = FakeDao()
    private val repository = RoomAnimationRepository(dao, clock) { "id-${++nextId}" }
    private val animation = Animation(listOf(Frame.blank(100)), loop = true)

    @Test
    fun `add assigns id and timestamps and trims the name`() = runTest {
        val saved = repository.add("  Wave ", animation)

        assertEquals("id-1", saved.id)
        assertEquals("Wave", saved.name)
        assertEquals(now, saved.createdAt)
        assertEquals(saved, repository.get("id-1"))
    }

    @Test
    fun `observeAll lists most recently changed first`() = runTest {
        repository.add("Old", animation)
        now = now.plusSeconds(60)
        repository.add("New", animation)

        repository.observeAll().test {
            assertEquals(listOf("New", "Old"), awaitItem().map { it.name })
        }
    }

    @Test
    fun `rename updates name and time, unknown id returns false`() = runTest {
        val saved = repository.add("Old", animation)
        now = now.plusSeconds(5)

        assertTrue(repository.rename(saved.id, " Better "))
        assertFalse(repository.rename("missing", "Name"))

        val renamed = repository.get(saved.id)!!
        assertEquals("Better", renamed.name)
        assertEquals(now, renamed.updatedAt)
        assertEquals(saved.createdAt, renamed.createdAt)
    }

    @Test
    fun `update replaces content, keeps creation time, unknown id returns null`() = runTest {
        val saved = repository.add("Old", animation)
        now = now.plusSeconds(30)
        val changed = Animation(listOf(Frame.blank(100), Frame.blank(200)), loop = false)

        val updated = repository.update(saved.id, " New ", changed)!!

        assertEquals("New", updated.name)
        assertEquals(changed, updated.animation)
        assertEquals(saved.createdAt, updated.createdAt)
        assertEquals(now, updated.updatedAt)
        assertEquals(updated, repository.get(saved.id))
        assertNull(repository.update("missing", "X", changed))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `blank rename is rejected`() = runTest {
        val saved = repository.add("Name", animation)
        repository.rename(saved.id, "   ")
    }

    @Test
    fun `delete removes the animation`() = runTest {
        val saved = repository.add("Name", animation)
        repository.delete(saved.id)
        assertNull(repository.get(saved.id))
    }
}
