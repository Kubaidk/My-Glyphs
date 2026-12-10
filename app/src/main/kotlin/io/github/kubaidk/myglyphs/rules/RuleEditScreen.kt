package io.github.kubaidk.myglyphs.rules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@Composable
fun RuleEditScreen(onClose: () -> Unit, viewModel: RuleEditViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                RuleEditEvent.Closed -> onClose()
            }
        }
    }
    RuleEditContent(
        state = state.copy(form = form),
        onClose = onClose,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onOpenAppPicker = viewModel::loadApps,
        onSelectApp = viewModel::selectApp,
        onUpdate = viewModel::update,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleEditContent(
    state: RuleEditUiState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onOpenAppPicker: () -> Unit,
    onSelectApp: (packageName: String, channelId: String?) -> Unit,
    onUpdate: ((RuleForm) -> RuleForm) -> Unit,
) {
    var pickingApp by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editingTime by remember { mutableStateOf<QuietEnd?>(null) }
    val form = state.form

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { TextButton(onClick = onClose) { Text(stringResource(R.string.editor_close)) } },
                title = {
                    Text(stringResource(if (state.isNew) R.string.rule_edit_new_title else R.string.rule_edit_title))
                },
                actions = {
                    TextButton(onClick = onSave, enabled = state.canSave) {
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section(stringResource(R.string.rule_edit_when)) {
                OutlinedButton(
                    onClick = { onOpenAppPicker(); pickingApp = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(form.appLabel.ifEmpty { stringResource(R.string.rule_edit_choose_app) })
                }
                OutlinedTextField(
                    value = form.channelId,
                    onValueChange = { v -> onUpdate { it.copy(channelId = v) } },
                    label = { Text(stringResource(R.string.rule_edit_channel)) },
                    supportingText = { Text(stringResource(R.string.rule_edit_channel_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.keyword,
                    onValueChange = { v -> onUpdate { it.copy(keyword = v) } },
                    label = { Text(stringResource(R.string.rule_edit_keyword)) },
                    supportingText = { Text(stringResource(R.string.rule_edit_keyword_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Section(stringResource(R.string.rule_edit_then)) {
                AnimationPicker(state, onSelect = { id -> onUpdate { it.copy(animationId = id) } })
                Text(pluralStringResource(R.plurals.rule_edit_repeat, form.repeatCount, form.repeatCount))
                Slider(
                    value = form.repeatCount.toFloat(),
                    onValueChange = { v -> onUpdate { it.copy(repeatCount = Math.round(v)) } },
                    valueRange = 1f..NotificationRule.MAX_REPEAT.toFloat(),
                    steps = NotificationRule.MAX_REPEAT - 2,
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
                Text(
                    stringResource(R.string.rule_edit_priority_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Section(stringResource(R.string.rule_edit_quiet)) {
                SwitchRow(stringResource(R.string.rule_edit_quiet_enable), form.quietHours) { on ->
                    onUpdate { it.copy(quietHours = on) }
                }
                if (form.quietHours) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingTime = QuietEnd.START }) {
                            Text(stringResource(R.string.rule_edit_quiet_from, formatMinuteOfDay(form.quietStartMinute)))
                        }
                        OutlinedButton(onClick = { editingTime = QuietEnd.END }) {
                            Text(stringResource(R.string.rule_edit_quiet_to, formatMinuteOfDay(form.quietEndMinute)))
                        }
                    }
                }
            }

            SwitchRow(stringResource(R.string.rule_edit_enabled), form.enabled) { on -> onUpdate { it.copy(enabled = on) } }

            if (!state.isNew) {
                HorizontalDivider()
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.rule_edit_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (pickingApp) {
        AppPickerDialog(
            state = state,
            onPick = { pkg, channel -> onSelectApp(pkg, channel); pickingApp = false },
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
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun AnimationPicker(state: RuleEditUiState, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = state.animations.find { it.id == state.form.animationId }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(selected?.name ?: stringResource(R.string.rule_edit_choose_animation))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (state.animations.isEmpty()) {
                DropdownMenuItem(text = { Text(stringResource(R.string.rule_edit_no_animations)) }, onClick = { open = false })
            }
            state.animations.forEach { animation ->
                DropdownMenuItem(
                    text = { Text(animation.name) },
                    onClick = { onSelect(animation.id); open = false },
                )
            }
        }
    }
}

@Composable
private fun AppPickerDialog(
    state: RuleEditUiState,
    onPick: (packageName: String, channelId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rule_edit_choose_app)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 480.dp)) {
                if (state.recentSources.isNotEmpty()) {
                    item { PickerHeader(stringResource(R.string.rule_edit_recent)) }
                    items(state.recentSources, key = { "r:${it.packageName}:${it.channelId}" }) { source ->
                        PickerRow(
                            title = source.label,
                            subtitle = source.channelId?.let { stringResource(R.string.rules_detail_channel, it) }
                                ?: source.packageName,
                            onClick = { onPick(source.packageName, source.channelId) },
                        )
                    }
                    item { PickerHeader(stringResource(R.string.rule_edit_all_apps)) }
                }
                val apps = state.apps
                if (apps == null) {
                    item { CircularProgressIndicator(Modifier.padding(16.dp)) }
                } else {
                    items(apps, key = { "a:${it.packageName}" }) { app ->
                        PickerRow(app.label, app.packageName, onClick = { onPick(app.packageName, null) })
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
private fun PickerRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

@Preview(showBackground = true)
@Composable
private fun RuleEditPreview() {
    MyGlyphsTheme {
        RuleEditContent(
            state = RuleEditUiState(
                isLoading = false,
                isNew = false,
                form = RuleForm(packageName = "chat", appLabel = "Chat", animationId = "a", quietHours = true),
                animations = listOf(AnimationChoice("a", "Heartbeat")),
            ),
            onClose = {}, onSave = {}, onDelete = {}, onOpenAppPicker = {}, onSelectApp = { _, _ -> }, onUpdate = {},
        )
    }
}
