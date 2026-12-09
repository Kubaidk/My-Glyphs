package io.github.kubaidk.myglyphs.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoHistoryTest {

    @Test
    fun `undo and redo walk through pushed values`() {
        val history = UndoHistory("a")
        history.push("b")
        history.push("c")

        assertEquals("b", history.undo())
        assertEquals("a", history.undo())
        assertFalse(history.canUndo)
        assertEquals("a", history.undo()) // nothing more to undo
        assertEquals("b", history.redo())
        assertEquals("c", history.redo())
        assertFalse(history.canRedo)
    }

    @Test
    fun `push after undo drops the redo branch`() {
        val history = UndoHistory("a")
        history.push("b")
        history.undo()
        history.push("x")

        assertFalse(history.canRedo)
        assertEquals("a", history.undo())
    }

    @Test
    fun `pushing the present value is ignored`() {
        val history = UndoHistory("a")
        history.push("a")
        assertFalse(history.canUndo)
    }

    @Test
    fun `oldest entries are dropped beyond the limit`() {
        val history = UndoHistory(0, limit = 3)
        (1..5).forEach(history::push)

        repeat(10) { history.undo() }
        assertEquals(2, history.present)
        assertTrue(history.canRedo)
    }
}
