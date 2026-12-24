package io.github.kubaidk.myglyphs.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRuleTest {

    private fun rule() = NotificationRule(id = "r", packageName = "chat", animationId = "a")

    private fun invalid(block: () -> Unit) {
        try {
            block()
        } catch (_: IllegalArgumentException) {
            return
        }
        throw AssertionError("expected IllegalArgumentException")
    }

    @Test
    fun `valid rule`() {
        assertFalse(rule().hasQuietHours)
        assertTrue(rule().copy(quietStartMinute = 1320, quietEndMinute = 420).hasQuietHours)
    }

    @Test
    fun `repeat count and priority are bounded`() {
        assertTrue(rule().copy(repeatCount = 0).repeatsUntilOpened)
        assertFalse(rule().repeatsUntilOpened)
        assertTrue(rule().copy(repeatCount = -1).remindsUntilOpened)
        invalid { rule().copy(repeatCount = -2) }
        invalid { rule().copy(repeatCount = NotificationRule.MAX_REPEAT + 1) }
        invalid { rule().copy(priority = NotificationRule.MAX_PRIORITY + 1) }
    }

    @Test
    fun `quiet hours need both ends within a day`() {
        invalid { rule().copy(quietStartMinute = 60) }
        invalid { rule().copy(quietEndMinute = 60) }
        invalid { rule().copy(quietStartMinute = 60, quietEndMinute = NotificationRule.MINUTES_PER_DAY) }
    }

    @Test
    fun `blank package, animation or keyword are rejected`() {
        invalid { rule().copy(packageName = " ") }
        invalid { rule().copy(animationId = "") }
        invalid { rule().copy(keyword = " ") }
    }
}
