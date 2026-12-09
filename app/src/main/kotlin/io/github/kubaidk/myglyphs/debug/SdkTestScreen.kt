package io.github.kubaidk.myglyphs.debug

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.ui.MatrixPreview
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@Composable
fun SdkTestScreen(viewModel: SdkTestViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SdkTestContent(
        state = state,
        onPattern = viewModel::selectPattern,
        onFps = viewModel::selectFps,
        onRenderMode = viewModel::selectRenderMode,
        onPlay = viewModel::play,
        onStop = viewModel::stop,
        onDiagnostics = viewModel::runDiagnostics,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SdkTestContent(
    state: SdkTestUiState,
    onPattern: (TestPattern) -> Unit,
    onFps: (TestFps) -> Unit,
    onRenderMode: (String) -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onDiagnostics: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.sdk_test_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.demo_renderer, stringResource(R.string.renderer_name)),
                style = MaterialTheme.typography.bodyMedium,
            )

            MatrixPreview(frame = state.frame, modifier = Modifier.fillMaxWidth(0.6f))

            Text(
                text = when {
                    state.error != null -> stringResource(R.string.demo_status_error, state.error)
                    state.isPlaying -> stringResource(R.string.demo_status_playing)
                    else -> stringResource(R.string.demo_status_idle)
                },
                color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                stringResource(
                    R.string.sdk_test_stats,
                    state.stats.frames,
                    state.stats.fps,
                    state.stats.avgRenderMs,
                    state.stats.maxRenderMs,
                ),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onPlay) { Text(stringResource(R.string.demo_play)) }
                OutlinedButton(onClick = onStop, enabled = state.isPlaying) {
                    Text(stringResource(R.string.demo_stop))
                }
            }

            ChipGroup(R.string.sdk_test_pattern) {
                TestPattern.entries.forEach { pattern ->
                    FilterChip(
                        selected = pattern == state.pattern,
                        onClick = { onPattern(pattern) },
                        label = { Text(stringResource(pattern.labelRes)) },
                    )
                }
            }
            ChipGroup(R.string.sdk_test_fps) {
                TestFps.entries.forEach { fps ->
                    FilterChip(
                        selected = fps == state.fps,
                        onClick = { onFps(fps) },
                        label = {
                            Text(fps.fps?.toString() ?: stringResource(R.string.sdk_test_fps_max))
                        },
                    )
                }
            }
            if (state.renderModes.isNotEmpty()) {
                ChipGroup(R.string.sdk_test_render_mode) {
                    state.renderModes.forEach { mode ->
                        FilterChip(
                            selected = mode == state.renderMode,
                            onClick = { onRenderMode(mode) },
                            label = { Text(renderModeLabel(mode)) },
                        )
                    }
                }
                OutlinedButton(onClick = onDiagnostics) {
                    Text(stringResource(R.string.sdk_test_diagnostics))
                }
            }
            state.diagnostics?.let {
                SelectionContainer {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipGroup(@StringRes title: Int, chips: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

private val TestPattern.labelRes: Int
    get() = when (this) {
        TestPattern.ORBIT -> R.string.pattern_orbit
        TestPattern.ORIENTATION -> R.string.pattern_orientation
        TestPattern.ALL_ON -> R.string.pattern_all_on
        TestPattern.GRADIENT -> R.string.pattern_gradient
        TestPattern.ROW_SCAN -> R.string.pattern_row_scan
    }

@Composable
private fun renderModeLabel(mode: String): String = when (mode) {
    "raw" -> stringResource(R.string.render_mode_raw)
    "raw_x16" -> stringResource(R.string.render_mode_raw_x16)
    "bitmap" -> stringResource(R.string.render_mode_bitmap)
    else -> mode
}

@Preview(showBackground = true)
@Composable
private fun SdkTestContentPreview() {
    MyGlyphsTheme {
        SdkTestContent(
            state = SdkTestUiState(
                frame = TestPattern.ORIENTATION.build(TestFps.FPS_10).frames[0],
                isPlaying = true,
                renderModes = listOf("raw", "raw_x16", "bitmap"),
                renderMode = "raw",
            ),
            onPattern = {}, onFps = {}, onRenderMode = {}, onPlay = {}, onStop = {}, onDiagnostics = {},
        )
    }
}
