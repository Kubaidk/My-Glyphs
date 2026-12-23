package io.github.kubaidk.myglyphs.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask
import io.github.kubaidk.myglyphs.debug.TestFps
import io.github.kubaidk.myglyphs.debug.TestPattern
import io.github.kubaidk.myglyphs.ui.theme.LedOff
import io.github.kubaidk.myglyphs.ui.theme.LedOn

/**
 * Draws a 13×13 frame as round LEDs. [frame] = null shows the matrix switched off.
 * Only cells of the (approximate, see [MatrixMask]) circular LED mask are drawn.
 */
@Composable
fun MatrixPreview(
    frame: Frame?,
    modifier: Modifier = Modifier,
    ledColor: Color = LedOn,
    offColor: Color = LedOff,
) {
    Canvas(modifier.aspectRatio(1f)) {
        val cell = size.minDimension / MATRIX_SIZE
        val radius = cell * 0.42f
        for (y in 0 until MATRIX_SIZE) {
            for (x in 0 until MATRIX_SIZE) {
                if (!MatrixMask.isLed(x, y)) continue
                val brightness = frame?.get(x, y) ?: 0
                val center = Offset((x + 0.5f) * cell, (y + 0.5f) * cell)
                drawCircle(offColor, radius, center)
                if (brightness > 0) {
                    drawCircle(ledColor.copy(alpha = brightness / 255f), radius, center)
                }
            }
        }
    }
}

@Preview
@Composable
private fun MatrixPreviewPreview() {
    MatrixPreview(frame = TestPattern.ORIENTATION.build(TestFps.FPS_10).frames[0])
}
