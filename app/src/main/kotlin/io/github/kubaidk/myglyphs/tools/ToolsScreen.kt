package io.github.kubaidk.myglyphs.tools

import android.Manifest
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.TimerGlyph
import io.github.kubaidk.myglyphs.core.model.ClockGlyph
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.music.MusicCard
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.MatrixPreview
import io.github.kubaidk.myglyphs.ui.SectionCard
import io.github.kubaidk.myglyphs.ui.TabHeader
import io.github.kubaidk.myglyphs.ui.openGlyphSettings
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme
import io.github.kubaidk.myglyphs.volume.VolumeCard
import kotlin.math.roundToInt

/** Bottom-bar tab with useful things for the matrix: a timer, music, volume and a clock. */
@Composable
fun ToolsScreen(onOpenEditor: (animationId: String) -> Unit, viewModel: ToolsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Starts either way: without the permission only the sound at the end is missing.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.start() }
    ToolsContent(
        state = state,
        is24Hour = remember { DateFormat.is24HourFormat(context) },
        onSeconds = viewModel::setSeconds,
        onStart = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) },
        onCancel = viewModel::cancel,
        onOpenGlyphSettings = { openGlyphSettings(context) },
        moreCards = {
            MusicCard()
            VolumeCard(onOpenEditor)
        },
    )
}

@Composable
private fun ToolsContent(
    state: ToolsUiState,
    is24Hour: Boolean,
    onSeconds: (Int) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onOpenGlyphSettings: () -> Unit,
    moreCards: @Composable () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TabHeader(stringResource(R.string.nav_tools), subtitle = stringResource(R.string.tools_subtitle))
        TimerCard(state, onSeconds, onStart, onCancel)
        moreCards()
        SectionCard(stringResource(R.string.clock_title)) {
            val sample = remember(is24Hour) { Frame(ClockGlyph.pixels(10, 42, is24Hour), 1_000) }
            MatrixPreview(sample, Modifier.size(120.dp).align(Alignment.CenterHorizontally))
            Text(stringResource(R.string.clock_text), style = MaterialTheme.typography.bodyMedium)
            Hint(stringResource(R.string.clock_hint))
            OutlinedButton(onClick = onOpenGlyphSettings) { Text(stringResource(R.string.clock_open_settings)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerCard(state: ToolsUiState, onSeconds: (Int) -> Unit, onStart: () -> Unit, onCancel: () -> Unit) {
    SectionCard(stringResource(R.string.timer_title)) {
        MatrixPreview(state.preview, Modifier.size(160.dp).align(Alignment.CenterHorizontally))
        val remaining = state.remainingSeconds
        if (remaining != null) {
            Text(
                if (remaining == 0) {
                    stringResource(R.string.timer_finished)
                } else {
                    stringResource(R.string.timer_remaining, remaining / 60, remaining % 60)
                },
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (remaining == 0) R.string.demo_stop else R.string.cancel))
            }
        } else {
            val minutes = state.chosenSeconds / 60
            val seconds = state.chosenSeconds % 60
            Text(
                stringResource(R.string.timer_remaining, minutes, seconds),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(stringResource(R.string.timer_minutes))
            Slider(
                value = minutes.toFloat(),
                onValueChange = { onSeconds(it.roundToInt() * 60 + seconds) },
                valueRange = 0f..(TimerGlyph.MAX_SECONDS / 60).toFloat(),
            )
            Text(stringResource(R.string.timer_seconds))
            Slider(
                value = seconds.toFloat(),
                onValueChange = { onSeconds(minutes * 60 + it.roundToInt()) },
                valueRange = 0f..55f,
                steps = 10, // every 5 seconds
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60, 3 * 60, 5 * 60, 10 * 60, 25 * 60).forEach { preset ->
                    FilterChip(
                        selected = state.chosenSeconds == preset,
                        onClick = { onSeconds(preset) },
                        label = {
                            Text(
                                if (preset < 60) {
                                    stringResource(R.string.timer_preset_seconds, preset)
                                } else {
                                    stringResource(R.string.timer_preset, preset / 60)
                                },
                            )
                        },
                    )
                }
            }
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.timer_start)) }
            Hint(stringResource(R.string.timer_hint))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, heightDp = 1000)
@Composable
private fun ToolsPreview() {
    MyGlyphsTheme {
        ToolsContent(ToolsUiState(), is24Hour = true, onSeconds = {}, onStart = {}, onCancel = {}, onOpenGlyphSettings = {})
    }
}
