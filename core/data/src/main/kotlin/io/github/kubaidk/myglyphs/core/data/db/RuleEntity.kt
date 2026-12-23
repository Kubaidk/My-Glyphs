package io.github.kubaidk.myglyphs.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule

/** Deleting an animation deletes the rules that play it (CASCADE). */
@Entity(
    tableName = "rules",
    foreignKeys = [
        ForeignKey(
            entity = AnimationEntity::class,
            parentColumns = ["id"],
            childColumns = ["animation_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("animation_id"), Index("package_name")],
)
internal data class RuleEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "animation_id") val animationId: String,
    @ColumnInfo(name = "channel_id") val channelId: String?,
    val keyword: String?,
    val priority: Int,
    @ColumnInfo(name = "repeat_count") val repeatCount: Int,
    @ColumnInfo(name = "quiet_start") val quietStartMinute: Int?,
    @ColumnInfo(name = "quiet_end") val quietEndMinute: Int?,
    val enabled: Boolean,
    /** [NotificationKind] name; rules from before version 3 react to anything. */
    @ColumnInfo(defaultValue = "ANY") val kind: String,
    val sender: String?,
)

internal fun RuleEntity.toModel() = NotificationRule(
    id = id,
    packageName = packageName,
    animationId = animationId,
    channelId = channelId,
    keyword = keyword,
    priority = priority,
    repeatCount = repeatCount,
    quietStartMinute = quietStartMinute,
    quietEndMinute = quietEndMinute,
    enabled = enabled,
    kind = NotificationKind.entries.find { it.name == kind } ?: NotificationKind.ANY,
    sender = sender,
)

internal fun NotificationRule.toEntity() = RuleEntity(
    id = id,
    packageName = packageName,
    animationId = animationId,
    channelId = channelId,
    keyword = keyword,
    priority = priority,
    repeatCount = repeatCount,
    quietStartMinute = quietStartMinute,
    quietEndMinute = quietEndMinute,
    enabled = enabled,
    kind = kind.name,
    sender = sender,
)
