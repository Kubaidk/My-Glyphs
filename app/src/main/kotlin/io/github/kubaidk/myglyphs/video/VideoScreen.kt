package io.github.kubaidk.myglyphs.video

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.video.ConversionSettings
import io.github.kubaidk.myglyphs.core.video.FrameConverter
import io.github.kubaidk.myglyphs.core.video.GrayImage
import io.github.kubaidk.myglyphs.core.video.Sampling
import io.github.kubaidk.myglyphs.core.video.ToneMode
import io.github.kubaidk.myglyphs.ui.AnimatedMatrixPreview
import io.github.kubaidk.myglyphs.ui.MatrixPreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoScreen(onClose: () -> Unit, viewModel: VideoViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                VideoEvent.Saved -> onClose()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.video_title)) },
                navigationIcon = { TextButton(onClick = onClose) { Text(stringResource(R.string.editor_close)) } },
                actions = {
                    TextButton(onClick = viewModel::save, enabled = state.canSave) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state.status) {
                VideoStatus.LOADING -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                VideoStatus.ERROR -> Text(
                    stringResource(R.string.video_error),
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
                else -> VideoBody(state, viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoBody(state: VideoUiState, viewModel: VideoViewModel) {
    val settings = state.settings
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(200.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                state.source?.let { SourcePreview(it, settings) }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val result = state.result
                if (result != null) {
                    AnimatedMatrixPreview(result, Modifier.size(180.dp))
                } else {
                    MatrixPreview(frame = null, modifier = Modifier.size(180.dp))
                }
            }
        }

        when (state.status) {
            VideoStatus.EXTRACTING -> Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.video_extracting, (state.progress * 100).toInt()))
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = viewModel::cancelExtraction) { Text(stringResource(R.string.cancel)) }
            }
            VideoStatus.CANCELLED -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.video_cancelled), Modifier.weight(1f))
                TextButton(onClick = viewModel::extract) { Text(stringResource(R.string.video_retry)) }
            }
            else -> Button(
                onClick = viewModel::toggleMatrix,
                enabled = state.result != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.isPlayingOnMatrix) R.string.editor_stop_animation else R.string.editor_play_animation))
            }
        }
        state.playbackError?.let { Text(stringResource(R.string.demo_status_error, it), color = MaterialTheme.colorScheme.error) }

        SectionTitle(R.string.video_section_clip)
        val frameCount = state.result?.frames?.size ?: 0
        Text(
            pluralStringResource(
                R.plurals.video_trim_range,
                frameCount,
                state.startMs / 1000.0,
                state.endMs / 1000.0,
                frameCount,
            ),
        )
        RangeSlider(
            value = state.startMs.toFloat()..state.endMs.toFloat(),
            onValueChange = { viewModel.setTrim(it.start.toLong(), it.endInclusive.toLong()) },
            onValueChangeFinished = viewModel::applyTrim,
            valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f),
        )
        Text(stringResource(R.string.video_max_clip, Sampling.MAX_CLIP_MS / 1000), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sampling.FPS_OPTIONS.forEach { fps ->
                FilterChip(
                    selected = state.fps == fps,
                    onClick = { viewModel.setFps(fps) },
                    label = { Text(stringResource(R.string.video_fps, fps)) },
                )
            }
        }

        SectionTitle(R.string.video_section_crop)
        LabeledSlider(R.string.video_zoom, settings.zoom, ConversionSettings.MIN_ZOOM..ConversionSettings.MAX_ZOOM) { v ->
            viewModel.updateSettings { it.copy(zoom = v) }
        }
        LabeledSlider(R.string.video_horizontal, settings.centerX, 0f..1f) { v -> viewModel.updateSettings { it.copy(centerX = v) } }
        LabeledSlider(R.string.video_vertical, settings.centerY, 0f..1f) { v -> viewModel.updateSettings { it.copy(centerY = v) } }

        SectionTitle(R.string.video_section_tone)
        LabeledSlider(R.string.video_brightness, settings.brightness, -0.5f..0.5f) { v ->
            viewModel.updateSettings { it.copy(brightness = v) }
        }
        LabeledSlider(R.string.video_contrast, settings.contrast, 0.5f..3f) { v -> viewModel.updateSettings { it.copy(contrast = v) } }
        LabeledSlider(R.string.video_gamma, settings.gamma, 0.3f..3f) { v -> viewModel.updateSettings { it.copy(gamma = v) } }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.video_invert), Modifier.weight(1f))
            Switch(checked = settings.invert, onCheckedChange = { v -> viewModel.updateSettings { it.copy(invert = v) } })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToneMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.mode == mode,
                    onClick = { viewModel.updateSettings { it.copy(mode = mode) } },
                    label = { Text(stringResource(mode.label())) },
                )
            }
        }
        when (settings.mode) {
            ToneMode.THRESHOLD -> LabeledSlider(R.string.video_threshold, settings.threshold, 0f..1f) { v ->
                viewModel.updateSettings { it.copy(threshold = v) }
            }
            ToneMode.ORDERED_DITHER, ToneMode.ERROR_DIFFUSION -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4, 8).forEach { levels ->
                    FilterChip(
                        selected = settings.levels == levels,
                        onClick = { viewModel.updateSettings { it.copy(levels = levels) } },
                        label = { Text(pluralStringResource(R.plurals.video_levels, levels, levels)) },
                    )
                }
            }
            ToneMode.GRAYSCALE -> Unit
        }

        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::setName,
            label = { Text(stringResource(R.string.library_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SectionTitle(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun LabeledSlider(label: Int, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
        Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range)
    }
}

/** Source frame in grayscale with the circle that will end up on the matrix. */
@Composable
private fun SourcePreview(image: GrayImage, settings: ConversionSettings, modifier: Modifier = Modifier) {
    val bitmap = remember(image) { image.toBitmap().asImageBitmap() }
    val crop = FrameConverter.cropOf(image, settings)
    Box(modifier.aspectRatio(image.width.toFloat() / image.height)) {
        Image(
            bitmap = bitmap,
            contentDescription = stringResource(R.string.video_source_description),
            filterQuality = FilterQuality.Low,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            val scale = size.width / image.width
            drawCircle(
                color = Color.Red,
                radius = crop.side / 2 * scale,
                center = Offset((crop.left + crop.side / 2) * scale, (crop.top + crop.side / 2) * scale),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

private fun GrayImage.toBitmap(): Bitmap {
    val pixels = IntArray(width * height) { i ->
        val v = this[i % width, i / width]
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private fun ToneMode.label(): Int = when (this) {
    ToneMode.GRAYSCALE -> R.string.video_mode_grayscale
    ToneMode.THRESHOLD -> R.string.video_mode_threshold
    ToneMode.ORDERED_DITHER -> R.string.video_mode_ordered
    ToneMode.ERROR_DIFFUSION -> R.string.video_mode_diffusion
}
