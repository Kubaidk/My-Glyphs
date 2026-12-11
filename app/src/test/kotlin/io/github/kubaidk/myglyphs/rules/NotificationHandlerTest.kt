package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.testing.FakeAnimationRepository
import io.github.kubaidk.myglyphs.testing.FakeRuleRepository
import io.github.kubaidk.myglyphs.testing.FakeSettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    private val handler =
        NotificationHandler(rules, animations, renderer, settings, clock, ownPackage = "me", cooldownMs = 5_000)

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
        assertEquals(HandleResult.Ignored("rules disabled"), handler.onPosted(info()))
        assertEquals(0, renderer.renderedFrameCount)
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
