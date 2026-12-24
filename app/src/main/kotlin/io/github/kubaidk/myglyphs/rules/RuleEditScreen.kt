package io.github.kubaidk.myglyphs.rules

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.SampleAnimations
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.ui.AnimatedMatrixPreview
import io.github.kubaidk.myglyphs.ui.DetailTopBar
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.SectionCard
import io.github.kubaidk.myglyphs.ui.SwitchRow
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@Composable
fun RuleEditScreen(onClose: () -> Unit, viewModel: RuleEditViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val tryState by viewModel.tryState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                RuleEditEvent.Closed -> onClose()
            }
        }
    }
    RuleEditContent(
        state = state.copy(form = form),
        tryState = tryState,
        onClose = onClose,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onOpenAppPicker = viewModel::loadApps,
        onSelectApp = { viewModel.selectApp(it) },
        onSelectRecent = viewModel::selectRecent,
        onUpdate = viewModel::update,
        onToggleTry = viewModel::toggleTry,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleEditContent(
    state: RuleEditUiState,
    tryState: TryState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onOpenAppPicker: () -> Unit,
    onSelectApp: (packageName: String) -> Unit,
    onSelectRecent: (RecentChoice) -> Unit,
    onUpdate: ((RuleForm) -> RuleForm) -> Unit,
    onToggleTry: () -> Unit,
) {
    var pickingApp by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editingTime by remember { mutableStateOf<QuietEnd?>(null) }
    val form = state.form

    Scaffold(
        topBar = {
            DetailTopBar(
                title = stringResource(if (state.isNew) R.string.rule_edit_new_title else R.string.rule_edit_title),
                onBack = onClose,
                actions = {
                    Button(onClick = onSave, enabled = state.canSave, modifier = Modifier.padding(end = 8.dp)) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding)) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(stringResource(R.string.rule_edit_when)) {
                AppRow(form, onClick = { onOpenAppPicker(); pickingApp = true })
            }

            SectionCard(stringResource(R.string.rule_edit_kind)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotificationKind.entries.forEach { kind ->
                        FilterChip(
                            selected = form.kind == kind,
                            onClick = { onUpdate { it.copy(kind = kind) } },
                            label = { Text(stringResource(kind.labelRes())) },
                        )
                    }
                }
                if (form.kind != NotificationKind.OTHER) {
                    OutlinedTextField(
                        value = form.sender,
                        onValueChange = { v -> onUpdate { it.copy(sender = v) } },
                        label = { Text(stringResource(R.string.rule_edit_sender)) },
                        supportingText = { Text(stringResource(R.string.rule_edit_sender_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Hint(stringResource(R.string.rule_edit_kind_hint))
            }

            SectionCard(stringResource(R.string.rule_edit_then)) {
                AnimationPicker(state, onSelect = { id -> onUpdate { it.copy(animationId = id) } })
                if (form.kind == NotificationKind.CALL) {
                    Hint(stringResource(R.string.rule_edit_call_hint))
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RepeatMode.entries.forEach { mode ->
                            FilterChip(
                                selected = form.repeatMode == mode,
                                onClick = { onUpdate { it.withRepeatMode(mode) } },
                                label = { Text(stringResource(mode.labelRes())) },
                            )
                        }
                    }
                    when (form.repeatMode) {
                        RepeatMode.UNTIL_OPENED -> Hint(stringResource(R.string.repeat_until_opened_hint))
                        RepeatMode.REMIND -> Hint(stringResource(R.string.repeat_remind_hint))
                        RepeatMode.ONCE -> Hint(stringResource(R.string.repeat_once_hint))
                        RepeatMode.SEVERAL_TIMES -> {
                            Text(pluralStringResource(R.plurals.rule_edit_repeat, form.repeatCount, form.repeatCount))
                            Slider(
                                value = form.repeatCount.toFloat(),
                                onValueChange = { v -> onUpdate { it.copy(repeatCount = Math.round(v)) } },
                                valueRange = 2f..NotificationRule.MAX_REPEAT.toFloat(),
                                steps = NotificationRule.MAX_REPEAT - 3,
                            )
                        }
                    }
                }
                OutlinedButton(onClick = onToggleTry, enabled = state.animations.any { it.id == form.animationId }) {
                    Text(stringResource(if (tryState == TryState.PLAYING) R.string.demo_stop else R.string.rule_edit_try))
                }
                if (tryState == TryState.GLYPHS_OFF) Hint(stringResource(R.string.rules_glyphs_off_text))
            }

            AdvancedSection(form, onUpdate, onEditTime = { editingTime = it })

            SectionCard(title = null) {
                SwitchRow(stringResource(R.string.rule_edit_enabled), form.enabled, { on -> onUpdate { it.copy(enabled = on) } })
            }

            if (!state.isNew) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.rule_edit_delete), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (pickingApp) {
        AppPickerDialog(
            state = state,
            onPickApp = { onSelectApp(it); pickingApp = false },
            onPickRecent = { onSelectRecent(it); pickingApp = false },
            onDismiss = { pickingApp = false },
        )
    }
    editingTime?.let { end ->
        TimeDialog(
            initialMinute = if (end == QuietEnd.START) form.quietStartMinute else form.quietEndMinute,
            onConfirm = { minute ->
                onUpdate { if (end == QuietEnd.START) it.copy(quietStartMinute = minute) else it.copy(quietEndMinute = minute) }
                editingTime = null
            },
            onDismiss = { editingTime = null },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.rule_edit_delete_title)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.library_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private enum class QuietEnd { START, END }

@Composable
private fun AppRow(form: RuleForm, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (form.packageName.isEmpty()) {
            Text(
                stringResource(R.string.rule_edit_choose_app),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            AppIcon(form.packageName, Modifier.size(40.dp))
            Text(form.appLabel, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.rule_edit_change_app), color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Rarely needed filters; opened from the start if the rule already uses one of them. */
@Composable
private fun AdvancedSection(
    form: RuleForm,
    onUpdate: ((RuleForm) -> RuleForm) -> Unit,
    onEditTime: (QuietEnd) -> Unit,
) {
    var open by rememberSaveable {
        mutableStateOf(form.keyword.isNotEmpty() || form.channelId.isNotEmpty() || form.priority != 0 || form.quietHours)
    }
    SectionCard(stringResource(R.string.rule_edit_advanced)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint(stringResource(R.string.rule_edit_advanced_hint), Modifier.weight(1f))
            TextButton(onClick = { open = !open }) {
                Text(stringResource(if (open) R.string.rule_edit_hide else R.string.rule_edit_show))
            }
        }
        if (!open) return@SectionCard
        OutlinedTextField(
            value = form.keyword,
            onValueChange = { v -> onUpdate { it.copy(keyword = v) } },
            label = { Text(stringResource(R.string.rule_edit_keyword)) },
            supportingText = { Text(stringResource(R.string.rule_edit_keyword_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.channelId,
            onValueChange = { v -> onUpdate { it.copy(channelId = v) } },
            label = { Text(stringResource(R.string.rule_edit_channel)) },
            supportingText = { Text(stringResource(R.string.rule_edit_channel_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.rule_edit_priority, form.priority), Modifier.weight(1f))
            val decrease = stringResource(R.string.rule_edit_priority_decrease)
            val increase = stringResource(R.string.rule_edit_priority_increase)
            TextButton(
                onClick = { onUpdate { it.copy(priority = it.priority - 1) } },
                modifier = Modifier.semantics { contentDescription = decrease },
            ) { Text(stringResource(R.string.rule_edit_minus)) }
            TextButton(
                onClick = { onUpdate { it.copy(priority = it.priority + 1) } },
                modifier = Modifier.semantics { contentDescription = increase },
            ) { Text(stringResource(R.string.rule_edit_plus)) }
        }
        Hint(stringResource(R.string.rule_edit_priority_hint))
        SwitchRow(stringResource(R.string.rule_edit_quiet_enable), form.quietHours, { on ->
            onUpdate { it.copy(quietHours = on) }
        })
        if (form.quietHours) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onEditTime(QuietEnd.START) }) {
                    Text(stringResource(R.string.rule_edit_quiet_from, formatMinuteOfDay(form.quietStartMinute)))
                }
                OutlinedButton(onClick = { onEditTime(QuietEnd.END) }) {
                    Text(stringResource(R.string.rule_edit_quiet_to, formatMinuteOfDay(form.quietEndMinute)))
                }
            }
        }
    }
}

@Composable
private fun AnimationPicker(state: RuleEditUiState, onSelect: (String) -> Unit) {
    if (state.animations.isEmpty()) {
        Hint(stringResource(R.string.rule_edit_no_animations))
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.animations, key = { it.id }) { choice ->
            val selected = choice.id == state.form.animationId
            Column(
                Modifier
                    .width(104.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        2.dp,
                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        MaterialTheme.shapes.small,
                    )
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(choice.id) })
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AnimatedMatrixPreview(choice.animation, Modifier.fillMaxWidth())
                Text(
                    choice.name,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AppPickerDialog(
    state: RuleEditUiState,
    onPickApp: (packageName: String) -> Unit,
    onPickRecent: (RecentChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val recent = remember(state.recentSources, query) {
        state.recentSources.filter { AppSearch.matches(it.label, query) }
    }
    val apps = remember(state.apps, query) { state.apps?.filter { AppSearch.matches(it.label, query) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rule_edit_choose_app)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.rule_edit_search_apps)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Fixed height, so the dialog does not jump while the results change.
                LazyColumn(Modifier.fillMaxWidth().height(400.dp)) {
                    if (recent.isNotEmpty()) {
                        item { PickerHeader(stringResource(R.string.rule_edit_recent)) }
                        items(recent, key = { "r:${it.packageName}:${it.channelId}:${it.kind}" }) { source ->
                            val kind = stringResource(source.kind.labelRes())
                            PickerRow(
                                packageName = source.packageName,
                                title = source.label,
                                subtitle = source.channelId?.takeIf { source.kind == NotificationKind.OTHER }
                                    ?.let { "$kind · $it" } ?: kind,
                                onClick = { onPickRecent(source) },
                            )
                        }
                    }
                    if (apps == null) {
                        item { CircularProgressIndicator(Modifier.padding(16.dp)) }
                    } else if (apps.isEmpty() && recent.isEmpty()) {
                        item { Hint(stringResource(R.string.rule_edit_no_apps_found)) }
                    } else {
                        if (recent.isNotEmpty() && apps.isNotEmpty()) {
                            item { PickerHeader(stringResource(R.string.rule_edit_all_apps)) }
                        }
                        items(apps, key = { "a:${it.packageName}" }) { app ->
                            PickerRow(app.packageName, app.label, subtitle = null, onClick = { onPickApp(app.packageName) })
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PickerHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun PickerRow(packageName: String, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(packageName, Modifier.size(36.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Hint(it) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initialMinute: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val is24 = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val pickerState = rememberTimePickerState(initialMinute / 60, initialMinute % 60, is24)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.hour * 60 + pickerState.minute) }) {
                Text(stringResource(R.string.common_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun RuleEditPreview() {
    MyGlyphsTheme {
        RuleEditContent(
            state = RuleEditUiState(
                isLoading = false,
                isNew = false,
                form = RuleForm(packageName = "chat", appLabel = "Chat", animationId = "a", quietHours = true),
                animations = listOf(AnimationChoice("a", "Heartbeat", SampleAnimations.heartbeat())),
            ),
            tryState = TryState.IDLE,
            onClose = {}, onSave = {}, onDelete = {}, onOpenAppPicker = {}, onSelectApp = {}, onSelectRecent = {}, onUpdate = {},
            onToggleTry = {},
        )
    }
}
