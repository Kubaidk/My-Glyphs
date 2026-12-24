package io.github.kubaidk.myglyphs.core.model

/** Digits 3 cells wide and 5 high, for pictures that need more than a scrolling text. */
object SmallDigits {

    const val HEIGHT = 5

    private val DIGITS = listOf(
        "###/#.#/#.#/#.#/###", ".#./##./.#./.#./###", "###/..#/###/#../###", "###/..#/###/..#/###",
        "#.#/#.#/###/..#/..#", "###/#../###/..#/###", "###/#../###/#.#/###", "###/..#/..#/..#/..#",
        "###/#.#/###/#.#/###", "###/#.#/###/..#/###",
    ).map { it.split('/') }

    /** Draws [text] (digits only) horizontally centred into [pixels], its top row at [top]. */
    fun draw(pixels: IntArray, text: String, top: Int, brightness: Int = 255) {
        val digits = text.map { DIGITS[it - '0'] }.toMutableList()
        // Three digits only fit into a ring with a plain stroke for the 1 of "100".
        if (digits.size == 3 && text[0] == '1') digits[0] = List(HEIGHT) { "#" }
        var left = (MATRIX_SIZE - digits.sumOf { it[0].length + 1 } + 1) / 2
        for (rows in digits) {
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, c -> if (c == '#') pixels[(top + y) * MATRIX_SIZE + left + x] = brightness }
            }
            left += rows[0].length + 1
        }
    }
}
