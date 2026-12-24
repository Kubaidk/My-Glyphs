package io.github.kubaidk.myglyphs.rules

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How long a rule plays, as offered in the editor; stored as the rule's repeat count. */
enum class RepeatMode(val defaultCount: Int) {
    UNTIL_OPENED(NotificationRule.REPEAT_UNTIL_OPENED),
    REMIND(NotificationRule.REMIND_UNTIL_OPENED),
    ONCE(1),
    SEVERAL_TIMES(3),
}

/** The editable fields of a rule; text fields as typed, converted on save. */
data class RuleForm(
    val packageName: String = "",
    val appLabel: String = "",
    val channelId: String = "",
    val keyword: String = "",
    val animationId: String? = null,
    val priority: Int = 0,
    val repeatCount: Int = NotificationRule.REPEAT_UNTIL_OPENED,
    val quietHours: Boolean = false,
    val quietStartMinute: Int = DEFAULT_QUIET_START,
    val quietEndMinute: Int = DEFAULT_QUIET_END,
    val enabled: Boolean = true,
    val kind: NotificationKind = NotificationKind.ANY,
    val sender: String = "",
) {
    val repeatMode: RepeatMode
        get() = when (repeatCount) {
            NotificationRule.REPEAT_UNTIL_OPENED -> RepeatMode.UNTIL_OPENED
            NotificationRule.REMIND_UNTIL_OPENED -> RepeatMode.REMIND
            1 -> RepeatMode.ONCE
            else -> RepeatMode.SEVERAL_TIMES
        }

    /** Choosing the current mode again keeps the count set by the slider. */
    fun withRepeatMode(mode: RepeatMode) = if (mode == repeatMode) this else copy(repeatCount = mode.defaultCount)

    companion object {
        const val DEFAULT_QUIET_START = 22 * 60
        const val DEFAULT_QUIET_END = 7 * 60
    }
}

data class AnimationChoice(val id: String, val name: String, val animation: Animation)

/** A recent notification, offered as a quick pick (fills in the channel and the kind). */
data class RecentChoice(
    val packageName: String,
    val label: String,
    val channelId: String?,
    val kind: NotificationKind,
)

data class RuleEditUiState(
    val isLoading: Boolean = true,
    val isNew: Boolean = true,
    val form: RuleForm = RuleForm(),
    val animations: List<AnimationChoice> = emptyList(),
    val recentSources: List<RecentChoice> = emptyList(),
    /** Launcher apps, loaded when the app picker is opened. */
    val apps: List<AppEntry>? = null,
) {
    val canSave: Boolean
        get() = !isLoading && form.packageName.isNotBlank() && animations.any { it.id == form.animationId }
}

/** State of the button that plays the rule's animation without waiting for a notification. */
enum class TryState { IDLE, PLAYING, GLYPHS_OFF }

sealed interface RuleEditEvent {
    data object Closed : RuleEditEvent
}

@HiltViewModel
class RuleEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val rules: RuleRepository,
    private val animations: AnimationRepository,
    recent: RecentNotifications,
    private val appCatalog: AppCatalog,
    private val renderer: GlyphRenderer,
    private val glyphSwitch: GlyphSwitch,
) : ViewModel() {

    private val ruleId: String? = savedStateHandle[ARG_ID]
    private val _form = MutableStateFlow(RuleForm())

    /**
     * The form on its own, updated synchronously: text fields must read their value from here.
     * Going through [uiState] (combine on another thread) lets typed characters arrive late,
     * and the text field then drops or reorders them.
     */
    val form: StateFlow<RuleForm> = _form.asStateFlow()
    private val loaded = MutableStateFlow(false)
    private val _tryState = MutableStateFlow(TryState.IDLE)
    val tryState: StateFlow<TryState> = _tryState.asStateFlow()
    private var tryJob: Job? = null
    private val apps = MutableStateFlow<List<AppEntry>?>(null)
    private val _events = Channel<RuleEditEvent>(Channel.BUFFERED)
    val events: Flow<RuleEditEvent> = _events.receiveAsFlow()

    // App labels come from PackageManager, so they are resolved off the main thread.
    private val recentChoices = recent.sources
        .map { list -> list.map { RecentChoice(it.packageName, appCatalog.label(it.packageName), it.channelId, it.kind) } }
        .flowOn(Dispatchers.Default)

    val uiState: StateFlow<RuleEditUiState> = combine(
        _form,
        loaded,
        animations.observeAll(),
        recentChoices,
        apps,
    ) { form, loaded, animationList, recentList, appList ->
        RuleEditUiState(
            isLoading = !loaded,
            isNew = ruleId == null,
            form = form,
            animations = animationList.map { AnimationChoice(it.id, it.name, it.animation) },
            recentSources = recentList,
            apps = appList,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RuleEditUiState())

    init {
        viewModelScope.launch {
            val rule = ruleId?.let { rules.get(it) }
            if (rule != null) {
                _form.value = RuleForm(
                    packageName = rule.packageName,
                    appLabel = labelOf(rule.packageName),
                    channelId = rule.channelId.orEmpty(),
                    keyword = rule.keyword.orEmpty(),
                    animationId = rule.animationId,
                    priority = rule.priority,
                    repeatCount = rule.repeatCount,
                    quietHours = rule.hasQuietHours,
                    quietStartMinute = rule.quietStartMinute ?: RuleForm.DEFAULT_QUIET_START,
                    quietEndMinute = rule.quietEndMinute ?: RuleForm.DEFAULT_QUIET_END,
                    enabled = rule.enabled,
                    kind = rule.kind,
                    sender = rule.sender.orEmpty(),
                )
            }
            loaded.value = true
        }
    }

    fun loadApps() {
        if (apps.value != null) return
        viewModelScope.launch {
            apps.value = withContext(Dispatchers.Default) { appCatalog.launcherApps() }
        }
    }

    /**
     * [channelId] = null keeps the channel field unless the app changes; [kind] = null keeps
     * the kind.
     */
    fun selectApp(packageName: String, channelId: String? = null, kind: NotificationKind? = null) {
        viewModelScope.launch {
            val label = labelOf(packageName)
            _form.update {
                val channel = channelId ?: if (it.packageName == packageName) it.channelId else ""
                it.copy(packageName = packageName, appLabel = label, channelId = channel, kind = kind ?: it.kind)
            }
        }
    }

    /**
     * Messages and calls take over only the kind: chat apps may use one channel per
     * conversation, which would silently limit the rule to a single chat.
     */
    fun selectRecent(choice: RecentChoice) = selectApp(
        packageName = choice.packageName,
        channelId = choice.channelId.orEmpty().takeIf { choice.kind == NotificationKind.OTHER }.orEmpty(),
        kind = choice.kind,
    )

    /** Plays the chosen animation the way the rule would; loops only for a moment. */
    fun toggleTry() {
        val previous = tryJob
        if (previous?.isActive == true) {
            previous.cancel() // turns the matrix off
            return
        }
        val form = _form.value
        tryJob = viewModelScope.launch {
            previous?.join()
            val animation = form.animationId?.let { animations.get(it) }?.animation ?: return@launch
            if (glyphSwitch.isOn() == false) {
                _tryState.value = TryState.GLYPHS_OFF
                return@launch
            }
            _tryState.value = TryState.PLAYING
            try {
                if (form.kind == NotificationKind.CALL || form.repeatMode == RepeatMode.UNTIL_OPENED) {
                    withTimeoutOrNull(TRY_LOOP_MS) { renderer.play(animation.copy(loop = true)) }
                } else {
                    renderer.play(repeated(animation, form.repeatCount).animation)
                }
            } finally {
                _tryState.value = TryState.IDLE
            }
        }
    }

    fun update(transform: (RuleForm) -> RuleForm) {
        _form.update { current ->
            transform(current).let {
                it.copy(
                    priority = it.priority.coerceIn(NotificationRule.MIN_PRIORITY, NotificationRule.MAX_PRIORITY),
                    repeatCount = it.repeatCount.coerceIn(NotificationRule.REMIND_UNTIL_OPENED, NotificationRule.MAX_REPEAT),
                )
            }
        }
    }

    fun save() {
        // The latest form, not uiState.form, which may be a step behind the last keystroke.
        val state = uiState.value.copy(form = _form.value)
        if (!state.canSave) return
        val f = state.form
        val rule = NotificationRule(
            id = ruleId ?: RuleRepository.newId(),
            packageName = f.packageName.trim(),
            animationId = checkNotNull(f.animationId),
            channelId = f.channelId.trim().ifEmpty { null },
            keyword = f.keyword.trim().ifEmpty { null },
            priority = f.priority,
            repeatCount = f.repeatCount,
            quietStartMinute = f.quietStartMinute.takeIf { f.quietHours },
            quietEndMinute = f.quietEndMinute.takeIf { f.quietHours },
            enabled = f.enabled,
            kind = f.kind,
            // "Everything else" has no sender; the field is hidden for it.
            sender = f.sender.trim().ifEmpty { null }.takeIf { f.kind != NotificationKind.OTHER },
        )
        viewModelScope.launch {
            rules.save(rule)
            _events.send(RuleEditEvent.Closed)
        }
    }

    fun delete() {
        val id = ruleId ?: return
        viewModelScope.launch {
            rules.delete(id)
            _events.send(RuleEditEvent.Closed)
        }
    }

    private suspend fun labelOf(packageName: String) =
        withContext(Dispatchers.Default) { appCatalog.label(packageName) }

    companion object {
        const val ARG_ID = "id"
        const val TRY_LOOP_MS = 10_000L
    }
}
