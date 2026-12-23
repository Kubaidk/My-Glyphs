package io.github.kubaidk.myglyphs.rules

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeRuleRepository
import io.github.kubaidk.myglyphs.testing.cancelAndJoinScope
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
class RulesViewModelTest {

    private val rules = FakeRuleRepository()
    private val animations = FakeAnimationRepository()
    private var granted = false
    private val vm by lazy { RulesViewModel(rules, animations, { granted }, FakeAppCatalog()) }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        vm.cancelAndJoinScope()
        Dispatchers.resetMain()
    }

    private suspend fun ReceiveTurbine<RulesUiState>.awaitState(predicate: (RulesUiState) -> Boolean): RulesUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    @Test
    fun `rules are listed with app label and animation name`() = runTest {
        val anim = animations.add("Heartbeat", Animation(listOf(Frame.blank(100)), loop = true))
        rules.save(NotificationRule("r1", "chat", anim.id))
        vm.uiState.test {
            val item = awaitState { it.rules.isNotEmpty() }.rules.single()
            assertEquals("Chat", item.appLabel)
            assertEquals("Heartbeat", item.animationName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `access is re-checked on refresh`() = runTest {
        vm.uiState.test {
            vm.refreshAccess()
            awaitState { it.accessGranted == false }
            granted = true
            vm.refreshAccess()
            awaitState { it.accessGranted == true }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toggling a rule updates the repository`() = runTest {
        rules.save(NotificationRule("r1", "chat", "a"))
        vm.setEnabled("r1", false)
        assertFalse(rules.items.value.single().enabled)
    }
}
