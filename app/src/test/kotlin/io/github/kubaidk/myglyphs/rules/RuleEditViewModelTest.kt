package io.github.kubaidk.myglyphs.rules

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeRuleRepository
import io.github.kubaidk.myglyphs.testing.cancelAndJoinScope
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeAppCatalog : AppCatalog {
    override fun musicPlayers() = setOf("player")

    override fun launcherApps() = listOf(AppEntry("chat", "Chat"), AppEntry("mail", "Mail"))
    override fun label(packageName: String) = launcherApps().find { it.packageName == packageName }?.label ?: packageName
}

@OptIn(ExperimentalCoroutinesApi::class)
class RuleEditViewModelTest {

    private val rules = FakeRuleRepository()
    private val animations = FakeAnimationRepository()
    private val recent = RecentNotifications()
    private val renderer = FakeGlyphRenderer()
    private var glyphsOn: Boolean? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        created.forEach { it.cancelAndJoinScope() }
        Dispatchers.resetMain()
    }

    private val created = mutableListOf<RuleEditViewModel>()

    private fun viewModel(id: String? = null) =
        RuleEditViewModel(SavedStateHandle(mapOf(RuleEditViewModel.ARG_ID to id)), rules, animations, recent, FakeAppCatalog(), renderer, { glyphsOn })
            .also { created += it }

    private suspend fun ReceiveTurbine<RuleEditUiState>.awaitState(predicate: (RuleEditUiState) -> Boolean): RuleEditUiState {
        while (true) {
            val state = awaitItem()
            if (predicate(state)) return state
        }
    }

    private suspend fun animation(name: String = "Heartbeat") =
        animations.add(name, Animation(listOf(Frame.blank(100)), loop = true))

    @Test
    fun `new rule can be saved once an app and an animation are chosen`() = runTest {
        val anim = animation()
        val vm = viewModel()
        vm.uiState.test {
            assertFalse(awaitState { !it.isLoading && it.animations.isNotEmpty() }.canSave)

            vm.selectApp("chat")
            assertEquals("Chat", awaitState { it.form.packageName == "chat" }.form.appLabel)
            vm.update { it.copy(animationId = anim.id, keyword = "  mom ", channelId = " ") }
            assertTrue(awaitState { it.form.animationId == anim.id }.canSave)
            cancelAndIgnoreRemainingEvents()
        }
        vm.events.test {
            vm.save()
            assertEquals(RuleEditEvent.Closed, awaitItem())
        }
        val saved = rules.items.value.single()
        assertEquals("chat", saved.packageName)
        assertEquals("mom", saved.keyword)
        assertTrue("new rules repeat until the phone is opened", saved.repeatsUntilOpened)
        assertNull("blank channel means any channel", saved.channelId)
        assertNull("quiet hours are off", saved.quietStartMinute)
    }

    @Test
    fun `existing rule is loaded, edited and keeps its id`() = runTest {
        val anim = animation()
        rules.save(
            NotificationRule("r1", "mail", anim.id, channelId = "inbox", repeatCount = 3, quietStartMinute = 60, quietEndMinute = 120),
        )
        val vm = viewModel("r1")
        vm.uiState.test {
            val loaded = awaitState { !it.isLoading && it.form.packageName == "mail" && it.animations.isNotEmpty() }
            assertFalse(loaded.isNew)
            assertEquals("Mail", loaded.form.appLabel)
            assertEquals("inbox", loaded.form.channelId)
            assertTrue(loaded.form.quietHours)
            assertEquals(60, loaded.form.quietStartMinute)
            vm.update { it.copy(quietHours = false, repeatCount = 99, priority = -99) }
            awaitState { !it.form.quietHours }
            cancelAndIgnoreRemainingEvents()
        }
        vm.save()
        val saved = rules.items.value.single()
        assertEquals("r1", saved.id)
        assertEquals("repeat is clamped", NotificationRule.MAX_REPEAT, saved.repeatCount)
        assertEquals("priority is clamped", NotificationRule.MIN_PRIORITY, saved.priority)
        assertNull(saved.quietStartMinute)
    }

    @Test
    fun `picking a recent notification fills in its channel, picking another app clears it`() = runTest {
        recent.record("chat", "likes", Instant.EPOCH, NotificationKind.OTHER)
        val vm = viewModel()
        vm.uiState.test {
            val state = awaitState { !it.isLoading && it.recentSources.isNotEmpty() }
            val choice = RecentChoice("chat", "Chat", "likes", NotificationKind.OTHER)
            assertEquals(choice, state.recentSources.single())

            vm.selectRecent(choice)
            assertEquals(NotificationKind.OTHER, awaitState { it.form.channelId == "likes" }.form.kind)
            vm.selectApp("mail")
            assertEquals("", awaitState { it.form.packageName == "mail" }.form.channelId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `picking a recent message takes over the kind but not the per-chat channel`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            vm.selectRecent(RecentChoice("chat", "Chat", "chat-with-anna", NotificationKind.DIRECT_MESSAGE))
            val form = awaitState { it.form.packageName == "chat" }.form
            assertEquals(NotificationKind.DIRECT_MESSAGE, form.kind)
            assertEquals("", form.channelId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `kind and sender are saved and loaded`() = runTest {
        val anim = animation()
        rules.save(NotificationRule("r1", "chat", anim.id, kind = NotificationKind.CALL, sender = "Mom"))
        val vm = viewModel("r1")
        vm.uiState.test {
            val form = awaitState { !it.isLoading && it.animations.isNotEmpty() }.form
            assertEquals(NotificationKind.CALL, form.kind)
            assertEquals("Mom", form.sender)
            vm.update { it.copy(kind = NotificationKind.GROUP_MESSAGE, sender = " Dad ") }
            awaitState { it.form.kind == NotificationKind.GROUP_MESSAGE }
            cancelAndIgnoreRemainingEvents()
        }
        vm.save()
        assertEquals(NotificationKind.GROUP_MESSAGE, rules.items.value.single().kind)
        assertEquals("Dad", rules.items.value.single().sender)
    }

    @Test
    fun `repeat mode sets the count, choosing the current mode again keeps it`() {
        val form = RuleForm()
        assertEquals(RepeatMode.UNTIL_OPENED, form.repeatMode)
        RepeatMode.entries.forEach { assertEquals(it, form.withRepeatMode(it).repeatMode) }
        assertEquals(1, form.withRepeatMode(RepeatMode.ONCE).repeatCount)
        assertEquals(7, form.copy(repeatCount = 7).withRepeatMode(RepeatMode.SEVERAL_TIMES).repeatCount)
    }

    @Test
    fun `try plays the animation, a second tap stops it`() = runTest {
        val anim = animation()
        val vm = viewModel()
        vm.update { it.copy(animationId = anim.id) }
        vm.tryState.test {
            assertEquals(TryState.IDLE, awaitItem())
            vm.toggleTry()
            assertEquals(TryState.PLAYING, awaitItem())
            vm.toggleTry()
            assertEquals(TryState.IDLE, awaitItem())

            vm.update { it.withRepeatMode(RepeatMode.ONCE) }
            vm.toggleTry()
            assertEquals(TryState.PLAYING, awaitItem())
            assertEquals("ends by itself", TryState.IDLE, awaitItem())
        }
    }

    @Test
    fun `try says when Glyphs are off instead of playing`() = runTest {
        val anim = animation()
        glyphsOn = false
        val vm = viewModel()
        vm.update { it.copy(animationId = anim.id) }
        vm.toggleTry()
        assertEquals(TryState.GLYPHS_OFF, vm.tryState.value)
        assertEquals(0, renderer.renderedFrameCount)
    }

    @Test
    fun `delete removes the rule and closes`() = runTest {
        val anim = animation()
        rules.save(NotificationRule("r1", "mail", anim.id))
        val vm = viewModel("r1")
        vm.events.test {
            vm.delete()
            assertEquals(RuleEditEvent.Closed, awaitItem())
        }
        assertTrue(rules.items.value.isEmpty())
    }

    @Test
    fun `app list is loaded on demand`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertNull(awaitState { !it.isLoading }.apps)
            vm.loadApps()
            assertEquals(2, awaitState { it.apps != null }.apps?.size)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
