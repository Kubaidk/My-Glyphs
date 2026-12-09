package io.github.kubaidk.myglyphs.editor

/**
 * Linear undo/redo history of immutable values. Pushing after an undo drops the redo branch;
 * the oldest entries are dropped beyond [limit].
 */
class UndoHistory<T>(initial: T, private val limit: Int = 100) {

    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    var present: T = initial
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** Makes [value] the present state. A value equal to the present one is ignored. */
    fun push(value: T) {
        if (value == present) return
        undoStack.addLast(present)
        if (undoStack.size > limit) undoStack.removeFirst()
        redoStack.clear()
        present = value
    }

    fun undo(): T {
        if (canUndo) {
            redoStack.addLast(present)
            present = undoStack.removeLast()
        }
        return present
    }

    fun redo(): T {
        if (canRedo) {
            undoStack.addLast(present)
            present = redoStack.removeLast()
        }
        return present
    }
}
