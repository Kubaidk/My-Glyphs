package io.github.kubaidk.myglyphs.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.SampleAnimations
import io.github.kubaidk.myglyphs.core.data.file.AnimationFile
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import io.github.kubaidk.myglyphs.share.shareAnimationFile
import io.github.kubaidk.myglyphs.ui.AnimatedMatrixPreview
import io.github.kubaidk.myglyphs.ui.MatrixPreview
import io.github.kubaidk.myglyphs.ui.TabHeader
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme
import java.time.Instant

@Composable
fun LibraryScreen(
    onOpenEditor: (id: String) -> Unit,
    importUri: String? = null,
    onImportStarted: () -> Unit = {},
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

    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.shareUris.collect { context.shareAnimationFile(it) }
    }

    LaunchedEffect(importUri) {
        if (importUri != null) {
            onImportStarted()
            viewModel.import(importUri)
        }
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
        actions = LibraryActions(
            onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            onOpenEditor = onOpenEditor,
            onTogglePlay = viewModel::togglePlay,
            onRename = viewModel::rename,
            onDelete = viewModel::delete,
            onSetFavorite = viewModel::setFavorite,
            onShare = viewModel::share,
            onExport = { animation ->
                pendingExportId = animation.id
                exportLauncher.launch(AnimationFile.suggestedFileName(animation.name))
            },
        ),
    )
}

private class LibraryActions(
    val onImport: () -> Unit,
    val onOpenEditor: (id: String) -> Unit,
    val onTogglePlay: (SavedAnimation) -> Unit,
    val onRename: (id: String, name: String) -> Unit,
    val onDelete: (id: String) -> Unit,
    val onShare: (SavedAnimation) -> Unit,
    val onExport: (SavedAnimation) -> Unit,
    val onSetFavorite: (id: String, favorite: Boolean) -> Unit,
)

@Composable
private fun LibraryContent(state: LibraryUiState, snackbar: SnackbarHostState, actions: LibraryActions) {
    var renaming by remember { mutableStateOf<SavedAnimation?>(null) }
    var deleting by remember { mutableStateOf<SavedAnimation?>(null) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Header(count = state.animations.size, isLoading = state.isLoading, onImport = actions.onImport)
            }
            state.playbackError?.let { error ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.demo_status_error, error),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            when {
                state.isLoading -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.animations.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) { EmptyState() }
                else -> items(state.animations, key = { it.id }) { animation ->
                    AnimationTile(
                        animation = animation,
                        isPlaying = animation.id == state.playingId,
                        isFavorite = animation.id in state.favoriteIds,
                        onSetFavorite = { actions.onSetFavorite(animation.id, it) },
                        onTogglePlay = { actions.onTogglePlay(animation) },
                        onEdit = { actions.onOpenEditor(animation.id) },
                        onRename = { renaming = animation },
                        onShare = { actions.onShare(animation) },
                        onExport = { actions.onExport(animation) },
                        onDelete = { deleting = animation },
                    )
                }
            }
        }
    }

    renaming?.let { animation ->
        RenameDialog(
            initialName = animation.name,
            onConfirm = { actions.onRename(animation.id, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { animation ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.library_delete_title)) },
            text = { Text(stringResource(R.string.library_delete_text, animation.name)) },
            confirmButton = {
                TextButton(onClick = { actions.onDelete(animation.id); deleting = null }) {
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
private fun Header(count: Int, isLoading: Boolean, onImport: () -> Unit) {
    TabHeader(
        title = stringResource(R.string.app_name),
        subtitle = if (isLoading) null else pluralStringResource(R.plurals.library_count, count, count),
        action = {
            IconButton(onClick = onImport) {
                Icon(painterResource(R.drawable.ic_import), contentDescription = stringResource(R.string.library_import))
            }
        },
    )
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MatrixPreview(frame = null, modifier = Modifier.size(140.dp))
        Text(
            stringResource(R.string.library_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AnimationTile(
    animation: SavedAnimation,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onSetFavorite: (Boolean) -> Unit,
    onTogglePlay: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onEdit,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        // A red outline marks the animation that is on the matrix right now.
        border = if (isPlaying) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(12.dp)) {
            AnimatedMatrixPreview(animation.animation, Modifier.fillMaxWidth().padding(8.dp))
            Spacer(Modifier.size(4.dp))
            Text(
                animation.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pluralStringResource(
                    R.plurals.library_item_info,
                    animation.frameCount,
                    animation.frameCount,
                    animation.durationMs / 1000.0,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(
                    onClick = onTogglePlay,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        painterResource(if (isPlaying) R.drawable.ic_stop else R.drawable.ic_play),
                        contentDescription = stringResource(if (isPlaying) R.string.demo_stop else R.string.demo_play),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onSetFavorite(!isFavorite) }) {
                    Icon(
                        painterResource(if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                        contentDescription = stringResource(
                            if (isFavorite) R.string.library_unfavorite else R.string.library_favorite,
                        ),
                        tint = if (isFavorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Box {
                    var menuOpen by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.width(32.dp)) {
                        Icon(
                            painterResource(R.drawable.ic_more),
                            contentDescription = stringResource(R.string.library_more),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.library_edit)) },
                            onClick = { menuOpen = false; onEdit() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.library_rename)) },
                            onClick = { menuOpen = false; onRename() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.library_share)) },
                            onClick = { menuOpen = false; onShare() },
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

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun LibraryContentPreview() {
    MyGlyphsTheme {
        val samples = SampleAnimations.all(Instant.EPOCH)
        LibraryContent(
            state = LibraryUiState(
                animations = samples,
                isLoading = false,
                playingId = samples[1].id,
                favoriteIds = setOf(samples[0].id),
            ),
            snackbar = remember { SnackbarHostState() },
            actions = LibraryActions({}, {}, {}, { _, _ -> }, {}, {}, {}, { _, _ -> }),
        )
    }
}
