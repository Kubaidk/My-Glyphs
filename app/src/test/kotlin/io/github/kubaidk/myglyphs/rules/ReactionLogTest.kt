package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.NotificationKind
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class ReactionLogTest {

    private val log = ReactionLog()

    private fun record(app: String, result: HandleResult, second: Long = 0) =
        log.record(app, NotificationKind.DIRECT_MESSAGE, result, Instant.ofEpochSecond(second))

    @Test
    fun `newest reaction is first`() {
        record("chat", HandleResult.Played("r", 1))
        record("mail", HandleResult.NoRule)
        assertEquals(
            listOf("mail" to ReactionOutcome.NO_RULE, "chat" to ReactionOutcome.PLAYED),
            log.reactions.value.map { it.packageName to it.outcome },
        )
    }

    @Test
    fun `repeated reaction is counted instead of listed again`() {
        repeat(3) { record("chat", HandleResult.CoolingDown("r"), second = it.toLong()) }
        val entry = log.reactions.value.single()
        assertEquals(3, entry.count)
        assertEquals(Instant.ofEpochSecond(2), entry.at)

        record("chat", HandleResult.Played("r", 1))
        assertEquals(listOf(1, 3), log.reactions.value.map { it.count })
    }

    @Test
    fun `notifications that never play are left out`() {
        record("music", HandleResult.Ignored(IgnoreReason.ONGOING))
        record("chat", HandleResult.Ignored(IgnoreReason.GROUP_SUMMARY))
        assertEquals(emptyList<Reaction>(), log.reactions.value)
    }

    @Test
    fun `the end of a call is told apart`() {
        record("phone", HandleResult.Rang("r", RingEnd.LOOKED_AT))
        assertEquals(ReactionOutcome.CALL_LOOKED_AT, log.reactions.value.single().outcome)
    }

    @Test
    fun `list is limited`() {
        repeat(40) { record("app$it", HandleResult.NoRule) }
        assertEquals(15, log.reactions.value.size)
        assertEquals("app39", log.reactions.value.first().packageName)
    }
}
