package io.github.kubaidk.myglyphs.core.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface AnimationDao {

    @Query("SELECT * FROM animations ORDER BY updated_at DESC, name ASC")
    fun observeAll(): Flow<List<AnimationEntity>>

    @Query("SELECT * FROM animations WHERE id = :id")
    suspend fun get(id: String): AnimationEntity?

    @Upsert
    suspend fun upsert(animation: AnimationEntity)

    @Query("UPDATE animations SET name = :name, updated_at = :updatedAtMillis WHERE id = :id")
    suspend fun rename(id: String, name: String, updatedAtMillis: Long): Int

    @Query("DELETE FROM animations WHERE id = :id")
    suspend fun delete(id: String): Int
}
