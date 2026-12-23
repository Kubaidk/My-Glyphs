package io.github.kubaidk.myglyphs.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import io.github.kubaidk.myglyphs.ui.theme.AccentRed
import io.github.kubaidk.myglyphs.ui.theme.LedOff
import io.github.kubaidk.myglyphs.ui.theme.LedOn

/**
 * Drawable 13×13 matrix. Reports touched cells; the ViewModel decides what to paint.
 * [onionFrame] is drawn faintly in [onionColor] where the current frame is dark.
 */
@Composable
fun EditorCanvas(
    frame: Frame,
    onionFrame: Frame?,
    onStrokeStart: (x: Int, y: Int) -> Unit,
    onStrokeMove: (x: Int, y: Int) -> Unit,
    onStrokeEnd: () -> Unit,
    modifier: Modifier = Modifier,
    ledColor: Color = LedOn,
    offColor: Color = LedOff,
    onionColor: Color = AccentRed,
) {
    // pointerInput(Unit) keeps running across recompositions, so it must read the latest
    // callbacks through these states instead of capturing the first ones.
    val start by rememberUpdatedState(onStrokeStart)
    val move by rememberUpdatedState(onStrokeMove)
    val end by rememberUpdatedState(onStrokeEnd)

    Canvas(
        modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {
                fun cellOf(position: Offset): Pair<Int, Int>? {
                    val cell = size.width.toFloat() / MATRIX_SIZE
                    val x = (position.x / cell).toInt()
                    val y = (position.y / cell).toInt()
                    val inside = position.x >= 0 && position.y >= 0 && x < MATRIX_SIZE && y < MATRIX_SIZE
                    return if (inside) x to y else null
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume() // also keeps a scrolling parent from taking the stroke
                    val first = cellOf(down.position) ?: return@awaitEachGesture
                    start(first.first, first.second)
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            cellOf(change.position)?.let { (x, y) -> move(x, y) }
                        }
                    } finally {
                        end() // also when the gesture is cancelled
                    }
                }
            },
    ) {
        val cell = size.minDimension / MATRIX_SIZE
        val radius = cell * 0.42f
        for (y in 0 until MATRIX_SIZE) {
            for (x in 0 until MATRIX_SIZE) {
                if (!MatrixMask.isLed(x, y)) continue
                val center = Offset((x + 0.5f) * cell, (y + 0.5f) * cell)
                val brightness = frame[x, y]
                val onion = onionFrame?.get(x, y) ?: 0
                val color = when {
                    brightness > 0 -> lerp(offColor, ledColor, 0.25f + 0.75f * brightness / 255f)
                    onion > 0 -> lerp(offColor, onionColor, 0.2f + 0.35f * onion / 255f)
                    else -> offColor
                }
                drawCircle(color, radius, center)
            }
        }
    }
}
