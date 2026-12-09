package io.github.kubaidk.myglyphs.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import java.time.Instant

@Entity(tableName = "animations")
internal data class AnimationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val loop: Boolean,
    /** All frames, see [FrameBlobCodec]. */
    val frames: ByteArray,
    @ColumnInfo(name = "created_at") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at") val updatedAtMillis: Long,
) {
    // ByteArray needs content-based equality; Room itself does not use these.
    override fun equals(other: Any?): Boolean = other is AnimationEntity &&
        id == other.id && name == other.name && loop == other.loop &&
        frames.contentEquals(other.frames) &&
        createdAtMillis == other.createdAtMillis && updatedAtMillis == other.updatedAtMillis

    override fun hashCode(): Int = id.hashCode()
}

internal fun AnimationEntity.toModel() = SavedAnimation(
    id = id,
    name = name,
    animation = Animation(FrameBlobCodec.decode(frames), loop),
    createdAt = Instant.ofEpochMilli(createdAtMillis),
    updatedAt = Instant.ofEpochMilli(updatedAtMillis),
)

internal fun SavedAnimation.toEntity() = AnimationEntity(
    id = id,
    name = name,
    loop = animation.loop,
    frames = FrameBlobCodec.encode(animation.frames),
    createdAtMillis = createdAt.toEpochMilli(),
    updatedAtMillis = updatedAt.toEpochMilli(),
)
