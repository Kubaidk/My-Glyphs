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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.kubaidk.myglyphs.ui.Hint
import io.github.kubaidk.myglyphs.ui.SectionCard
import io.github.kubaidk.myglyphs.ui.SwitchRow
import io.github.kubaidk.myglyphs.ui.TabHeader
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(onOpenSdkTest: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshBattery()
        onPauseOrDispose { }
    }
    SettingsContent(
        state = state,
        version = remember { appVersion(context) },
        onOpenSdkTest = onOpenSdkTest,
        onBrightness = viewModel::setBrightness,
        onDefaultFps = viewModel::setDefaultVideoFps,
        onRulesEnabled = viewModel::setRulesEnabled,
        onChargingAnimation = viewModel::setChargingAnimation,
        onOpenBatterySettings = { openBatterySettings(context) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsContent(
    state: SettingsUiState,
    version: String,
    onOpenSdkTest: () -> Unit,
    onBrightness: (Int) -> Unit,
    onDefaultFps: (Int) -> Unit,
    onRulesEnabled: (Boolean) -> Unit,
    onChargingAnimation: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    if (state.isLoading) {
        Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    val settings = state.settings
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TabHeader(stringResource(R.string.settings_title))

        SectionCard(stringResource(R.string.settings_matrix)) {
            // Local slider value while dragging; stored when the finger is lifted.
            var brightness by remember(settings.brightnessPercent) {
                mutableFloatStateOf(settings.brightnessPercent.toFloat())
            }
            Text(stringResource(R.string.settings_brightness, brightness.roundToInt()), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = brightness,
                onValueChange = { brightness = it },
                onValueChangeFinished = { onBrightness(brightness.roundToInt()) },
                valueRange = AppSettings.MIN_BRIGHTNESS.toFloat()..100f,
                steps = (100 - AppSettings.MIN_BRIGHTNESS) / 10 - 1,
            )
            Hint(stringResource(R.string.settings_brightness_hint))
            SwitchRow(
                stringResource(R.string.settings_charging),
                settings.chargingAnimation,
                onChargingAnimation,
                hint = stringResource(R.string.settings_charging_hint),
            )
        }

        SectionCard(stringResource(R.string.settings_video)) {
            Text(stringResource(R.string.settings_default_fps), style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sampling.FPS_OPTIONS.forEach { fps ->
                    FilterChip(
                        selected = fps == settings.defaultVideoFps,
                        onClick = { onDefaultFps(fps) },
                        label = { Text(stringResource(R.string.video_fps, fps)) },
                    )
                }
            }
        }

        SectionCard(stringResource(R.string.settings_notifications)) {
            SwitchRow(stringResource(R.string.settings_rules_enabled), settings.rulesEnabled, onRulesEnabled)
        }

        SectionCard(stringResource(R.string.settings_battery)) {
            state.batteryUnrestricted?.let { unrestricted ->
                Text(
                    stringResource(
                        if (unrestricted) R.string.settings_battery_unrestricted else R.string.settings_battery_optimized,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (unrestricted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                )
            }
            Hint(stringResource(R.string.settings_battery_hint))
            OutlinedButton(onClick = onOpenBatterySettings) { Text(stringResource(R.string.settings_battery_open)) }
        }

        SectionCard(stringResource(R.string.settings_about)) {
            Text(stringResource(R.string.settings_version, version), style = MaterialTheme.typography.bodyLarge)
            Hint(stringResource(R.string.settings_disclaimer))
        }

        SectionCard(stringResource(R.string.settings_developer)) {
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = onOpenSdkTest) { Text(stringResource(R.string.library_sdk_test)) }
            }
        }
    }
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

@Preview(showBackground = true, backgroundColor = 0xFF000000, heightDp = 1000)
@Composable
private fun SettingsPreview() {
    MyGlyphsTheme {
        SettingsContent(
            state = SettingsUiState(isLoading = false, batteryUnrestricted = false),
            version = "0.1",
            onOpenSdkTest = {}, onBrightness = {}, onDefaultFps = {}, onRulesEnabled = {}, onChargingAnimation = {},
            onOpenBatterySettings = {},
        )
    }
}
