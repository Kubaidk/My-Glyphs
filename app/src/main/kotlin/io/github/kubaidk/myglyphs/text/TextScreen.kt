package io.github.kubaidk.myglyphs.text

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.ScrollingText
import io.github.kubaidk.myglyphs.ui.AnimatedMatrixPreview
import io.github.kubaidk.myglyphs.ui.DetailTopBar
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.MatrixPreview
import io.github.kubaidk.myglyphs.ui.SectionCard
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

/** Turns a typed text into an animation that scrolls over the matrix. */
@Composable
fun TextScreen(onClose: () -> Unit, viewModel: TextViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.saved.collect { onClose() } }
    TextContent(
        state = state,
        onClose = onClose,
        onText = viewModel::setText,
        onSpeed = viewModel::setSpeed,
        onTogglePlay = viewModel::togglePlay,
        onSave = viewModel::save,
    )
}

@Composable
private fun TextContent(
    state: TextUiState,
    onClose: () -> Unit,
    onText: (String) -> Unit,
    onSpeed: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onSave: () -> Unit,
) {
    Scaffold(
        topBar = {
            DetailTopBar(stringResource(R.string.text_title), onBack = onClose) {
                Button(
                    onClick = onSave,
                    enabled = state.animation != null && !state.isSaving,
                    modifier = Modifier.padding(end = 8.dp),
                ) { Text(stringResource(R.string.save)) }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val previewSize = Modifier.size(200.dp)
            state.animation?.let { AnimatedMatrixPreview(it, previewSize) } ?: MatrixPreview(frame = null, modifier = previewSize)
            OutlinedButton(onClick = onTogglePlay, enabled = state.animation != null) {
                Text(stringResource(if (state.isPlaying) R.string.demo_stop else R.string.rule_edit_try))
            }
            SectionCard(title = null) {
                OutlinedTextField(
                    value = state.text,
                    onValueChange = onText,
                    label = { Text(stringResource(R.string.text_label)) },
                    supportingText = {
                        Text(stringResource(R.string.text_length, state.text.length, ScrollingText.MAX_LENGTH))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.hasUnsupported) Hint(stringResource(R.string.text_unsupported))
                Text(stringResource(R.string.text_speed, state.speed))
                Slider(
                    value = state.speed.toFloat(),
                    onValueChange = { onSpeed(Math.round(it)) },
                    valueRange = TextUiState.MIN_SPEED.toFloat()..TextUiState.MAX_SPEED.toFloat(),
                    steps = TextUiState.MAX_SPEED - TextUiState.MIN_SPEED - 1,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TextPreview() {
    MyGlyphsTheme {
        TextContent(
            TextUiState(text = "Ahoj", animation = ScrollingText.animation("Ahoj", 80)),
            onClose = {}, onText = {}, onSpeed = {}, onTogglePlay = {}, onSave = {},
        )
    }
}
