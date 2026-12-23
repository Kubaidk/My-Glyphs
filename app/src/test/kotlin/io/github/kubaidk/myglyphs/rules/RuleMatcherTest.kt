package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.core.model.NotificationRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleMatcherTest {

    private val noon = 12 * 60

    private fun rule(id: String, pkg: String = "chat", priority: Int = 0, channel: String? = null, keyword: String? = null) =
        NotificationRule(id = id, packageName = pkg, animationId = "a", channelId = channel, keyword = keyword, priority = priority)

    private fun info(pkg: String = "chat", channel: String? = "messages", title: String? = "Anna", text: String? = "Lunch?") =
        NotificationInfo(key = "k", packageName = pkg, channelId = channel, title = title, text = text)

    @Test
    fun `only rules of the posting app match`() {
        val rules = listOf(rule("1", pkg = "mail"), rule("2", pkg = "chat"))
        assertEquals("2", RuleMatcher.match(rules, info(), noon)?.id)
        assertNull(RuleMatcher.match(rules, info(pkg = "other"), noon))
    }

    @Test
    fun `channel filter`() {
        val rules = listOf(rule("1", channel = "calls"))
        assertNull(RuleMatcher.match(rules, info(channel = "messages"), noon))
        assertEquals("1", RuleMatcher.match(rules, info(channel = "calls"), noon)?.id)
        assertNull(RuleMatcher.match(rules, info(channel = null), noon))
    }

    @Test
    fun `keyword is case-insensitive in title or text and null-safe`() {
        val rules = listOf(rule("1", keyword = "lunch"))
        assertEquals("1", RuleMatcher.match(rules, info(), noon)?.id) // in text
        assertEquals("1", RuleMatcher.match(rules, info(title = "LUNCH", text = null), noon)?.id)
        assertNull(RuleMatcher.match(rules, info(title = null, text = null), noon))
        assertNull(RuleMatcher.match(rules, info(text = "Dinner?"), noon))
    }

    @Test
    fun `highest priority wins, ties by id, disabled rules never match`() {
        val rules = listOf(
            rule("b", priority = 1),
            rule("a", priority = 1),
            rule("c", priority = 5).copy(enabled = false),
            rule("d", priority = -3),
        )
        assertEquals("a", RuleMatcher.match(rules, info(), noon)?.id)
    }

    @Test
    fun `kind filter tells messages, calls and the rest apart`() {
        val rules = listOf(
            rule("dm").copy(kind = NotificationKind.DIRECT_MESSAGE),
            rule("group").copy(kind = NotificationKind.GROUP_MESSAGE),
        )
        assertEquals("dm", RuleMatcher.match(rules, info().copy(kind = NotificationKind.DIRECT_MESSAGE), noon)?.id)
        assertEquals("group", RuleMatcher.match(rules, info().copy(kind = NotificationKind.GROUP_MESSAGE), noon)?.id)
        assertNull(RuleMatcher.match(rules, info().copy(kind = NotificationKind.OTHER), noon))
    }

    @Test
    fun `sender is matched by name, the title is used when the app gives no sender`() {
        val rules = listOf(rule("1").copy(sender = "anna"))
        assertEquals("1", RuleMatcher.match(rules, info(title = "Friends").copy(sender = "Anna B."), noon)?.id)
        assertEquals("1", RuleMatcher.match(rules, info(title = "Anna"), noon)?.id)
        assertNull(RuleMatcher.match(rules, info(title = "Anna and others").copy(sender = "Bob"), noon))
    }

    @Test
    fun `more specific rule wins at the same priority`() {
        val anything = rule("a")
        val dm = rule("b").copy(kind = NotificationKind.DIRECT_MESSAGE)
        val dmFromAnna = dm.copy(id = "c", sender = "Anna")
        val info = info().copy(kind = NotificationKind.DIRECT_MESSAGE)
        assertEquals("c", RuleMatcher.match(listOf(anything, dm, dmFromAnna), info, noon)?.id)
        assertEquals("a", RuleMatcher.match(listOf(anything.copy(priority = 1), dm, dmFromAnna), info, noon)?.id)
    }

    @Test
    fun `a rule in quiet hours is skipped, a lower one may still match`() {
        val night = rule("night", priority = 5).copy(quietStartMinute = 11 * 60, quietEndMinute = 13 * 60)
        val rules = listOf(night, rule("fallback"))
        assertEquals("fallback", RuleMatcher.match(rules, info(), noon)?.id)
        assertEquals("night", RuleMatcher.match(rules, info(), 14 * 60)?.id)
    }

    @Test
    fun `quiet hours over midnight`() {
        val rule = rule("1").copy(quietStartMinute = 22 * 60, quietEndMinute = 7 * 60)
        assertTrue(RuleMatcher.isQuiet(rule, 23 * 60))
        assertTrue(RuleMatcher.isQuiet(rule, 0))
        assertTrue(RuleMatcher.isQuiet(rule, 6 * 60 + 59))
        assertFalse(RuleMatcher.isQuiet(rule, 7 * 60)) // end is exclusive
        assertFalse(RuleMatcher.isQuiet(rule, noon))
    }

    @Test
    fun `equal start and end means never quiet`() {
        val rule = rule("1").copy(quietStartMinute = 8 * 60, quietEndMinute = 8 * 60)
        assertFalse(RuleMatcher.isQuiet(rule, 8 * 60))
    }
}
