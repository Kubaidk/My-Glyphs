package io.github.kubaidk.myglyphs.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.ui.MatrixPreview
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@Composable
fun DemoScreen(viewModel: DemoViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DemoContent(state = state, onPlay = viewModel::play, onStop = viewModel::stop)
}

@Composable
private fun DemoContent(state: DemoUiState, onPlay: () -> Unit, onStop: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.demo_renderer, stringResource(R.string.renderer_name)),
                style = MaterialTheme.typography.bodyMedium,
            )
            MatrixPreview(frame = state.frame, modifier = Modifier.fillMaxWidth(0.8f))
            Text(
                text = when {
                    state.error != null -> stringResource(R.string.demo_status_error, state.error)
                    state.isPlaying -> stringResource(R.string.demo_status_playing)
                    else -> stringResource(R.string.demo_status_idle)
                },
                color = if (state.error != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onPlay) { Text(stringResource(R.string.demo_play)) }
                OutlinedButton(onClick = onStop, enabled = state.isPlaying) {
                    Text(stringResource(R.string.demo_stop))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DemoContentPreview() {
    MyGlyphsTheme {
        DemoContent(
            state = DemoUiState(frame = DemoAnimations.orbitingDot().frames[0], isPlaying = true),
            onPlay = {},
            onStop = {},
        )
    }
}
