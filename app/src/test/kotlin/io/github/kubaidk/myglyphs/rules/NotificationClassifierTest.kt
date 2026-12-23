package io.github.kubaidk.myglyphs.rules

import io.github.kubaidk.myglyphs.core.model.NotificationKind
import io.github.kubaidk.myglyphs.rules.NotificationTraits.Companion.CALL_TYPE_INCOMING
import io.github.kubaidk.myglyphs.rules.NotificationTraits.Companion.CALL_TYPE_NONE
import io.github.kubaidk.myglyphs.rules.NotificationTraits.Companion.CALL_TYPE_ONGOING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationClassifierTest {

    private fun traits(
        category: String? = null,
        messaging: Boolean = false,
        group: Boolean = false,
        callType: Int = CALL_TYPE_NONE,
    ) = NotificationTraits(category, messaging, group, callType)

    @Test
    fun `messaging style one-to-one is a direct message`() {
        assertEquals(NotificationKind.DIRECT_MESSAGE, NotificationClassifier.kind(traits(messaging = true)))
    }

    @Test
    fun `messaging style group is a group message`() {
        assertEquals(NotificationKind.GROUP_MESSAGE, NotificationClassifier.kind(traits(messaging = true, group = true)))
    }

    @Test
    fun `message category without the style still counts as a message`() {
        assertEquals(NotificationKind.DIRECT_MESSAGE, NotificationClassifier.kind(traits(category = "msg")))
    }

    @Test
    fun `call style and call category are calls`() {
        assertEquals(NotificationKind.CALL, NotificationClassifier.kind(traits(callType = CALL_TYPE_INCOMING)))
        assertEquals(NotificationKind.CALL, NotificationClassifier.kind(traits(category = "call")))
    }

    @Test
    fun `everything else is other`() {
        assertEquals(NotificationKind.OTHER, NotificationClassifier.kind(traits(category = "social")))
        assertEquals(NotificationKind.OTHER, NotificationClassifier.kind(traits()))
    }

    @Test
    fun `only an incoming call rings`() {
        assertTrue(NotificationClassifier.isRinging(traits(callType = CALL_TYPE_INCOMING)))
        assertTrue(NotificationClassifier.isRinging(traits(category = "call").copy(hasFullScreenIntent = true)))
        assertFalse("outgoing or answered", NotificationClassifier.isRinging(traits(category = "call")))
        assertFalse(NotificationClassifier.isRinging(traits(category = "call", callType = CALL_TYPE_ONGOING)))
        assertFalse(NotificationClassifier.isRinging(traits(messaging = true)))
    }
}
