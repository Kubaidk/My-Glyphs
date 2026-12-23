package io.github.kubaidk.myglyphs.rules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTrackerTest {

    @Test
    fun `picking up a face-down phone counts as a look`() {
        val tracker = LookTracker()
        assertFalse(tracker.onZ(-9.8f))
        assertFalse("still turning", tracker.onZ(0f))
        assertTrue(tracker.onZ(5f))
    }

    @Test
    fun `a phone that was never face down does not count`() {
        val tracker = LookTracker()
        assertFalse(tracker.onZ(9.8f))
        assertFalse(tracker.onZ(5f))
    }
}
