package io.github.kubaidk.myglyphs.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RuleItem(
    val rule: NotificationRule,
    val appLabel: String,
    val animationName: String?,
)

data class RulesUiState(
    val rules: List<RuleItem> = emptyList(),
    val isLoading: Boolean = true,
    /** Null until checked; the screen re-checks on every resume (the user returns from Settings). */
    val accessGranted: Boolean? = null,
)

@HiltViewModel
class RulesViewModel @Inject constructor(
    private val rules: RuleRepository,
    animations: AnimationRepository,
    private val access: NotificationAccess,
    private val apps: AppCatalog,
) : ViewModel() {

    private val accessGranted = MutableStateFlow<Boolean?>(null)

    val uiState: StateFlow<RulesUiState> = combine(
        rules.observeAll(),
        animations.observeAll(),
        accessGranted,
    ) { ruleList, animationList, granted ->
        val names = animationList.associate { it.id to it.name }
        RulesUiState(
            rules = ruleList.map { RuleItem(it, apps.label(it.packageName), names[it.animationId]) },
            isLoading = false,
            accessGranted = granted,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RulesUiState())

    fun refreshAccess() {
        accessGranted.value = access.isGranted()
    }

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { rules.setEnabled(id, enabled) }
    }
}
