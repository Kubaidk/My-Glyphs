package io.github.kubaidk.myglyphs.create

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.ui.TabHeader
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

/** Bottom-bar tab with the ways to make a new animation. */
@Composable
fun CreateScreen(
    onOpenGallery: () -> Unit,
    onDraw: () -> Unit,
    onWriteText: () -> Unit,
    onMediaPicked: (uri: String) -> Unit,
) {
    // The picker runs here, so the conversion screen only opens once a file was actually chosen.
    val mediaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onMediaPicked(it.toString()) }
    }
    CreateContent(
        onOpenGallery = onOpenGallery,
        onDraw = onDraw,
        onWriteText = onWriteText,
        onPickVideo = {
            mediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        },
        onPickGif = {
            val gifOnly = ActivityResultContracts.PickVisualMedia.SingleMimeType("image/gif")
            mediaLauncher.launch(PickVisualMediaRequest(gifOnly))
        },
    )
}

@Composable
private fun CreateContent(
    onOpenGallery: () -> Unit,
    onDraw: () -> Unit,
    onWriteText: () -> Unit,
    onPickVideo: () -> Unit,
    onPickGif: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TabHeader(stringResource(R.string.create_title), subtitle = stringResource(R.string.create_subtitle))
        CreateOption(R.drawable.ic_glyph_dots, R.string.create_gallery_title, R.string.create_gallery_text, onOpenGallery)
        CreateOption(R.drawable.ic_draw, R.string.create_draw_title, R.string.create_draw_text, onDraw)
        CreateOption(R.drawable.ic_text, R.string.create_text_title, R.string.create_text_text, onWriteText)
        CreateOption(R.drawable.ic_video, R.string.create_video_title, R.string.create_video_text, onPickVideo)
        CreateOption(R.drawable.ic_gif, R.string.create_gif_title, R.string.create_gif_text, onPickGif)
    }
}

@Composable
private fun CreateOption(@DrawableRes icon: Int, title: Int, text: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun CreateContentPreview() {
    MyGlyphsTheme { CreateContent(onOpenGallery = {}, onDraw = {}, onWriteText = {}, onPickVideo = {}, onPickGif = {}) }
}
