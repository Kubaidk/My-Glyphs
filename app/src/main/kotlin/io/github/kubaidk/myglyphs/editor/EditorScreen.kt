package io.github.kubaidk.myglyphs.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.SampleAnimations
import io.github.kubaidk.myglyphs.ui.DetailTopBar
import io.github.kubaidk.myglyphs.ui.MatrixPreview
import io.github.kubaidk.myglyphs.ui.SectionCard
import io.github.kubaidk.myglyphs.ui.SwitchRow
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@Composable
fun EditorScreen(onClose: () -> Unit, viewModel: EditorViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                EditorEvent.Saved -> snackbar.showSnackbar(resources.getString(R.string.editor_saved))
            }
        }
    }

    EditorScaffold(
        state = state,
        snackbar = snackbar,
        actions = EditorActions(
            onClose = onClose,
            onSave = viewModel::save,
            onStrokeStart = viewModel::startStroke,
            onStrokeMove = viewModel::continueStroke,
            onStrokeEnd = viewModel::endStroke,
            onBrightness = viewModel::selectBrightness,
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onClear = viewModel::clearFrame,
            onFill = viewModel::fillFrame,
            onSelectFrame = viewModel::selectFrame,
            onAddFrame = viewModel::addFrame,
            onDuplicateFrame = viewModel::duplicateFrame,
            onDeleteFrame = viewModel::deleteFrame,
            onMoveFrame = viewModel::moveFrame,
            onDuration = viewModel::setDuration,
            onName = viewModel::setName,
            onLoop = viewModel::setLoop,
            onOnionSkin = viewModel::setOnionSkin,
            onLivePreview = viewModel::setLivePreview,
            onTogglePlay = viewModel::togglePlayAnimation,
        ),
    )
}

/** All callbacks of the editor in one place, so the content composable stays readable. */
private class EditorActions(
    val onClose: () -> Unit,
    val onSave: () -> Unit,
    val onStrokeStart: (Int, Int) -> Unit,
    val onStrokeMove: (Int, Int) -> Unit,
    val onStrokeEnd: () -> Unit,
    val onBrightness: (Int) -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onClear: () -> Unit,
    val onFill: () -> Unit,
    val onSelectFrame: (Int) -> Unit,
    val onAddFrame: () -> Unit,
    val onDuplicateFrame: () -> Unit,
    val onDeleteFrame: () -> Unit,
    val onMoveFrame: (Int) -> Unit,
    val onDuration: (String, Boolean) -> Unit,
    val onName: (String) -> Unit,
    val onLoop: (Boolean) -> Unit,
    val onOnionSkin: (Boolean) -> Unit,
    val onLivePreview: (Boolean) -> Unit,
    val onTogglePlay: () -> Unit,
)

@Composable
private fun EditorScaffold(state: EditorUiState, snackbar: SnackbarHostState, actions: EditorActions) {
    var confirmDiscard by remember { mutableStateOf(false) }
    val requestClose = { if (state.isDirty) confirmDiscard = true else actions.onClose() }
    BackHandler(enabled = state.isDirty) { confirmDiscard = true }

    Scaffold(
        topBar = {
            DetailTopBar(
                title = state.name.ifBlank { stringResource(R.string.editor_new_title) },
                onBack = requestClose,
                actions = {
                    Button(onClick = actions.onSave, enabled = state.canSave, modifier = Modifier.padding(end = 8.dp)) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.notFound -> Text(
                    stringResource(R.string.editor_not_found),
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
                else -> EditorBody(state, actions)
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_text)) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; actions.onClose() }) {
                    Text(stringResource(R.string.editor_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.editor_keep_editing)) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorBody(state: EditorUiState, actions: EditorActions) {
    Column(Modifier.fillMaxSize()) {
        // The canvas stays outside the scrolling part, so strokes are never taken as scrolls.
        EditorCanvas(
            frame = state.selectedFrame,
            onionFrame = state.onionFrame,
            onStrokeStart = actions.onStrokeStart,
            onStrokeMove = actions.onStrokeMove,
            onStrokeEnd = actions.onStrokeEnd,
            onionColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = actions.onTogglePlay, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    painterResource(if (state.isPlayingAnimation) R.drawable.ic_stop else R.drawable.ic_play),
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(
                        if (state.isPlayingAnimation) R.string.editor_stop_animation else R.string.editor_play_animation,
                    ),
                )
            }
            state.playbackError?.let {
                Text(stringResource(R.string.demo_status_error, it), color = MaterialTheme.colorScheme.error)
            }

            SectionCard(stringResource(R.string.editor_section_brush)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BRIGHTNESS_LEVELS.forEach { level ->
                        FilterChip(
                            selected = state.brightness == level,
                            onClick = { actions.onBrightness(level) },
                            label = { Text(stringResource(R.string.editor_brightness_percent, level * 100 / 255)) },
                        )
                    }
                    FilterChip(
                        selected = state.brightness == ERASE,
                        onClick = { actions.onBrightness(ERASE) },
                        label = { Text(stringResource(R.string.editor_eraser)) },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = actions.onUndo, enabled = state.canUndo) { Text(stringResource(R.string.editor_undo)) }
                    TextButton(onClick = actions.onRedo, enabled = state.canRedo) { Text(stringResource(R.string.editor_redo)) }
                    TextButton(onClick = actions.onClear) { Text(stringResource(R.string.editor_clear)) }
                    TextButton(onClick = actions.onFill) { Text(stringResource(R.string.editor_fill)) }
                }
            }

            SectionCard(stringResource(R.string.editor_section_frames)) {
                Timeline(state, actions)
                DurationRow(state, actions)
            }

            SectionCard(stringResource(R.string.editor_section_animation)) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = actions.onName,
                    label = { Text(stringResource(R.string.library_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SwitchRow(stringResource(R.string.editor_loop), state.content.loop, actions.onLoop)
                SwitchRow(stringResource(R.string.editor_onion_skin), state.onionSkin, actions.onOnionSkin)
                SwitchRow(stringResource(R.string.editor_live_preview), state.livePreview, actions.onLivePreview)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Timeline(state: EditorUiState, actions: EditorActions) {
    val frames = state.content.frames
    Text(
        stringResource(R.string.editor_frame_position, state.selected + 1, frames.size),
        style = MaterialTheme.typography.titleSmall,
    )
    val listState = rememberLazyListState()
    LaunchedEffect(state.selected) { listState.animateScrollToItem(state.selected) }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(frames) { index, frame ->
            val selected = index == state.selected
            MatrixPreview(
                frame = frame,
                modifier = Modifier
                    .size(52.dp)
                    .clickable { actions.onSelectFrame(index) }
                    .border(
                        BorderStroke(
                            if (selected) 3.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        RoundedCornerShape(6.dp),
                    )
                    .padding(4.dp),
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = actions.onAddFrame, enabled = state.canAddFrame) {
            Text(stringResource(R.string.editor_add_frame))
        }
        OutlinedButton(onClick = actions.onDuplicateFrame, enabled = state.canAddFrame) {
            Text(stringResource(R.string.editor_duplicate_frame))
        }
        OutlinedButton(onClick = actions.onDeleteFrame, enabled = state.canDeleteFrame) {
            Text(stringResource(R.string.editor_delete_frame))
        }
        OutlinedButton(onClick = { actions.onMoveFrame(-1) }, enabled = state.selected > 0) {
            Text(stringResource(R.string.editor_move_left))
        }
        OutlinedButton(onClick = { actions.onMoveFrame(+1) }, enabled = state.selected < frames.lastIndex) {
            Text(stringResource(R.string.editor_move_right))
        }
    }
}

@Composable
private fun DurationRow(state: EditorUiState, actions: EditorActions) {
    val duration = state.selectedFrame.durationMs
    // Reset the text when another frame is selected or the duration changes (e.g. undo).
    var text by remember(state.selected, duration) { mutableStateOf(duration.toString()) }
    val valid = parseDurationMs(text) != null
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.filter(Char::isDigit).take(7) },
            label = { Text(stringResource(R.string.editor_duration_ms)) },
            isError = !valid,
            supportingText = if (valid) null else { { Text(stringResource(R.string.editor_duration_invalid)) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { actions.onDuration(text, false) }),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { actions.onDuration(text, false) }, enabled = valid) {
            Text(stringResource(R.string.editor_apply))
        }
        TextButton(onClick = { actions.onDuration(text, true) }, enabled = valid) {
            Text(stringResource(R.string.editor_apply_all))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, heightDp = 1200)
@Composable
private fun EditorPreview() {
    val animation = SampleAnimations.heartbeat()
    MyGlyphsTheme {
        EditorScaffold(
            state = EditorUiState(
                isLoading = false,
                name = "Heartbeat",
                content = EditorContent.from(animation),
                selected = 1,
                canDeleteFrame = true,
            ),
            snackbar = remember { SnackbarHostState() },
            actions = EditorActions(
                {}, {}, { _, _ -> }, { _, _ -> }, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {},
                { _, _ -> }, {}, {}, {}, {}, {},
            ),
        )
    }
}
