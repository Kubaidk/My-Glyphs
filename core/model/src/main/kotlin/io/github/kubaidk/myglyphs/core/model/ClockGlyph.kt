package io.github.kubaidk.myglyphs.core.model

/** Time as two lines: hours above minutes. */
object ClockGlyph {

    private const val MINUTES_BRIGHTNESS = 170

    fun pixels(hour: Int, minute: Int, is24Hour: Boolean): IntArray {
        require(hour in 0..23 && minute in 0..59) { "Invalid time $hour:$minute" }
        val hours = if (is24Hour) twoDigits(hour) else ((hour + 11) % 12 + 1).toString()
        return IntArray(MATRIX_CELLS).also {
            SmallDigits.draw(it, hours, top = 1)
            SmallDigits.draw(it, twoDigits(minute), top = 7, brightness = MINUTES_BRIGHTNESS)
        }
    }

    // Not String.format: it would use the digits of the phone's language.
    private fun twoDigits(value: Int) = value.toString().padStart(2, '0')
}
