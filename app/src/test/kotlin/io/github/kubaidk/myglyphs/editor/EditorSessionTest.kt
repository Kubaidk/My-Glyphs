package io.github.kubaidk.myglyphs.editor

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorSessionTest {

    private val session = EditorSession(EditorContent.blank())

    private fun litCells(frame: Frame = session.selectedFrame) =
        (0 until 13).flatMap { y -> (0 until 13).map { x -> x to y } }.filter { (x, y) -> frame[x, y] > 0 }

    @Test
    fun `a stroke paints a gap-free line and is one undo step`() {
        session.startStroke(2, 6, 200)
        session.continueStroke(10, 6) // finger jumped 8 cells in one move event
        session.endStroke()

        assertEquals((2..10).map { it to 6 }, litCells())
        assertEquals(200, session.selectedFrame[5, 6])

        session.undo()
        assertTrue(litCells().isEmpty())
        assertFalse(session.canUndo)
    }

    @Test
    fun `stroke is visible before it ends, but undo waits for its end`() {
        session.startStroke(6, 6, 255)
        assertEquals(255, session.selectedFrame[6, 6])
        assertFalse(session.canUndo)

        session.endStroke()
        assertTrue(session.canUndo)
    }

    @Test
    fun `cells outside the LED mask are never painted`() {
        session.startStroke(0, 0, 255)
        session.continueStroke(12, 0)
        session.endStroke()

        assertTrue(litCells().all { (x, y) -> MatrixMask.isLed(x, y) })
        assertEquals(listOf(4, 5, 6, 7, 8).map { it to 0 }, litCells())
    }

    @Test
    fun `stroke that changes nothing adds no undo step`() {
        session.startStroke(6, 6, ERASE)
        session.endStroke()
        assertFalse(session.canUndo)
    }

    @Test
    fun `fill and clear affect only LEDs of the selected frame`() {
        session.fillFrame(100)
        assertEquals(MatrixMask.ledCount, litCells().size)

        session.clearFrame()
        assertTrue(litCells().isEmpty())
    }

    @Test
    fun `add and duplicate insert after the selection and select the new frame`() {
        session.startStroke(6, 6, 255)
        session.endStroke()

        session.duplicateFrame()
        assertEquals(1, session.selected)
        assertEquals(session.content.frames[0], session.content.frames[1])

        session.addFrame()
        assertEquals(2, session.selected)
        assertTrue(litCells().isEmpty())
        assertEquals(3, session.content.frames.size)
    }

    @Test
    fun `delete keeps at least one frame`() {
        session.addFrame()
        session.deleteFrame()
        assertEquals(1, session.content.frames.size)
        assertEquals(0, session.selected)

        assertFalse(session.canDeleteFrame)
        session.deleteFrame() // ignored, would leave no frame
        assertEquals(1, session.content.frames.size)
    }

    @Test
    fun `move reorders frames and follows the moved frame`() {
        session.setDuration(10)
        session.addFrame()
        session.setDuration(20)
        session.select(0)

        session.moveFrame(+1)
        assertEquals(listOf(20L, 10L), session.content.frames.map { it.durationMs })
        assertEquals(1, session.selected)

        session.moveFrame(+1) // already last: ignored
        assertEquals(1, session.selected)
    }

    @Test
    fun `duration can be set for one or all frames, invalid values are ignored`() {
        session.addFrame()
        session.setDuration(250)
        assertEquals(listOf(DEFAULT_FRAME_MS, 250L), session.content.frames.map { it.durationMs })

        session.setDuration(40, allFrames = true)
        assertEquals(listOf(40L, 40L), session.content.frames.map { it.durationMs })

        session.setDuration(0)
        session.setDuration(Frame.MAX_DURATION_MS + 1)
        assertEquals(listOf(40L, 40L), session.content.frames.map { it.durationMs })
    }

    @Test
    fun `undo of a deleted frame restores it and keeps the selection valid`() {
        session.addFrame()
        session.addFrame()
        session.deleteFrame()
        assertEquals(1, session.selected)

        session.undo()
        assertEquals(3, session.content.frames.size)
        session.undo()
        session.undo()
        assertEquals(1, session.content.frames.size)
        assertEquals(0, session.selected)

        session.redo()
        assertEquals(2, session.content.frames.size)
    }

    @Test
    fun `frame limit disables adding`() {
        val full = EditorContent(List(Animation.MAX_FRAMES) { Frame.blank(10) }, loop = true)
        val atLimit = EditorSession(full)

        assertFalse(atLimit.canAddFrame)
        atLimit.addFrame()
        atLimit.duplicateFrame()
        assertEquals(Animation.MAX_FRAMES, atLimit.content.frames.size)
    }

    @Test
    fun `loop is part of the undo history`() {
        session.setLoop(false)
        assertFalse(session.content.loop)
        session.undo()
        assertTrue(session.content.loop)
    }

    @Test
    fun `line covers both ends and all cells in between`() {
        assertEquals(listOf(0 to 0, 1 to 1, 2 to 2), line(0, 0, 2, 2))
        assertEquals(listOf(3 to 1, 2 to 1, 1 to 1), line(3, 1, 1, 1))
        assertEquals(5, line(0, 0, 1, 4).size)
    }

    @Test
    fun `duration input is parsed defensively`() {
        assertEquals(120L, parseDurationMs(" 120 "))
        assertNull(parseDurationMs(""))
        assertNull(parseDurationMs("0"))
        assertNull(parseDurationMs("abc"))
        assertNull(parseDurationMs("99999999999999999999"))
        assertNull(parseDurationMs((Frame.MAX_DURATION_MS + 1).toString()))
    }
}
