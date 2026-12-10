package io.github.kubaidk.myglyphs.rules

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@Composable
fun RulesScreen(
    onBack: () -> Unit,
    onOpenRule: (id: String?) -> Unit,
    viewModel: RulesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The user grants access in Settings and comes back: check again on every resume.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshAccess()
        onPauseOrDispose { }
    }

    RulesContent(
        state = state,
        onBack = onBack,
        onOpenRule = onOpenRule,
        onSetEnabled = viewModel::setEnabled,
        onGrantAccess = { openNotificationAccessSettings(context) },
        onOpenAppInfo = { openAppInfo(context) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RulesContent(
    state: RulesUiState,
    onBack: () -> Unit,
    onOpenRule: (id: String?) -> Unit,
    onSetEnabled: (id: String, enabled: Boolean) -> Unit,
    onGrantAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) } },
                title = { Text(stringResource(R.string.rules_title)) },
                actions = {
                    TextButton(onClick = { onOpenRule(null) }) { Text(stringResource(R.string.rules_add)) }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state.isLoading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.accessGranted == false) {
                    item { AccessCard(onGrantAccess, onOpenAppInfo) }
                }
                if (state.rules.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.rules_empty),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                items(state.rules, key = { it.rule.id }) { item ->
                    RuleCard(
                        item = item,
                        onClick = { onOpenRule(item.rule.id) },
                        onSetEnabled = { onSetEnabled(item.rule.id, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessCard(onGrantAccess: () -> Unit, onOpenAppInfo: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.rules_access_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.rules_access_text))
            Button(onClick = onGrantAccess) { Text(stringResource(R.string.rules_access_grant)) }
            Text(stringResource(R.string.rules_access_restricted), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onOpenAppInfo) { Text(stringResource(R.string.rules_access_app_info)) }
        }
    }
}

@Composable
private fun RuleCard(item: RuleItem, onClick: () -> Unit, onSetEnabled: (Boolean) -> Unit) {
    val rule = item.rule
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.appLabel, style = MaterialTheme.typography.titleMedium)
                Text(
                    item.animationName?.let { stringResource(R.string.rules_plays, it) }
                        ?: stringResource(R.string.rules_animation_missing),
                    style = MaterialTheme.typography.bodyMedium,
                )
                ruleDetails(rule)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(checked = rule.enabled, onCheckedChange = onSetEnabled)
        }
    }
}

@Composable
private fun ruleDetails(rule: NotificationRule): String? {
    val parts = buildList {
        rule.channelId?.let { add(stringResource(R.string.rules_detail_channel, it)) }
        rule.keyword?.let { add(stringResource(R.string.rules_detail_keyword, it)) }
        if (rule.repeatCount > 1) add(pluralStringResource(R.plurals.rules_detail_repeat, rule.repeatCount, rule.repeatCount))
        if (rule.priority != 0) add(stringResource(R.string.rules_detail_priority, rule.priority))
        val start = rule.quietStartMinute
        val end = rule.quietEndMinute
        if (start != null && end != null) {
            add(stringResource(R.string.rules_detail_quiet, formatMinuteOfDay(start), formatMinuteOfDay(end)))
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private fun openNotificationAccessSettings(context: Context) {
    val component = ComponentName(context, GlyphNotificationListener::class.java).flattenToString()
    val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
    try {
        context.startActivity(detail)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            // No settings screen to open; nothing sensible left to do.
        }
    }
}

private fun openAppInfo(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

@Preview(showBackground = true)
@Composable
private fun RulesPreview() {
    MyGlyphsTheme {
        RulesContent(
            state = RulesUiState(
                rules = listOf(
                    RuleItem(
                        NotificationRule("1", "chat", "a", keyword = "mom", quietStartMinute = 1320, quietEndMinute = 420),
                        "Chat",
                        "Heartbeat",
                    ),
                ),
                isLoading = false,
                accessGranted = false,
            ),
            onBack = {}, onOpenRule = {}, onSetEnabled = { _, _ -> }, onGrantAccess = {}, onOpenAppInfo = {},
        )
    }
}
