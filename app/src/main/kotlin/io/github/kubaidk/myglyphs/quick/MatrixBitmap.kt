package io.github.kubaidk.myglyphs.quick

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.MatrixMask

/**
 * Widgets cannot animate, so they show one still frame: the one with the most light on the
 * matrix (sum of all LED brightnesses), which is usually the most recognisable. On a tie the
 * earlier frame wins.
 */
fun representativeFrame(animation: Animation): Frame =
    animation.frames.maxBy { frame -> frame.toIntArray().sum() }

/** Draws [frame] as round LEDs, like the in-app preview, for use in a widget. */
object MatrixBitmap {

    private const val LED_ON = 0xFFFFFFFF.toInt()
    private const val LED_OFF = 0xFF2A2A2A.toInt()

    fun render(frame: Frame, sizePx: Int): Bitmap {
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cell = sizePx.toFloat() / MATRIX_SIZE
        val radius = cell * 0.42f
        for (y in 0 until MATRIX_SIZE) {
            for (x in 0 until MATRIX_SIZE) {
                if (!MatrixMask.isLed(x, y)) continue
                val cx = (x + 0.5f) * cell
                val cy = (y + 0.5f) * cell
                paint.color = LED_OFF
                canvas.drawCircle(cx, cy, radius, paint)
                val brightness = frame[x, y]
                if (brightness > 0) {
                    paint.color = LED_ON
                    paint.alpha = brightness
                    canvas.drawCircle(cx, cy, radius, paint)
                }
            }
        }
        return bitmap
    }
}
