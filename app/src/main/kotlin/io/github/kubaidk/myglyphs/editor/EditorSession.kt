package io.github.kubaidk.myglyphs.editor

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import kotlin.math.abs

/** The editable part of an animation; one undo step is one change of this value. */
data class EditorContent(val frames: List<Frame>, val loop: Boolean) {
    init {
        require(frames.isNotEmpty()) { "At least one frame is needed" }
    }

    fun toAnimation() = Animation(frames, loop)

    companion object {
        fun from(animation: Animation) = EditorContent(animation.frames, animation.loop)
        fun blank(durationMs: Long = DEFAULT_FRAME_MS) = EditorContent(listOf(Frame.blank(durationMs)), loop = true)
    }
}

const val DEFAULT_FRAME_MS = 100L

/** Brightness used to erase. */
const val ERASE = 0

/**
 * All editing operations of the pixel editor, as plain Kotlin (unit-tested without Android).
 *
 * A stroke (finger down → move → up) is shown immediately but becomes one undo step only when
 * it ends. Operations that would break model limits (last frame, [Animation.MAX_FRAMES]) are
 * ignored instead of throwing, so a UI glitch can never crash the editor.
 */
class EditorSession(initial: EditorContent) {

    private val history = UndoHistory(initial)
    private var stroke: Stroke? = null

    /** Current content including a stroke in progress. */
    var content: EditorContent = initial
        private set

    var selected: Int = 0
        private set

    val selectedFrame: Frame get() = content.frames[selected]
    val canUndo: Boolean get() = history.canUndo && stroke == null
    val canRedo: Boolean get() = history.canRedo && stroke == null
    val canAddFrame: Boolean get() = content.frames.size < Animation.MAX_FRAMES
    val canDeleteFrame: Boolean get() = content.frames.size > 1

    fun select(index: Int) {
        if (stroke == null && index in content.frames.indices) selected = index
    }

    // --- Drawing ------------------------------------------------------------------------

    fun startStroke(x: Int, y: Int, brightness: Int) {
        require(brightness in 0..255) { "Brightness must be in 0..255" }
        endStroke()
        stroke = Stroke(brightness, x, y)
        paint(listOf(x to y), brightness)
    }

    /** Paints all cells on the straight line from the previous point, so fast moves leave no gaps. */
    fun continueStroke(x: Int, y: Int) {
        val current = stroke ?: return
        if (x == current.lastX && y == current.lastY) return
        paint(line(current.lastX, current.lastY, x, y), current.brightness)
        stroke = current.copy(lastX = x, lastY = y)
    }

    fun endStroke() {
        if (stroke == null) return
        stroke = null
        history.push(content) // no-op if the stroke changed nothing
    }

    private fun paint(cells: List<Pair<Int, Int>>, brightness: Int) {
        val pixels = selectedFrame.toIntArray()
        var changed = false
        for ((x, y) in cells) {
            if (!MatrixMask.isLed(x, y)) continue
            val i = y * MATRIX_SIZE + x
            if (pixels[i] != brightness) {
                pixels[i] = brightness
                changed = true
            }
        }
        if (changed) content = content.replaceFrame(selected, Frame(pixels, selectedFrame.durationMs))
    }

    fun clearFrame() = fillFrame(ERASE)

    /** Sets every LED of the selected frame to [brightness]. */
    fun fillFrame(brightness: Int) {
        require(brightness in 0..255) { "Brightness must be in 0..255" }
        val pixels = IntArray(MATRIX_CELLS) { if (MatrixMask.isLed(it)) brightness else 0 }
        commit(content.replaceFrame(selected, Frame(pixels, selectedFrame.durationMs)))
    }

    // --- Timeline -----------------------------------------------------------------------

    /** Adds an empty frame after the selected one, with the same duration. */
    fun addFrame() {
        if (!canAddFrame) return
        insertAfterSelected(Frame.blank(selectedFrame.durationMs))
    }

    fun duplicateFrame() {
        if (!canAddFrame) return
        insertAfterSelected(selectedFrame)
    }

    private fun insertAfterSelected(frame: Frame) {
        val frames = content.frames.toMutableList().apply { add(selected + 1, frame) }
        commit(content.copy(frames = frames), newSelection = selected + 1)
    }

    fun deleteFrame() {
        if (!canDeleteFrame) return
        val frames = content.frames.toMutableList().apply { removeAt(selected) }
        commit(content.copy(frames = frames), newSelection = minOf(selected, frames.lastIndex))
    }

    /** Moves the selected frame by [offset] positions (-1 = left, +1 = right). */
    fun moveFrame(offset: Int) {
        val target = selected + offset
        if (target !in content.frames.indices || offset == 0) return
        val frames = content.frames.toMutableList()
        frames.add(target, frames.removeAt(selected))
        commit(content.copy(frames = frames), newSelection = target)
    }

    /** Ignored if [durationMs] is outside 1..[Frame.MAX_DURATION_MS]. */
    fun setDuration(durationMs: Long, allFrames: Boolean = false) {
        if (durationMs !in 1..Frame.MAX_DURATION_MS) return
        val frames = content.frames.mapIndexed { i, frame ->
            if (allFrames || i == selected) frame.withDuration(durationMs) else frame
        }
        commit(content.copy(frames = frames))
    }

    fun setLoop(loop: Boolean) = commit(content.copy(loop = loop))

    // --- History ------------------------------------------------------------------------

    fun undo() {
        if (canUndo) restore(history.undo())
    }

    fun redo() {
        if (canRedo) restore(history.redo())
    }

    private fun restore(restored: EditorContent) {
        content = restored
        selected = selected.coerceAtMost(restored.frames.lastIndex)
    }

    private fun commit(newContent: EditorContent, newSelection: Int = selected) {
        endStroke()
        history.push(newContent)
        content = history.present
        selected = newSelection.coerceIn(content.frames.indices)
    }

    private data class Stroke(val brightness: Int, val lastX: Int, val lastY: Int)
}

private fun EditorContent.replaceFrame(index: Int, frame: Frame) =
    copy(frames = frames.toMutableList().apply { set(index, frame) })

private fun Frame.withDuration(durationMs: Long) = Frame(toIntArray(), durationMs)

/** Cells on the line between two cells (Bresenham), both ends included. */
internal fun line(x0: Int, y0: Int, x1: Int, y1: Int): List<Pair<Int, Int>> {
    val cells = mutableListOf<Pair<Int, Int>>()
    val dx = abs(x1 - x0)
    val dy = -abs(y1 - y0)
    val sx = if (x0 < x1) 1 else -1
    val sy = if (y0 < y1) 1 else -1
    var err = dx + dy
    var x = x0
    var y = y0
    while (true) {
        cells += x to y
        if (x == x1 && y == y1) break
        val e2 = 2 * err
        if (e2 >= dy) { err += dy; x += sx }
        if (e2 <= dx) { err += dx; y += sy }
    }
    return cells
}

/** Parses the frame duration typed by the user; null if it is not a valid duration. */
fun parseDurationMs(text: String): Long? =
    text.trim().toLongOrNull()?.takeIf { it in 1..Frame.MAX_DURATION_MS }
