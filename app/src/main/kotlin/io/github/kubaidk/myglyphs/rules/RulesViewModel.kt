package io.github.kubaidk.myglyphs.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.model.Animation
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
    val animation: Animation? = null,
)

data class ReactionItem(val reaction: Reaction, val appLabel: String)

data class RulesUiState(
    val rules: List<RuleItem> = emptyList(),
    /** What happened with the latest notifications, most recent first. */
    val reactions: List<ReactionItem> = emptyList(),
    val isLoading: Boolean = true,
    /** Null until checked; the screen re-checks on every resume (the user returns from Settings). */
    val accessGranted: Boolean? = null,
    /** Turned off in the phone's settings; re-checked together with the access. */
    val glyphsOff: Boolean = false,
)

@HiltViewModel
class RulesViewModel @Inject constructor(
    private val rules: RuleRepository,
    animations: AnimationRepository,
    private val access: NotificationAccess,
    private val glyphSwitch: GlyphSwitch,
    private val apps: AppCatalog,
    reactionLog: ReactionLog,
) : ViewModel() {

    private val accessGranted = MutableStateFlow<Boolean?>(null)
    private val glyphsOff = MutableStateFlow(false)

    val uiState: StateFlow<RulesUiState> = combine(
        rules.observeAll(),
        animations.observeAll(),
        accessGranted,
        reactionLog.reactions,
        glyphsOff,
    ) { ruleList, animationList, granted, reactions, glyphsOff ->
        val byId = animationList.associateBy { it.id }
        RulesUiState(
            // Rules of one app next to each other, in priority order within the app.
            rules = ruleList.map { rule ->
                val saved = byId[rule.animationId]
                RuleItem(rule, apps.label(rule.packageName), saved?.name, saved?.animation)
            }.sortedBy { it.appLabel.lowercase() },
            reactions = reactions.map { ReactionItem(it, apps.label(it.packageName)) },
            isLoading = false,
            accessGranted = granted,
            glyphsOff = glyphsOff,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RulesUiState())

    fun refreshSystemState() {
        glyphsOff.value = glyphSwitch.isOn() == false
        accessGranted.value = access.isGranted()
    }

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { rules.setEnabled(id, enabled) }
    }
}
