package io.github.kubaidk.myglyphs.core.data

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** A ready-made animation the user can add to the library. */
data class CatalogGlyph(val id: String, val name: String, val animation: Animation)

/**
 * Animations shipped with the app, mostly meant for notifications. Drawn in code, so they need
 * no download and no asset files.
 */
object GlyphCatalog {

    val all: List<CatalogGlyph> by lazy {
        listOf(
            CatalogGlyph("envelope", "Envelope", envelope()),
            CatalogGlyph("typing", "Typing", typing()),
            CatalogGlyph("ringing", "Ringing phone", ringing()),
            CatalogGlyph("bell", "Bell", bell()),
            CatalogGlyph("like", "Like", like()),
            CatalogGlyph("alert", "Alert", alert()),
            CatalogGlyph("check", "Done", check()),
            CatalogGlyph("smile", "Smile", smile()),
            CatalogGlyph("ghost", "Ghost", ghost()),
            CatalogGlyph("clock", "Clock", clock()),
            CatalogGlyph("coffee", "Coffee", coffee()),
            CatalogGlyph("equalizer", "Equalizer", equalizer()),
            CatalogGlyph("radar", "Radar", radar()),
            CatalogGlyph("fireworks", "Fireworks", fireworks()),
            CatalogGlyph("snow", "Snow", snow()),
        )
    }

    private const val CENTER = MATRIX_SIZE / 2

    // --- Drawing helpers -------------------------------------------------------------------

    /** '#' full, '+' medium, '-' dim, anything else off. */
    private fun art(text: String): IntArray {
        val rows = text.trimIndent().lines()
        require(rows.size == MATRIX_SIZE && rows.all { it.length == MATRIX_SIZE }) { "Art must be 13×13:\n$text" }
        return IntArray(MATRIX_CELLS) { i ->
            when (rows[i / MATRIX_SIZE][i % MATRIX_SIZE]) {
                '#' -> 255
                '+' -> 120
                '-' -> 45
                else -> 0
            }
        }
    }

    private fun draw(brightness: (x: Int, y: Int) -> Int) =
        IntArray(MATRIX_CELLS) { i -> brightness(i % MATRIX_SIZE, i / MATRIX_SIZE).coerceIn(0, 255) }

    private fun IntArray.at(x: Int, y: Int): Int =
        if (x in 0 until MATRIX_SIZE && y in 0 until MATRIX_SIZE) this[y * MATRIX_SIZE + x] else 0

    private fun IntArray.shifted(dx: Int, dy: Int) = draw { x, y -> at(x - dx, y - dy) }

    /** The brighter of both pictures in every cell. */
    private infix fun IntArray.over(other: IntArray) = IntArray(MATRIX_CELLS) { maxOf(this[it], other[it]) }

    private fun IntArray.lasting(ms: Long) = Frame(this, ms)

    private fun loop(vararg frames: Frame) = Animation(frames.toList(), loop = true)

    // --- Messages and calls ----------------------------------------------------------------

    private fun envelope(): Animation {
        val closed = art(
            """
            .............
            .............
            .............
            .###########.
            .##.......##.
            .#.##...##.#.
            .#...###...#.
            .#.........#.
            .#.........#.
            .###########.
            .............
            .............
            .............
            """,
        )
        val open = art(
            """
            .............
            ......#......
            ....##.##....
            ..##.....##..
            .#.........#.
            .##.......##.
            .#.##...##.#.
            .#...###...#.
            .#.........#.
            .###########.
            .............
            .............
            .............
            """,
        )
        val letter = art(
            """
            .............
            ...+++++++...
            ...+-----+...
            ..#+-----+#..
            .#.+-----+.#.
            .##+-----+##.
            .#.##---##.#.
            .#...###...#.
            .#.........#.
            .###########.
            .............
            .............
            .............
            """,
        )
        return loop(closed.lasting(700), open.lasting(160), letter.lasting(900), open.lasting(160))
    }

    private fun typing(): Animation {
        val bubble = art(
            """
            .............
            .............
            ..#########..
            .#.........#.
            #...........#
            #...........#
            #...........#
            .#.........#.
            ..###.#####..
            ....#.#......
            ....##.......
            ....#........
            .............
            """,
        )
        fun dots(vararg brightness: Int) = bubble over draw { x, y ->
            val dot = listOf(3, 6, 9).indexOf(x)
            if (y == 5 && dot >= 0) brightness[dot] else 0
        }
        return loop(
            dots(255, 45, 45).lasting(220),
            dots(120, 255, 45).lasting(220),
            dots(45, 120, 255).lasting(220),
            dots(45, 45, 120).lasting(220),
            dots(45, 45, 45).lasting(220),
        )
    }

    private fun ringing(): Animation {
        val phone = art(
            """
            .............
            ....#####....
            ....#...#....
            ....#...#....
            ....#...#....
            ....#...#....
            ....#...#....
            ....#...#....
            ....#...#....
            ....#.#.#....
            ....#####....
            .............
            .............
            """,
        )
        val near = draw { x, y -> if ((x == 2 || x == 10) && y in 4..7) 255 else 0 }
        val far = draw { x, y -> if ((x == 0 || x == 12) && y in 4..7) 120 else 0 }
        val shake = listOf(-1, 1, -1, 1, -1, 1).map { (phone.shifted(it, 0) over (if (it > 0) near over far else far)).lasting(70) }
        return Animation(shake + shake + phone.lasting(700), loop = true)
    }

    private fun bell(): Animation {
        val body = art(
            """
            .............
            ......#......
            .....###.....
            ....#####....
            ...#######...
            ...#######...
            ...#######...
            ...#######...
            ..#########..
            ..#########..
            .............
            .............
            .............
            """,
        )
        /** Hangs from the top: lower rows swing further, the clapper lags behind. */
        fun swung(lean: Double) = draw { x, y ->
            val offset = (lean * (y - 1) / 8).roundToInt()
            val clapper = if (y == 10 && abs(x - CENTER + (lean * 1.2).roundToInt()) <= 1) 255 else 0
            maxOf(body.at(x - offset, y), clapper)
        }
        val swing = listOf(0.0, 1.5, 2.0, 1.5, 0.0, -1.5, -2.0, -1.5)
        return Animation((swing + swing).map { swung(it).lasting(60) } + swung(0.0).lasting(600), loop = true)
    }

    private fun like(): Animation {
        val outline = art(
            """
            .............
            .............
            ..###...###..
            .#...#.#...#.
            .#....#....#.
            .#.........#.
            ..#.......#..
            ...#.....#...
            ....#...#....
            .....#.#.....
            ......#......
            .............
            .............
            """,
        )
        // Fills from the bottom: a cell is inside if the outline is on both sides of it.
        fun filledFrom(row: Int) = outline over draw { x, y ->
            val left = (0..x).any { outline.at(it, y) > 0 }
            val right = (x until MATRIX_SIZE).any { outline.at(it, y) > 0 }
            // Row 2 has two separate arcs; the gap between them stays dark.
            if (y >= row && y > 2 && left && right) 255 else 0
        }
        val fill = (10 downTo 3).map { filledFrom(it).lasting(70) }
        val full = filledFrom(3)
        val dim = IntArray(MATRIX_CELLS) { full[it] * 2 / 5 }
        return Animation(
            listOf(outline.lasting(400)) + fill +
                listOf(dim.lasting(110), full.lasting(110), dim.lasting(110), full.lasting(900)),
            loop = true,
        )
    }

    private fun alert(): Animation {
        val mark = art(
            """
            .............
            .....###.....
            .....###.....
            .....###.....
            .....###.....
            .....###.....
            .....###.....
            ......#......
            .............
            .....###.....
            .....###.....
            .............
            .............
            """,
        )
        val ring = draw { x, y -> if (hypot((x - CENTER).toDouble(), (y - CENTER).toDouble()) in 5.6..6.6) 255 else 0 }
        val both = mark over ring
        return loop(both.lasting(140), mark.lasting(140), both.lasting(140), mark.lasting(600))
    }

    private fun check(): Animation {
        val path = listOf(2 to 6, 3 to 7, 4 to 8, 5 to 9, 6 to 8, 7 to 7, 8 to 6, 9 to 5, 10 to 4)
        fun drawn(count: Int) = draw { x, y ->
            // Two cells thick, so it reads well from a distance.
            if (path.take(count).any { (px, py) -> x == px && (y == py || y == py - 1) }) 255 else 0
        }
        return Animation(
            (1..path.size).map { drawn(it).lasting(45) } + drawn(path.size).lasting(1000) + IntArray(MATRIX_CELLS).lasting(250),
            loop = true,
        )
    }

    // --- Fun -------------------------------------------------------------------------------

    private fun smile(): Animation {
        val face = art(
            """
            ....#####....
            ..##.....##..
            .#.........#.
            .#.........#.
            #...........#
            #...........#
            #...........#
            #..#.....#..#
            #...#...#...#
            .#...###...#.
            .#.........#.
            ..##.....##..
            ....#####....
            """,
        )
        val open = draw { x, y -> if ((x == 4 || x == 8) && y in 3..5) 255 else 0 }
        val wink = draw { x, y -> if ((x == 4 && y in 3..5) || (y == 4 && x in 7..9)) 255 else 0 }
        return loop((face over open).lasting(1200), (face over wink).lasting(350), (face over open).lasting(300), (face over wink).lasting(200))
    }

    private fun ghost(): Animation {
        val body = art(
            """
            .............
            ....#####....
            ...#######...
            ..#########..
            ..#..###..#..
            ..#..###..#..
            ..#########..
            ..#########..
            ..#########..
            ..#########..
            .............
            .............
            .............
            """,
        )
        fun hem(phase: Int) = draw { x, y -> if (y == 10 && x in 2..10 && (x + phase) % 3 != 0) 255 else 0 }
        val floating = listOf(0, 0, 1, 1, 1, 0)
        return Animation(
            floating.mapIndexed { i, dy -> (body over hem(i)).shifted(0, dy).lasting(150) },
            loop = true,
        )
    }

    private fun clock(): Animation {
        val steps = 24
        fun hand(angle: Double, length: Double, brightness: Int) = draw { x, y ->
            val hit = (0..(length * 2).toInt()).any { half ->
                val r = half / 2.0
                x == (CENTER + r * sin(angle)).roundToInt() && y == (CENTER - r * cos(angle)).roundToInt()
            }
            if (hit) brightness else 0
        }
        val dial = draw { x, y -> if (hypot((x - CENTER).toDouble(), (y - CENTER).toDouble()) in 5.6..6.6) 120 else 0 }
        return Animation(
            List(steps) { step ->
                val minute = 2 * PI * step / steps
                // The hour hand is at 3 hours past the start after a full turn of the minute hand.
                (dial over hand(minute, 4.5, 255) over hand(PI / 2 * step / steps, 2.6, 255)).lasting(80)
            },
            loop = true,
        )
    }

    private fun coffee(): Animation {
        val cup = art(
            """
            .............
            .............
            .............
            .............
            .............
            ..########...
            ..##########.
            ..########.#.
            ..##########.
            ...######....
            ....####.....
            .............
            .............
            """,
        )
        fun steam(phase: Int) = draw { x, y ->
            val wobble = if ((y + phase) / 2 % 2 == 0) 0 else 1
            if (y in 0..3 && (x == 4 + wobble || x == 7 + wobble)) 60 + y * 45 else 0
        }
        return Animation(List(4) { (cup over steam(it)).lasting(220) }, loop = true)
    }

    private fun equalizer(): Animation {
        val steps = 24
        return Animation(
            List(steps) { step ->
                val time = 2 * PI * step / steps
                // Whole numbers of waves per loop, so the last frame continues into the first.
                val heights = List(5) { bar -> 5.5 + 2.6 * sin(time * (1 + bar % 3) + bar * 1.7) + 1.9 * sin(time * 2 + bar * 2.9) }
                draw { x, y ->
                    // Bars are two cells wide with a gap; the first starts at the left edge minus one.
                    val bar = (x + 1) / 3
                    val height = heights.getOrElse(bar) { 0.0 }.roundToInt()
                    val level = 11 - y
                    when {
                        (x + 1) % 3 == 2 || level < 0 -> 0
                        level == height -> 255
                        level < height -> 110
                        else -> 0
                    }
                }.lasting(60)
            },
            loop = true,
        )
    }

    private fun radar(): Animation {
        val steps = 32
        return Animation(
            List(steps) { step ->
                val beam = 2 * PI * step / steps
                fun behind(x: Int, y: Int) = (beam - atan2((y - CENTER).toDouble(), (x - CENTER).toDouble())).mod(2 * PI)
                draw { x, y ->
                    val tail = behind(x, y)
                    val sweep = if (tail < 1.3) (190 * (1 - tail / 1.3)).toInt() else 0
                    val isTarget = (x == 9 && y == 3) || (x == 3 && y == 8)
                    val target = if (isTarget) (255 * (1 - tail / (2 * PI))).toInt() else 0
                    val middle = if (x == CENTER && y == CENTER) 255 else 0
                    maxOf(sweep, target, middle)
                }.lasting(60)
            },
            loop = true,
        )
    }

    private fun fireworks(): Animation {
        class Burst(val x: Int, val y: Int, val start: Int, val size: Double)
        val bursts = listOf(Burst(6, 5, 5, 5.0), Burst(3, 4, 14, 3.2), Burst(9, 3, 19, 3.2))
        val length = 28
        return Animation(
            List(length) { time ->
                draw { x, y ->
                    bursts.maxOf { burst ->
                        val age = time - burst.start
                        when {
                            // The rocket climbs from the bottom in five steps.
                            age in -5..-1 && x == burst.x -> {
                                val rocket = burst.y + (12 - burst.y) * -age / 5
                                if (y == rocket) 255 else if (y == rocket + 1) 90 else 0
                            }
                            age in 0..7 -> {
                                val radius = burst.size * (1 - (1 - age / 7.0) * (1 - age / 7.0))
                                val dx = (x - burst.x).toDouble()
                                val dy = y - burst.y - age * age / 40.0 // sparks fall a little
                                val spoke = (atan2(dy, dx) / (PI / 4)).let { abs(it - it.roundToInt()) } < 0.25
                                val distance = abs(hypot(dx, dy) - radius)
                                if (distance < 0.75 && (spoke || age < 2)) 255 - age * 28 else 0
                            }
                            else -> 0
                        }
                    }
                }.lasting(70)
            },
            loop = true,
        )
    }

    private fun snow(): Animation {
        // Column, starting row and speed (cells per 2 frames); 26 frames bring every flake back.
        val flakes = listOf(
            Triple(1, 3, 1), Triple(3, 9, 2), Triple(4, 0, 1), Triple(6, 6, 2),
            Triple(7, 11, 1), Triple(9, 2, 2), Triple(10, 8, 1), Triple(12, 5, 1),
        )
        return Animation(
            List(MATRIX_SIZE * 2) { time ->
                draw { x, y ->
                    flakes.maxOf { (column, row, speed) ->
                        if (x == column && y == (row + time * speed / 2) % MATRIX_SIZE) speed * 127 else 0
                    }
                }.lasting(110)
            },
            loop = true,
        )
    }
}
