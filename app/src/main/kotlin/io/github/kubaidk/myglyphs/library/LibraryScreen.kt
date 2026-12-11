package io.github.kubaidk.myglyphs.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.SampleAnimations
import io.github.kubaidk.myglyphs.core.data.file.AnimationFile
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.ui.AnimatedMatrixPreview
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme
import java.time.Instant

@Composable
fun LibraryScreen(
    onOpenSdkTest: () -> Unit,
    onOpenEditor: (id: String?) -> Unit,
    onOpenVideo: (uri: String) -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbar.showSnackbar(resources.getString(message.textRes(), *message.args()))
        }
    }

    // The picker runs here, so the video screen only opens once a video was actually chosen.
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onOpenVideo(it.toString()) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.import(it.toString()) }
    }
    var pendingExportId by rememberSaveable { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val id = pendingExportId
        pendingExportId = null
        if (uri != null && id != null) viewModel.export(id, uri.toString())
    }

    LibraryContent(
        state = state,
        snackbar = snackbar,
        onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        onOpenSdkTest = onOpenSdkTest,
        onOpenRules = onOpenRules,
        onOpenSettings = onOpenSettings,
        onOpenEditor = onOpenEditor,
        onPickVideo = {
            videoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        },
        onTogglePlay = viewModel::togglePlay,
        onRename = viewModel::rename,
        onDelete = viewModel::delete,
        onSetFavorite = viewModel::setFavorite,
        onExport = { animation ->
            pendingExportId = animation.id
            exportLauncher.launch(AnimationFile.suggestedFileName(animation.name))
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryContent(
    state: LibraryUiState,
    snackbar: SnackbarHostState,
    onImport: () -> Unit,
    onOpenSdkTest: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEditor: (id: String?) -> Unit,
    onPickVideo: () -> Unit,
    onTogglePlay: (SavedAnimation) -> Unit,
    onRename: (id: String, name: String) -> Unit,
    onDelete: (id: String) -> Unit,
    onExport: (SavedAnimation) -> Unit,
    onSetFavorite: (id: String, favorite: Boolean) -> Unit,
) {
    var renaming by remember { mutableStateOf<SavedAnimation?>(null) }
    var deleting by remember { mutableStateOf<SavedAnimation?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.library_title)) },
                actions = {
                    TextButton(onClick = { onOpenEditor(null) }) { Text(stringResource(R.string.library_new)) }
                    TextButton(onClick = onPickVideo) { Text(stringResource(R.string.library_from_video)) }
                    Box {
                        var menuOpen by remember { mutableStateOf(false) }
                        TextButton(onClick = { menuOpen = true }) { Text(stringResource(R.string.library_more)) }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.library_rules)) },
                                onClick = { menuOpen = false; onOpenRules() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.library_import)) },
                                onClick = { menuOpen = false; onImport() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.library_settings)) },
                                onClick = { menuOpen = false; onOpenSettings() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.library_sdk_test)) },
                                onClick = { menuOpen = false; onOpenSdkTest() },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.animations.isEmpty() -> Text(
                    stringResource(R.string.library_empty),
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.playbackError?.let { error ->
                        item {
                            Text(
                                stringResource(R.string.demo_status_error, error),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    items(state.animations, key = { it.id }) { animation ->
                        AnimationCard(
                            animation = animation,
                            isPlaying = animation.id == state.playingId,
                            isFavorite = animation.id in state.favoriteIds,
                            onSetFavorite = { onSetFavorite(animation.id, it) },
                            onTogglePlay = { onTogglePlay(animation) },
                            onEdit = { onOpenEditor(animation.id) },
                            onRename = { renaming = animation },
                            onExport = { onExport(animation) },
                            onDelete = { deleting = animation },
                        )
                    }
                }
            }
        }
    }

    renaming?.let { animation ->
        RenameDialog(
            initialName = animation.name,
            onConfirm = { onRename(animation.id, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { animation ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.library_delete_title)) },
            text = { Text(stringResource(R.string.library_delete_text, animation.name)) },
            confirmButton = {
                TextButton(onClick = { onDelete(animation.id); deleting = null }) {
                    Text(stringResource(R.string.library_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun AnimationCard(
    animation: SavedAnimation,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onSetFavorite: (Boolean) -> Unit,
    onTogglePlay: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedMatrixPreview(animation.animation, Modifier.size(72.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (isFavorite) stringResource(R.string.library_favorite_name, animation.name) else animation.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    pluralStringResource(
                        R.plurals.library_item_info,
                        animation.frameCount,
                        animation.frameCount,
                        animation.durationMs / 1000.0,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            FilledTonalButton(onClick = onTogglePlay) {
                Text(stringResource(if (isPlaying) R.string.demo_stop else R.string.demo_play))
            }
            Box {
                var menuOpen by remember { mutableStateOf(false) }
                TextButton(onClick = { menuOpen = true }) { Text(stringResource(R.string.library_more)) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_edit)) },
                        onClick = { menuOpen = false; onEdit() },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (isFavorite) R.string.library_unfavorite else R.string.library_favorite,
                                ),
                            )
                        },
                        onClick = { menuOpen = false; onSetFavorite(!isFavorite) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_rename)) },
                        onClick = { menuOpen = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_export)) },
                        onClick = { menuOpen = false; onExport() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_delete)) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameDialog(initialName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_rename)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(SavedAnimation.MAX_NAME_LENGTH) },
                singleLine = true,
                label = { Text(stringResource(R.string.library_name)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun LibraryMessage.textRes(): Int = when (this) {
    is LibraryMessage.Imported -> R.string.library_imported
    is LibraryMessage.Exported -> R.string.library_exported
    LibraryMessage.ExportFailed -> R.string.library_export_failed
    is LibraryMessage.ImportFailed -> when (reason) {
        ImportError.NOT_AN_ANIMATION -> R.string.import_error_not_animation
        ImportError.NEWER_VERSION -> R.string.import_error_newer_version
        ImportError.UNSUPPORTED_SIZE -> R.string.import_error_unsupported_size
        ImportError.INVALID_CONTENT -> R.string.import_error_invalid
        ImportError.READ_FAILED -> R.string.import_error_read
    }
}

private fun LibraryMessage.args(): Array<Any> = when (this) {
    is LibraryMessage.Imported -> arrayOf(name)
    is LibraryMessage.Exported -> arrayOf(name)
    else -> emptyArray()
}

@Preview(showBackground = true)
@Composable
private fun LibraryContentPreview() {
    MyGlyphsTheme {
        val samples = SampleAnimations.all(Instant.EPOCH)
        LibraryContent(
            state = LibraryUiState(animations = samples, isLoading = false, playingId = samples[1].id),
            snackbar = remember { SnackbarHostState() },
            onImport = {}, onOpenSdkTest = {}, onOpenRules = {}, onOpenSettings = {}, onOpenEditor = {}, onPickVideo = {}, onTogglePlay = {}, onRename = { _, _ -> },
            onDelete = {}, onExport = {}, onSetFavorite = { _, _ -> },
        )
    }
}
