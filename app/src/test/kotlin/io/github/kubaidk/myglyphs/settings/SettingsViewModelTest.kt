package io.github.kubaidk.myglyphs.settings

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.testing.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val repository = FakeSettingsRepository()
    private var unrestricted = false
    private val vm by lazy { SettingsViewModel(repository) { unrestricted } }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun ReceiveTurbine<SettingsUiState>.awaitState(predicate: (SettingsUiState) -> Boolean): SettingsUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    @Test
    fun `changes are stored`() = runTest {
        vm.setBrightness(40)
        vm.setDefaultVideoFps(20)
        vm.setRulesEnabled(false)
        vm.setChargingAnimation(true)
        val settings = repository.settings.value
        assertEquals(40, settings.brightnessPercent)
        assertEquals(20, settings.defaultVideoFps)
        assertFalse(settings.rulesEnabled)
        assertEquals(true, settings.chargingAnimation)
    }

    @Test
    fun `unsupported frame rates are ignored`() = runTest {
        vm.setDefaultVideoFps(7)
        assertEquals(10, repository.settings.value.defaultVideoFps)
    }

    @Test
    fun `battery state is re-checked on refresh`() = runTest {
        vm.uiState.test {
            vm.refreshBattery()
            awaitState { it.batteryUnrestricted == false }
            unrestricted = true
            vm.refreshBattery()
            awaitState { it.batteryUnrestricted == true }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
