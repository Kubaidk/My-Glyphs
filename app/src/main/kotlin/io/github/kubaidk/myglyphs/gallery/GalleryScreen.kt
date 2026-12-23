package io.github.kubaidk.myglyphs.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.CatalogGlyph
import io.github.kubaidk.myglyphs.core.data.GlyphCatalog
import io.github.kubaidk.myglyphs.ui.AnimatedMatrixPreview
import io.github.kubaidk.myglyphs.ui.DetailTopBar
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

/** Ready-made animations that can be tried on the matrix and added to the library. */
@Composable
fun GalleryScreen(onClose: () -> Unit, viewModel: GalleryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    GalleryContent(state, onClose, onAdd = viewModel::add, onTogglePlay = viewModel::togglePlay)
}

@Composable
private fun GalleryContent(
    state: GalleryUiState,
    onClose: () -> Unit,
    onAdd: (CatalogGlyph) -> Unit,
    onTogglePlay: (CatalogGlyph) -> Unit,
) {
    Scaffold(topBar = { DetailTopBar(stringResource(R.string.gallery_title), onBack = onClose) }) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Hint(stringResource(R.string.gallery_hint))
                    state.playbackError?.let {
                        Text(stringResource(R.string.demo_status_error, it), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            items(state.items, key = { it.glyph.id }) { item ->
                GlyphTile(item, onAdd = { onAdd(item.glyph) }, onTogglePlay = { onTogglePlay(item.glyph) })
            }
        }
    }
}

@Composable
private fun GlyphTile(item: GalleryItem, onAdd: () -> Unit, onTogglePlay: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = if (item.isPlaying) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AnimatedMatrixPreview(item.glyph.animation, Modifier.fillMaxWidth().padding(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.glyph.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        painterResource(if (item.isPlaying) R.drawable.ic_stop else R.drawable.ic_play),
                        contentDescription = stringResource(if (item.isPlaying) R.string.demo_stop else R.string.demo_play),
                    )
                }
            }
            FilledTonalButton(onClick = onAdd, enabled = !item.isAdded, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (item.isAdded) R.string.gallery_added else R.string.gallery_add))
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun GalleryPreview() {
    MyGlyphsTheme {
        val items = GlyphCatalog.all.mapIndexed { i, glyph -> GalleryItem(glyph, isAdded = i == 1, isPlaying = i == 0) }
        GalleryContent(GalleryUiState(items), onClose = {}, onAdd = {}, onTogglePlay = {})
    }
}
