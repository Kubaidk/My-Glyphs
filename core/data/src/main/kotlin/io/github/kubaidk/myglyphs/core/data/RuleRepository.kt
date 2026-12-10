package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.data.db.RuleDao
import io.github.kubaidk.myglyphs.core.data.db.toEntity
import io.github.kubaidk.myglyphs.core.data.db.toModel
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Notification → animation rules. */
interface RuleRepository {

    /** All rules, highest priority first. */
    fun observeAll(): Flow<List<NotificationRule>>

    /** Enabled rules for one app; called for every incoming notification, so kept narrow. */
    suspend fun enabledFor(packageName: String): List<NotificationRule>

    suspend fun get(id: String): NotificationRule?

    /** Inserts or replaces; a blank [NotificationRule.id] gets a new id. @return the saved rule */
    suspend fun save(rule: NotificationRule): NotificationRule

    suspend fun setEnabled(id: String, enabled: Boolean)

    suspend fun delete(id: String)

    companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}

internal class RoomRuleRepository(private val dao: RuleDao) : RuleRepository {

    override fun observeAll(): Flow<List<NotificationRule>> =
        dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun enabledFor(packageName: String): List<NotificationRule> =
        dao.enabledFor(packageName).map { it.toModel() }

    override suspend fun get(id: String): NotificationRule? = dao.get(id)?.toModel()

    override suspend fun save(rule: NotificationRule): NotificationRule {
        dao.upsert(rule.toEntity())
        return rule
    }

    override suspend fun setEnabled(id: String, enabled: Boolean) = dao.setEnabled(id, enabled)

    override suspend fun delete(id: String) = dao.delete(id)
}
