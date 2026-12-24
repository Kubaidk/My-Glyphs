package io.github.kubaidk.myglyphs.music

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.MusicStyle
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.MatrixPreview
import io.github.kubaidk.myglyphs.ui.SectionCard

/** Card of the Tools tab that shows playing music on the matrix. */
@Composable
fun MusicCard(viewModel: MusicViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isDenied by rememberSaveable { mutableStateOf(false) }
    var isChoosingApps by rememberSaveable { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        // The notification permission only decides whether the notification is visible.
        isDenied = granted[Manifest.permission.RECORD_AUDIO] != true
        if (!isDenied) viewModel.start()
    }
    if (isChoosingApps) {
        MusicAppsDialog(
            apps = state.apps.orEmpty(),
            chosen = state.chosenApps,
            onChoose = viewModel::setAppChosen,
            onDismiss = { isChoosingApps = false },
        )
    }
    MusicContent(
        state = state,
        isDenied = isDenied,
        onStyle = viewModel::setStyle,
        onChooseApps = { isChoosingApps = true },
        onStart = {
            permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
        },
        onStop = viewModel::stop,
    )
}

@Composable
private fun MusicContent(
    state: MusicUiState,
    isDenied: Boolean,
    onStyle: (MusicStyle) -> Unit,
    onChooseApps: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    SectionCard(stringResource(R.string.music_title)) {
        MatrixPreview(state.sample, Modifier.size(160.dp).align(Alignment.CenterHorizontally))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MusicStyle.entries.forEach { style ->
                FilterChip(
                    selected = state.style == style,
                    onClick = { onStyle(style) },
                    label = {
                        Text(
                            stringResource(
                                when (style) {
                                    MusicStyle.BARS -> R.string.music_style_bars
                                    MusicStyle.PULSE -> R.string.music_style_pulse
                                },
                            ),
                        )
                    },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.music_apps), style = MaterialTheme.typography.bodyLarge)
                Hint(state.chosenLabels.joinToString().ifEmpty { stringResource(R.string.music_apps_none) })
            }
            TextButton(onClick = onChooseApps, enabled = state.apps != null) {
                Text(stringResource(R.string.rule_edit_change_app))
            }
        }
        if (state.state.isOn) {
            Text(stringResource(R.string.music_waiting), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.music_turn_off)) }
        } else {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.music_turn_on)) }
        }
        val problem = when {
            isDenied -> R.string.music_denied
            state.state == MusicState.FAILED -> R.string.music_failed
            state.state == MusicState.NO_NOTIFICATION_ACCESS -> R.string.music_no_access
            else -> null
        }
        problem?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Hint(stringResource(R.string.music_hint))
    }
}
