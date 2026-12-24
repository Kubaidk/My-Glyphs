package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import java.text.Normalizer
import java.util.Locale

/**
 * Text moving over the matrix from right to left, one column per frame. Uses its own 5×7 capital
 * letters: a normal font scaled down to 13 rows would be a blur.
 */
object ScrollingText {

    const val MAX_LENGTH = 40

    /** @return null if [text] has no character that can be shown */
    fun animation(text: String, columnMs: Long): Animation? {
        val symbols = symbols(text.take(MAX_LENGTH)).filter { it.isSupported }
        if (symbols.none { it.base != ' ' }) return null
        // Accents need the rows above the letters, so then the whole line sits one row lower.
        val top = if (symbols.any { it.accents.isNotEmpty() }) 4 else 3
        val columns = buildList {
            symbols.forEachIndexed { i, symbol ->
                if (i > 0) add(IntArray(MATRIX_SIZE))
                addAll(symbol.columns(top))
            }
        }
        // From the first column at the right edge to the last one at the left edge.
        val frames = (1 - MATRIX_SIZE until columns.size).map { offset ->
            Frame(
                IntArray(MATRIX_CELLS) { i -> columns.getOrNull(offset + i % MATRIX_SIZE)?.get(i / MATRIX_SIZE) ?: 0 },
                columnMs,
            )
        }
        return Animation(frames, loop = true)
    }

    /** Whether something in [text] is left out, e.g. an emoji. */
    fun hasUnsupported(text: String): Boolean = symbols(text.take(MAX_LENGTH)).any { !it.isSupported }

    private class Symbol(val base: Char, val accents: List<Char>) {
        val isSupported get() = base in FONT

        fun columns(top: Int): List<IntArray> {
            val rows = FONT.getValue(base)
            val columns = List(rows[0].length) { IntArray(MATRIX_SIZE) }
            rows.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c == '#') columns[x][top + y] = 255 } }
            for (accent in accents) {
                val left = (columns.size - ACCENT_WIDTH) / 2
                ACCENTS.getValue(accent).forEachIndexed { y, row ->
                    row.forEachIndexed { x, c -> if (c == '#') columns.getOrNull(left + x)?.set(top - 3 + y, 255) }
                }
            }
            return columns
        }
    }

    /** Decomposes "ř" into "R" and a caron, so accented letters need no pictures of their own. */
    private fun symbols(text: String): List<Symbol> {
        val result = mutableListOf<Symbol>()
        for (c in Normalizer.normalize(text.uppercase(Locale.ROOT), Normalizer.Form.NFD)) {
            when {
                c.isLowSurrogate() -> Unit // second half of an emoji
                Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> {
                    val last = result.lastOrNull()
                    if (last != null && c in ACCENTS) result[result.lastIndex] = Symbol(last.base, last.accents + c)
                }
                c.isWhitespace() -> result += Symbol(' ', emptyList())
                else -> result += Symbol(TYPOGRAPHIC[c] ?: c, emptyList())
            }
        }
        return result
    }

    /** What phone keyboards insert instead of the plain characters. */
    private val TYPOGRAPHIC = mapOf(
        '\u2019' to '\'', '\u2018' to '\'', '\u201A' to ',', '\u201C' to '"', '\u201D' to '"', '\u201E' to '"',
        '\u2013' to '-', '\u2014' to '-',
    )

    private const val ACCENT_WIDTH = 3

    private val ACCENTS = mapOf(
        '\u0301' to listOf("..#", ".#."), // acute
        '\u0300' to listOf("#..", ".#."), // grave
        '\u030C' to listOf("#.#", ".#."), // caron
        '\u0302' to listOf(".#.", "#.#"), // circumflex
        '\u0308' to listOf("#.#"), // diaeresis
        '\u030B' to listOf("#.#", "#.#"), // double acute
        '\u030A' to listOf(".#.", "#.#", ".#."), // ring
    )

    /** Rows from the top separated by '/'; letters may differ in width. */
    private val FONT: Map<Char, List<String>> = mapOf(
        ' ' to ".../.../.../.../.../.../...",
        'A' to ".###./#...#/#...#/#####/#...#/#...#/#...#",
        'B' to "####./#...#/#...#/####./#...#/#...#/####.",
        'C' to ".###./#...#/#..../#..../#..../#...#/.###.",
        'D' to "####./#...#/#...#/#...#/#...#/#...#/####.",
        'E' to "#####/#..../#..../####./#..../#..../#####",
        'F' to "#####/#..../#..../####./#..../#..../#....",
        'G' to ".###./#...#/#..../#.###/#...#/#...#/.###.",
        'H' to "#...#/#...#/#...#/#####/#...#/#...#/#...#",
        'I' to "###/.#./.#./.#./.#./.#./###",
        'J' to "..###/...#./...#./...#./...#./#..#./.##..",
        'K' to "#...#/#..#./#.#../##.../#.#../#..#./#...#",
        'L' to "#..../#..../#..../#..../#..../#..../#####",
        'M' to "#...#/##.##/#.#.#/#.#.#/#...#/#...#/#...#",
        'N' to "#...#/##..#/#.#.#/#.#.#/#..##/#...#/#...#",
        'O' to ".###./#...#/#...#/#...#/#...#/#...#/.###.",
        'P' to "####./#...#/#...#/####./#..../#..../#....",
        'Q' to ".###./#...#/#...#/#...#/#.#.#/#..#./.##.#",
        'R' to "####./#...#/#...#/####./#.#../#..#./#...#",
        'S' to ".####/#..../#..../.###./....#/....#/####.",
        'T' to "#####/..#../..#../..#../..#../..#../..#..",
        'U' to "#...#/#...#/#...#/#...#/#...#/#...#/.###.",
        'V' to "#...#/#...#/#...#/#...#/#...#/.#.#./..#..",
        'W' to "#...#/#...#/#...#/#.#.#/#.#.#/##.##/#...#",
        'X' to "#...#/#...#/.#.#./..#../.#.#./#...#/#...#",
        'Y' to "#...#/#...#/.#.#./..#../..#../..#../..#..",
        'Z' to "#####/....#/...#./..#../.#.../#..../#####",
        '0' to ".###./#...#/#..##/#.#.#/##..#/#...#/.###.",
        '1' to ".#./##./.#./.#./.#./.#./###",
        '2' to ".###./#...#/....#/...#./..#../.#.../#####",
        '3' to "####./....#/....#/.###./....#/....#/####.",
        '4' to "...#./..##./.#.#./#..#./#####/...#./...#.",
        '5' to "#####/#..../####./....#/....#/#...#/.###.",
        '6' to ".###./#..../#..../####./#...#/#...#/.###.",
        '7' to "#####/....#/...#./..#../..#../..#../..#..",
        '8' to ".###./#...#/#...#/.###./#...#/#...#/.###.",
        '9' to ".###./#...#/#...#/.####/....#/....#/.###.",
        '.' to "././././././#",
        ',' to "../../../../../.#/#.",
        '!' to "#/#/#/#/#/./#",
        '?' to ".###./#...#/....#/...#./..#../...../..#..",
        ':' to "././#/././#/.",
        ';' to "../../.#/../../.#/#.",
        '-' to ".../.../.../###/.../.../...",
        '+' to "...../..#../..#../#####/..#../..#../.....",
        '=' to "..../..../####/..../####/..../....",
        '/' to "....#/....#/...#./..#../.#.../#..../#....",
        '\'' to "#/#/././././.",
        '"' to "#.#/#.#/.../.../.../.../...",
        '(' to ".#/#./#./#./#./#./.#",
        ')' to "#./.#/.#/.#/.#/.#/#.",
        '%' to "##..#/##..#/...#./..#../.#.../#..##/#..##",
        '&' to ".##../#..#./#.#../.#.../#.#.#/#..#./.##.#",
        '#' to ".#.#./.#.#./#####/.#.#./#####/.#.#./.#.#.",
        '*' to "...../#.#.#/.###./#####/.###./#.#.#/.....",
        '@' to ".###./#...#/#.###/#.#.#/#.###/#..../.###.",
        '_' to "..../..../..../..../..../..../####",
        '<' to "...#/..#./.#../#.../.#../..#./...#",
        '>' to "#.../.#../..#./...#/..#./.#../#...",
        '\u2026' to "...../...../...../...../...../...../#.#.#",
        '\u2665' to "...../.#.#./#####/#####/.###./..#../.....",
        '\u2764' to "...../.#.#./#####/#####/.###./..#../.....",
    ).mapValues { (_, art) -> art.split('/') }
}
