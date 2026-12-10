package io.github.kubaidk.myglyphs.testing

import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeRuleRepository : RuleRepository {
    val items = MutableStateFlow<List<NotificationRule>>(emptyList())

    override fun observeAll(): Flow<List<NotificationRule>> =
        items.map { list -> list.sortedWith(compareByDescending<NotificationRule> { it.priority }.thenBy { it.id }) }

    override suspend fun enabledFor(packageName: String) =
        items.value.filter { it.enabled && it.packageName == packageName }

    override suspend fun get(id: String) = items.value.find { it.id == id }

    override suspend fun save(rule: NotificationRule): NotificationRule {
        items.value = items.value.filterNot { it.id == rule.id } + rule
        return rule
    }

    override suspend fun setEnabled(id: String, enabled: Boolean) {
        items.value = items.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
    }

    override suspend fun delete(id: String) {
        items.value = items.value.filterNot { it.id == id }
    }
}
