package io.github.kubaidk.myglyphs.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.AppSettings
import io.github.kubaidk.myglyphs.core.video.Sampling
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshBattery()
        onPauseOrDispose { }
    }
    SettingsContent(
        state = state,
        version = remember { appVersion(context) },
        onBack = onBack,
        onBrightness = viewModel::setBrightness,
        onDefaultFps = viewModel::setDefaultVideoFps,
        onRulesEnabled = viewModel::setRulesEnabled,
        onOpenBatterySettings = { openBatterySettings(context) },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsContent(
    state: SettingsUiState,
    version: String,
    onBack: () -> Unit,
    onBrightness: (Int) -> Unit,
    onDefaultFps: (Int) -> Unit,
    onRulesEnabled: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) } },
                title = { Text(stringResource(R.string.settings_title)) },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding)) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            return@Scaffold
        }
        val settings = state.settings
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.settings_matrix), style = MaterialTheme.typography.titleMedium)
            // Local slider value while dragging; stored when the finger is lifted.
            var brightness by remember(settings.brightnessPercent) {
                mutableFloatStateOf(settings.brightnessPercent.toFloat())
            }
            Text(stringResource(R.string.settings_brightness, brightness.roundToInt()))
            Slider(
                value = brightness,
                onValueChange = { brightness = it },
                onValueChangeFinished = { onBrightness(brightness.roundToInt()) },
                valueRange = AppSettings.MIN_BRIGHTNESS.toFloat()..100f,
                steps = (100 - AppSettings.MIN_BRIGHTNESS) / 10 - 1,
            )
            Hint(stringResource(R.string.settings_brightness_hint))

            HorizontalDivider()
            Text(stringResource(R.string.settings_video), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_default_fps))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sampling.FPS_OPTIONS.forEach { fps ->
                    FilterChip(
                        selected = fps == settings.defaultVideoFps,
                        onClick = { onDefaultFps(fps) },
                        label = { Text(stringResource(R.string.video_fps, fps)) },
                    )
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.settings_notifications), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_rules_enabled), Modifier.weight(1f))
                Switch(checked = settings.rulesEnabled, onCheckedChange = onRulesEnabled)
            }

            HorizontalDivider()
            Text(stringResource(R.string.settings_battery), style = MaterialTheme.typography.titleMedium)
            state.batteryUnrestricted?.let { unrestricted ->
                Text(
                    stringResource(
                        if (unrestricted) R.string.settings_battery_unrestricted else R.string.settings_battery_optimized,
                    ),
                )
            }
            Hint(stringResource(R.string.settings_battery_hint))
            OutlinedButton(onClick = onOpenBatterySettings) { Text(stringResource(R.string.settings_battery_open)) }

            HorizontalDivider()
            Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_version, version))
            Hint(stringResource(R.string.settings_disclaimer))
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun appVersion(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

private fun openBatterySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        // Some devices have no such screen; nothing else to open.
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    MyGlyphsTheme {
        SettingsContent(
            state = SettingsUiState(isLoading = false, batteryUnrestricted = false),
            version = "0.1",
            onBack = {}, onBrightness = {}, onDefaultFps = {}, onRulesEnabled = {}, onOpenBatterySettings = {},
        )
    }
}
