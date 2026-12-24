package io.github.kubaidk.myglyphs.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kubaidk.myglyphs.core.data.AppSettings
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.core.video.Sampling
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = true,
    /** Null until checked; re-checked on every resume (the user returns from Settings). */
    val batteryUnrestricted: Boolean? = null,
)

/** Whether Android exempts the app from battery optimisation. */
fun interface BatteryOptimization {
    fun isUnrestricted(): Boolean
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val battery: BatteryOptimization,
) : ViewModel() {

    private val batteryUnrestricted = MutableStateFlow<Boolean?>(null)

    val uiState: StateFlow<SettingsUiState> =
        combine(repository.observe(), batteryUnrestricted) { settings, unrestricted ->
            SettingsUiState(settings, isLoading = false, batteryUnrestricted = unrestricted)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun refreshBattery() {
        batteryUnrestricted.value = battery.isUnrestricted()
    }

    fun setBrightness(percent: Int) {
        viewModelScope.launch { repository.setBrightnessPercent(percent) }
    }

    fun setDefaultVideoFps(fps: Int) {
        if (fps !in Sampling.FPS_OPTIONS) return
        viewModelScope.launch { repository.setDefaultVideoFps(fps) }
    }

    fun setRulesEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setRulesEnabled(enabled) }
    }

    fun setChargingAnimation(enabled: Boolean) {
        viewModelScope.launch { repository.setChargingAnimation(enabled) }
    }
}
