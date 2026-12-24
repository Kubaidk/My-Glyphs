package io.github.kubaidk.myglyphs.rules

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.ui.AnimatedMatrixPreview
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.SectionCard
import io.github.kubaidk.myglyphs.ui.TabHeader
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun RulesScreen(
    onOpenRule: (id: String?) -> Unit,
    viewModel: RulesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The user grants access in Settings and comes back: check again on every resume.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSystemState()
        onPauseOrDispose { }
    }

    RulesContent(
        state = state,
        onOpenRule = onOpenRule,
        onSetEnabled = viewModel::setEnabled,
        onGrantAccess = { openNotificationAccessSettings(context) },
        onOpenAppInfo = { openAppInfo(context) },
        onOpenSettings = { openSettings(context) },
    )
}

@Composable
private fun RulesContent(
    state: RulesUiState,
    onOpenRule: (id: String?) -> Unit,
    onSetEnabled: (id: String, enabled: Boolean) -> Unit,
    onGrantAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TabHeader(
                title = stringResource(R.string.nav_rules),
                subtitle = stringResource(R.string.rules_subtitle),
                action = {
                    Button(onClick = { onOpenRule(null) }) {
                        Icon(painterResource(R.drawable.ic_nav_create), contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.rules_add))
                    }
                },
            )
        }
        if (state.isLoading) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }
        if (state.accessGranted == false) {
            item { AccessCard(onGrantAccess, onOpenAppInfo) }
        }
        if (state.glyphsOff) {
            item { GlyphsOffCard(onOpenSettings) }
        }
        if (state.rules.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.rules_empty),
                    modifier = Modifier.padding(vertical = 32.dp, horizontal = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        if (state.accessGranted == true) {
            item { ReactionsCard(state.reactions) }
        }
    }
}

/** Answers "why did it (not) play?" without a computer and logcat. */
@Composable
private fun ReactionsCard(reactions: List<ReactionItem>) {
    SectionCard(stringResource(R.string.reactions_title)) {
        if (reactions.isEmpty()) Hint(stringResource(R.string.reactions_empty))
        reactions.forEach { item ->
            val reaction = item.reaction
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppIcon(reaction.packageName, Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.reactions_app_kind, item.appLabel, stringResource(reaction.kind.labelRes())),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val outcome = stringResource(reaction.outcome.textRes())
                    Hint(if (reaction.count > 1) stringResource(R.string.reactions_repeated, outcome, reaction.count) else outcome)
                }
                Hint(timeFormat.format(reaction.at.atZone(ZoneId.systemDefault())))
            }
        }
    }
}

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

@StringRes
private fun ReactionOutcome.textRes(): Int = when (this) {
    ReactionOutcome.PLAYED -> R.string.reaction_played
    ReactionOutcome.LOOP_REMOVED -> R.string.reaction_loop_removed
    ReactionOutcome.LOOP_TIMEOUT -> R.string.reaction_loop_timeout
    ReactionOutcome.CALL_ANSWERED -> R.string.reaction_call_answered
    ReactionOutcome.CALL_ENDED -> R.string.reaction_call_ended
    ReactionOutcome.CALL_LOOKED_AT -> R.string.reaction_call_looked_at
    ReactionOutcome.CALL_STOPPED -> R.string.reaction_call_stopped
    ReactionOutcome.CALL_TIMEOUT -> R.string.reaction_call_timeout
    ReactionOutcome.CALL_NOT_RINGING -> R.string.reaction_call_not_ringing
    ReactionOutcome.NO_RULE -> R.string.reaction_no_rule
    ReactionOutcome.COOLING_DOWN -> R.string.reaction_cooling_down
    ReactionOutcome.ANIMATION_MISSING -> R.string.reaction_animation_missing
    ReactionOutcome.RULES_DISABLED -> R.string.reaction_rules_disabled
    ReactionOutcome.GLYPHS_OFF -> R.string.reaction_glyphs_off
    ReactionOutcome.CALL_IN_PROGRESS -> R.string.reaction_call_in_progress
}

@Composable
private fun AccessCard(onGrantAccess: () -> Unit, onOpenAppInfo: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.rules_access_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.rules_access_text), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onGrantAccess) { Text(stringResource(R.string.rules_access_grant)) }
            Hint(stringResource(R.string.rules_access_restricted))
            TextButton(onClick = onOpenAppInfo) { Text(stringResource(R.string.rules_access_app_info)) }
        }
    }
}

@Composable
private fun GlyphsOffCard(onOpenSettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.rules_glyphs_off_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.rules_glyphs_off_text), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onOpenSettings) { Text(stringResource(R.string.rules_access_grant)) }
        }
    }
}

@Composable
private fun RuleCard(item: RuleItem, onClick: () -> Unit, onSetEnabled: (Boolean) -> Unit) {
    val rule = item.rule
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(rule.packageName, Modifier.size(40.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.appLabel, style = MaterialTheme.typography.titleMedium)
                val kind = stringResource(rule.kind.labelRes())
                Text(
                    rule.sender?.let { stringResource(R.string.rules_kind_from, kind, it) } ?: kind,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    item.animationName?.let { stringResource(R.string.rules_plays, it) }
                        ?: stringResource(R.string.rules_animation_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.animationName == null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                ruleDetails(rule)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item.animation?.let { AnimatedMatrixPreview(it, Modifier.size(48.dp)) }
            Switch(checked = rule.enabled, onCheckedChange = onSetEnabled)
        }
    }
}

@Composable
private fun ruleDetails(rule: NotificationRule): String? {
    val parts = buildList {
        rule.channelId?.let { add(stringResource(R.string.rules_detail_channel, it)) }
        rule.keyword?.let { add(stringResource(R.string.rules_detail_keyword, it)) }
        // Calls loop until they end, whatever the repeat count says.
        if (rule.kind != NotificationKind.CALL) {
            add(
                when {
                    rule.repeatsUntilOpened -> stringResource(R.string.repeat_until_opened)
                    rule.remindsUntilOpened -> stringResource(R.string.repeat_remind)
                    else -> pluralStringResource(R.plurals.rules_detail_repeat, rule.repeatCount, rule.repeatCount)
                },
            )
        }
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

/** Nothing documents no intent for its Glyph screen, so this opens the main settings. */
private fun openSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    } catch (_: ActivityNotFoundException) {
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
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
                glyphsOff = true,
            ),
            onOpenRule = {}, onSetEnabled = { _, _ -> }, onGrantAccess = {}, onOpenAppInfo = {}, onOpenSettings = {},
        )
    }
}
