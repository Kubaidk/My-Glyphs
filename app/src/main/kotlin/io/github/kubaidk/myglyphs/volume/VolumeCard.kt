package io.github.kubaidk.myglyphs.volume

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.VolumeGlyph
import io.github.kubaidk.myglyphs.core.data.VolumeStyle
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.PreviewChoice
import io.github.kubaidk.myglyphs.ui.SectionCard
import io.github.kubaidk.myglyphs.ui.SwitchRow
import io.github.kubaidk.myglyphs.ui.openGlyphSettings

/** Card of the Tools tab: our volume indicator and its look. */
@Composable
fun VolumeCard(onOpenEditor: (animationId: String) -> Unit, viewModel: VolumeViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(viewModel) { viewModel.openEditor.collect { onOpenEditor(it) } }

    SectionCard(stringResource(R.string.volume_title)) {
        SwitchRow(stringResource(R.string.volume_enabled), state.enabled, viewModel::setEnabled)
        if (!state.enabled) return@SectionCard

        if (state.systemIsOn) {
            Text(
                stringResource(R.string.volume_system_on),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = { openGlyphSettings(context) }) { Text(stringResource(R.string.clock_open_settings)) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VolumeStyle.entries - VolumeStyle.CUSTOM, key = { it.name }) { style ->
                PreviewChoice(
                    animation = remember(style) { VolumeGlyph.animation(style) },
                    name = stringResource(style.labelRes()),
                    selected = state.style == style,
                    onClick = { viewModel.setStyle(style) },
                )
            }
        }
        Text(stringResource(R.string.volume_own), style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.library, key = { it.id }) { own ->
                PreviewChoice(
                    animation = own.animation,
                    name = own.name,
                    selected = state.style == VolumeStyle.CUSTOM && state.animationId == own.id,
                    onClick = { viewModel.setAnimation(own.id) },
                )
            }
        }
        val name = stringResource(R.string.volume_own_name)
        OutlinedButton(onClick = { viewModel.makeOwn(name) }) { Text(stringResource(R.string.volume_make_own)) }
        Hint(stringResource(R.string.volume_own_hint))
    }
}

@StringRes
private fun VolumeStyle.labelRes(): Int = when (this) {
    VolumeStyle.NUMBER -> R.string.volume_style_number
    VolumeStyle.RING -> R.string.volume_style_ring
    VolumeStyle.FILL -> R.string.volume_style_fill
    VolumeStyle.STAIRS -> R.string.volume_style_stairs
    VolumeStyle.CUSTOM -> R.string.volume_own
}
