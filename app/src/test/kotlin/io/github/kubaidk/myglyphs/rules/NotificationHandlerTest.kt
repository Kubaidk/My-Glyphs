package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeRuleRepository
import io.github.kubaidk.myglyphs.testing.FakeSettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationHandlerTest {

    private var now = Instant.parse("2026-12-10T12:00:00Z")
    private val clock = object : Clock() {
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
    }
    private val rules = FakeRuleRepository()
    private val animations = FakeAnimationRepository()
    private val renderer = FakeGlyphRenderer()
    private val settings = FakeSettingsRepository()
    private val look = CompletableDeferred<Unit>()
    private val screenOn = CompletableDeferred<Unit>()
    private var inUse = false
    private var glyphsOn: Boolean? = null
    private val phoneUse = object : PhoneUse {
        override val isInUse get() = inUse
        override suspend fun awaitScreenOn() = screenOn.await()
    }
    private val handler = NotificationHandler(
        rules, animations, renderer, settings, { look.await() }, phoneUse, { glyphsOn }, { delay(it) }, clock, ownPackage = "me", cooldownMs = 5_000,
    )

    private val call = NotificationInfo(
        "call", "phone", "calls", "Mom", null, isOngoing = true, isForegroundService = true,
        kind = NotificationKind.CALL, sender = "Mom", isRinging = true,
    )

    /** Starts the call like the service does and lets it ring for a moment. */
    private fun TestScope.ring(info: NotificationInfo = call): Deferred<HandleResult> {
        val result = async(start = CoroutineStart.UNDISPATCHED) { handler.onPosted(info) }
        advanceTimeBy(1_000)
        runCurrent()
        return result
    }

    private fun info(pkg: String = "chat", ongoing: Boolean = false, summary: Boolean = false, fgs: Boolean = false) =
        NotificationInfo("key", pkg, "messages", "t", "x", isOngoing = ongoing, isGroupSummary = summary, isForegroundService = fgs)

    private suspend fun ruleFor(pkg: String, frames: Int = 2, repeat: Int = 1): NotificationRule {
        val saved = animations.add("A", Animation(List(frames) { Frame.blank(50) }, loop = true))
        return rules.save(NotificationRule(id = "r-$pkg", packageName = pkg, animationId = saved.id, repeatCount = repeat))
    }

    @Test
    fun `matching notification plays the animation repeatCount times without looping`() = runTest {
        val rule = ruleFor("chat", frames = 2, repeat = 3)

        assertEquals(HandleResult.Played(rule.id, 3), handler.onPosted(info()))
        assertEquals(6, renderer.renderedFrameCount)
    }

    @Test
    fun `rule until opened loops until the screen turns on`() = runTest {
        val rule = ruleFor("chat", repeat = NotificationRule.REPEAT_UNTIL_OPENED)
        val result = ring(info())
        advanceTimeBy(60_000)
        assertTrue(result.isActive)
        screenOn.complete(Unit)
        assertEquals(HandleResult.Looped(rule.id, RingEnd.LOOKED_AT), result.await())
        assertTrue(renderer.state.value is PlaybackState.Idle)
    }

    @Test
    fun `turning the phone over also ends the loop`() = runTest {
        val rule = ruleFor("chat", repeat = NotificationRule.REPEAT_UNTIL_OPENED)
        val result = ring(info())
        look.complete(Unit)
        assertEquals(HandleResult.Looped(rule.id, RingEnd.LOOKED_AT), result.await())
    }

    @Test
    fun `removed notification ends the loop and may play again at once`() = runTest {
        val rule = ruleFor("chat", repeat = NotificationRule.REPEAT_UNTIL_OPENED)
        val first = ring(info())
        handler.onRemoved("another")
        runCurrent()
        assertTrue(first.isActive)
        handler.onRemoved("key")
        assertEquals(HandleResult.Looped(rule.id, RingEnd.REMOVED), first.await())

        val second = ring(info())
        assertTrue(second.isActive)
        handler.onRemoved("key")
        second.await()
    }

    @Test
    fun `update of a looping notification does not stop it`() = runTest {
        val rule = ruleFor("chat", repeat = NotificationRule.REPEAT_UNTIL_OPENED)
        val result = ring(info())
        assertEquals(HandleResult.CoolingDown(rule.id), handler.onPosted(info()))
        assertTrue(result.isActive)
        handler.onRemoved("key")
        assertEquals(HandleResult.Looped(rule.id, RingEnd.REMOVED), result.await())
    }

    @Test
    fun `loop ends after half an hour at the latest`() = runTest {
        val rule = ruleFor("chat", repeat = NotificationRule.REPEAT_UNTIL_OPENED)
        assertEquals(HandleResult.Looped(rule.id, RingEnd.TIMEOUT), handler.onPosted(info()))
    }

    @Test
    fun `rule until opened plays once while the phone is in use`() = runTest {
        inUse = true
        val rule = ruleFor("chat", frames = 2, repeat = NotificationRule.REPEAT_UNTIL_OPENED)
        assertEquals(HandleResult.Played(rule.id, 1), handler.onPosted(info()))
        assertEquals(2, renderer.renderedFrameCount)
    }

    @Test
    fun `opening the phone also stops a counted repeat`() = runTest {
        ruleFor("chat", frames = 100, repeat = 10)
        val result = ring(info())
        screenOn.complete(Unit)
        assertTrue(result.await() is HandleResult.Played)
        assertTrue(renderer.renderedFrameCount < 100)
    }

    private suspend fun reminderRule() = ruleFor("chat", frames = 2, repeat = NotificationRule.REMIND_UNTIL_OPENED)

    private fun TestScope.advanceMinutes(minutes: Int) {
        advanceTimeBy(minutes * 60_000L)
        runCurrent()
    }

    @Test
    fun `reminder plays again every ten minutes until the screen turns on`() = runTest {
        val rule = reminderRule()
        val result = ring(info())
        assertEquals(2, renderer.renderedFrameCount)
        advanceMinutes(11)
        assertEquals(4, renderer.renderedFrameCount)
        advanceMinutes(10)
        assertEquals(6, renderer.renderedFrameCount)

        screenOn.complete(Unit)
        assertEquals(HandleResult.Looped(rule.id, RingEnd.LOOKED_AT), result.await())
        advanceMinutes(30)
        assertEquals(6, renderer.renderedFrameCount)
    }

    @Test
    fun `reminders end when the notification is removed or the rule is switched off`() = runTest {
        val rule = reminderRule()
        val removed = ring(info())
        handler.onRemoved("key")
        assertEquals(HandleResult.Looped(rule.id, RingEnd.REMOVED), removed.await())

        val switchedOff = ring(info())
        rules.setEnabled(rule.id, false)
        val before = renderer.renderedFrameCount
        advanceMinutes(11)
        assertEquals(HandleResult.Looped(rule.id, RingEnd.REPLACED), switchedOff.await())
        assertEquals(before, renderer.renderedFrameCount)
    }

    @Test
    fun `a newer message takes over the reminders of its rule`() = runTest {
        val rule = reminderRule()
        val first = ring(info())
        now = now.plusSeconds(60)
        val second = ring(info().copy(key = "second"))
        assertEquals(HandleResult.Looped(rule.id, RingEnd.REPLACED), first.await())
        advanceMinutes(11)
        assertEquals("only one series of reminders", 6, renderer.renderedFrameCount)
        handler.onRemoved("second")
        second.await()
    }

    @Test
    fun `reminders pause in quiet hours and give up after eight hours`() = runTest {
        val rule = rules.save(reminderRule().copy(quietStartMinute = 22 * 60, quietEndMinute = 7 * 60))
        val result = ring(info())
        now = now.plusSeconds(11 * 3600) // 23:00
        advanceMinutes(11)
        assertEquals("quiet", 2, renderer.renderedFrameCount)
        now = now.plusSeconds(10 * 3600) // 9:00
        advanceMinutes(10)
        assertEquals("plays again", 4, renderer.renderedFrameCount)
        assertEquals(HandleResult.Looped(rule.id, RingEnd.TIMEOUT), result.await())
    }

    @Test
    fun `own, ongoing, summary and foreground service notifications are ignored`() = runTest {
        ruleFor("me")
        ruleFor("chat")
        for (ignored in listOf(info(pkg = "me"), info(ongoing = true), info(summary = true), info(fgs = true))) {
            assertTrue(handler.onPosted(ignored) is HandleResult.Ignored)
        }
        assertEquals(0, renderer.renderedFrameCount)
    }

    @Test
    fun `master switch off ignores every notification`() = runTest {
        ruleFor("chat")
        settings.setRulesEnabled(false)
        assertEquals(HandleResult.Ignored(IgnoreReason.RULES_DISABLED), handler.onPosted(info()))
        assertEquals(0, renderer.renderedFrameCount)
    }

    @Test
    fun `nothing plays while Glyphs are off in the phone settings`() = runTest {
        ruleFor("chat")
        ruleFor("phone")
        glyphsOn = false
        assertEquals(HandleResult.Ignored(IgnoreReason.GLYPHS_OFF), handler.onPosted(info()))
        assertEquals(HandleResult.Ignored(IgnoreReason.GLYPHS_OFF), handler.onPosted(call))
        assertEquals(0, renderer.renderedFrameCount)

        glyphsOn = true
        assertTrue("no cooldown was started", handler.onPosted(info()) is HandleResult.Played)
    }

    @Test
    fun `app without a rule does nothing`() = runTest {
        assertEquals(HandleResult.NoRule, handler.onPosted(info(pkg = "unknown")))
    }

    @Test
    fun `notifications of the same app within the cooldown play only once`() = runTest {
        val rule = ruleFor("chat")
        ruleFor("mail")

        assertTrue(handler.onPosted(info()) is HandleResult.Played)
        now = now.plusSeconds(2)
        assertEquals(HandleResult.CoolingDown(rule.id), handler.onPosted(info()))
        assertTrue("other apps are not affected", handler.onPosted(info(pkg = "mail")) is HandleResult.Played)

        now = now.plusSeconds(4)
        assertTrue(handler.onPosted(info()) is HandleResult.Played)
    }

    @Test
    fun `a different rule of the same app is not held back by the cooldown`() = runTest {
        val anything = ruleFor("chat")
        rules.save(anything.copy(id = "dm", kind = NotificationKind.DIRECT_MESSAGE))
        assertTrue(handler.onPosted(info()) is HandleResult.Played)
        assertEquals(HandleResult.Played("dm", 1), handler.onPosted(info().copy(kind = NotificationKind.DIRECT_MESSAGE)))
    }

    @Test
    fun `call loops until its notification is removed, updates do not restart it`() = runTest {
        val rule = ruleFor("phone")
        val result = ring()
        assertTrue(result.isActive)
        assertTrue(renderer.state.value is PlaybackState.Playing)
        assertEquals(HandleResult.Ignored(IgnoreReason.ALREADY_RINGING), handler.onPosted(call))
        screenOn.complete(Unit) // an incoming call turns the screen on by itself
        runCurrent()
        assertTrue(result.isActive)

        handler.onRemoved(call.key)
        assertEquals(HandleResult.Rang(rule.id, RingEnd.REMOVED), result.await())
        assertTrue(renderer.state.value is PlaybackState.Idle)
    }

    @Test
    fun `answering stops the animation`() = runTest {
        val rule = ruleFor("phone")
        val result = ring()
        handler.onPosted(call.copy(isRinging = false))
        assertEquals(HandleResult.Rang(rule.id, RingEnd.ANSWERED), result.await())
    }

    @Test
    fun `looking at the phone stops the animation for the rest of the call`() = runTest {
        val rule = ruleFor("phone")
        val result = ring()
        look.complete(Unit)
        assertEquals(HandleResult.Rang(rule.id, RingEnd.LOOKED_AT), result.await())
        assertTrue(renderer.state.value is PlaybackState.Idle)
        assertEquals(HandleResult.Ignored(IgnoreReason.CALL_ALREADY_HANDLED), handler.onPosted(call))

        handler.onRemoved(call.key)
        assertTrue("the next call plays again", handler.onPosted(call) is HandleResult.Rang)
    }

    @Test
    fun `ringing ends after a minute at the latest`() = runTest {
        val rule = ruleFor("phone")
        assertEquals(HandleResult.Rang(rule.id, RingEnd.TIMEOUT), handler.onPosted(call))
    }

    @Test
    fun `a message does not replace a ringing call`() = runTest {
        ruleFor("phone")
        ruleFor("chat")
        val result = ring()
        assertEquals(HandleResult.Ignored(IgnoreReason.CALL_IN_PROGRESS), handler.onPosted(info()))
        assertTrue(result.isActive)
        handler.onRemoved(call.key)
        result.await()
    }

    @Test
    fun `call without a rule does nothing, ongoing call is ignored`() = runTest {
        assertEquals(HandleResult.NoRule, handler.onPosted(call))
        ruleFor("phone")
        assertTrue(handler.onPosted(call.copy(isRinging = false)) is HandleResult.Ignored)
        assertEquals(0, renderer.renderedFrameCount)
    }

    @Test
    fun `rule whose animation was deleted is reported, not crashed on`() = runTest {
        val rule = rules.save(NotificationRule(id = "r", packageName = "chat", animationId = "gone"))
        assertEquals(HandleResult.AnimationMissing(rule.id), handler.onPosted(info()))
    }

    @Test
    fun `repeats are capped so the animation stays within the frame limit`() = runTest {
        val rule = ruleFor("chat", frames = Animation.MAX_FRAMES / 2 + 1, repeat = 10)
        assertEquals(HandleResult.Played(rule.id, 1), handler.onPosted(info()))
    }
}
