package io.github.kubaidk.myglyphs.core.video

/**
 * Minimal GIF87a/89a decoder: Android has no public API that returns the frames of a GIF with
 * their timing. Works in luminance only (all the matrix needs) and draws transparent areas
 * black, i.e. LEDs off. Pure Kotlin, unit-tested on the JVM.
 *
 * A file cut off in the middle yields the frames before the damage.
 *
 * @throws VideoReadException if [data] is not a GIF or its canvas is unreasonably large
 */
class GifDecoder(private val data: ByteArray) {

    val width: Int
    val height: Int
    private val globalPalette: ByteArray?
    private val firstBlock: Int

    init {
        if (!isGif(data) || data.size < HEADER_SIZE) throw VideoReadException("Not a GIF")
        width = u16(6)
        height = u16(8)
        if (width == 0 || height == 0 || width.toLong() * height > MAX_PIXELS) {
            throw VideoReadException("Unsupported GIF size $width×$height")
        }
        val packed = u8(10)
        val colors = if (packed and 0x80 != 0) 2 shl (packed and 7) else 0
        firstBlock = HEADER_SIZE + colors * 3
        if (firstBlock > data.size) throw VideoReadException("GIF is cut off")
        globalPalette = if (colors > 0) palette(HEADER_SIZE, colors) else null
    }

    /** How long each frame is shown; reads only the file structure, no pixels. */
    fun frameDurationsMs(): List<Long> = walk(decodePixels = false).map { it.durationMs }.toList()

    /** All frames in order, decoded lazily, so the caller can stop or be cancelled in between. */
    fun frames(): Sequence<GifFrame> = walk(decodePixels = true)

    private fun walk(decodePixels: Boolean): Sequence<GifFrame> {
        val walker = Walker(decodePixels)
        return generateSequence {
            try {
                walker.next()
            } catch (_: IndexOutOfBoundsException) {
                null // cut off
            }
        }
    }

    private fun u8(at: Int): Int = data[at].toInt() and 0xFF

    private fun u16(at: Int): Int = u8(at) or (u8(at + 1) shl 8)

    /** Luminance of each colour in a colour table. */
    private fun palette(at: Int, colors: Int) = ByteArray(colors) { i ->
        luma(u8(at + i * 3), u8(at + i * 3 + 1), u8(at + i * 3 + 2)).toByte()
    }

    private class Rect(val x: Int, val y: Int, val w: Int, val h: Int)

    /** Goes through the blocks of the file, keeping the canvas the frames are drawn on. */
    private inner class Walker(private val decodePixels: Boolean) {
        private var pos = firstBlock
        private val canvas = ByteArray(if (decodePixels) width * height else 0)

        // From the graphic control extension in front of a frame.
        private var delayMs = DEFAULT_DELAY_MS
        private var transparent = NONE
        private var disposal = 0

        /** Undoes the previous frame as it asked for, right before the next one is drawn. */
        private var disposePrevious: () -> Unit = {}

        fun next(): GifFrame? {
            while (true) {
                when (u8(pos++)) {
                    IMAGE -> return image()
                    EXTENSION -> if (u8(pos++) == GRAPHIC_CONTROL) graphicControl() else skipBlocks()
                    PADDING -> Unit
                    else -> return null // trailer, or garbage after the last frame
                }
            }
        }

        private fun graphicControl() {
            val packed = u8(pos + 1)
            disposal = packed shr 2 and 7
            // Browsers show 0 and 10 ms as 100 ms, and GIFs are made with that in mind.
            delayMs = (u16(pos + 2) * 10L).takeIf { it > 10 } ?: DEFAULT_DELAY_MS
            transparent = if (packed and 1 != 0) u8(pos + 4) else NONE
            skipBlocks()
        }

        private fun skipBlocks() {
            while (true) {
                val size = u8(pos++)
                if (size == 0) return
                pos += size
            }
        }

        private fun image(): GifFrame {
            val rect = Rect(u16(pos), u16(pos + 2), u16(pos + 4), u16(pos + 6))
            val packed = u8(pos + 8)
            pos += 9
            var colors = globalPalette
            if (packed and 0x80 != 0) {
                val count = 2 shl (packed and 7)
                colors = palette(pos, count)
                pos += count * 3
            }
            val minCodeSize = u8(pos++)
            if (decodePixels) {
                if (rect.w.toLong() * rect.h > MAX_PIXELS) throw VideoReadException("GIF frame too large")
                disposePrevious()
                disposePrevious = disposalOf(rect)
                val indices = ByteArray(rect.w * rect.h)
                val count = lzw(minCodeSize, indices)
                draw(rect, indices, count, colors, interlaced = packed and 0x40 != 0)
            }
            skipBlocks()
            val frame = GifFrame(delayMs, canvas)
            delayMs = DEFAULT_DELAY_MS
            transparent = NONE
            disposal = 0
            return frame
        }

        private fun disposalOf(rect: Rect): () -> Unit {
            when (disposal) {
                2 -> return { clear(rect) }
                3 -> {
                    val saved = canvas.copyOf()
                    return { saved.copyInto(canvas) }
                }
                else -> return {}
            }
        }

        private fun clear(rect: Rect) {
            val right = minOf(rect.x + rect.w, width)
            if (rect.x >= right) return
            for (y in rect.y until minOf(rect.y + rect.h, height)) {
                canvas.fill(0, y * width + rect.x, y * width + right)
            }
        }

        private fun draw(rect: Rect, indices: ByteArray, count: Int, colors: ByteArray?, interlaced: Boolean) {
            if (colors == null) return
            val rows = if (interlaced) interlacedRows(rect.h) else IntArray(rect.h) { it }
            for (i in 0 until count) {
                val x = rect.x + i % rect.w
                val y = rect.y + rows[i / rect.w]
                val index = indices[i].toInt() and 0xFF
                if (x >= width || y >= height || index == transparent || index >= colors.size) continue
                canvas[y * width + x] = colors[index]
            }
        }

        /** Rows are stored as every 8th from 0, every 8th from 4, every 4th from 2, every 2nd from 1. */
        private fun interlacedRows(h: Int): IntArray =
            ((0 until h step 8) + (4 until h step 8) + (2 until h step 4) + (1 until h step 2)).toIntArray()

        /**
         * Decompresses the colour indices of one frame and leaves [pos] at a block boundary.
         * @return number of pixels written; fewer than [out] has if the data is damaged
         */
        private fun lzw(minCodeSize: Int, out: ByteArray): Int {
            if (minCodeSize !in 1..8) return 0
            val clear = 1 shl minCodeSize
            val prefix = IntArray(MAX_CODES)
            val suffix = ByteArray(MAX_CODES)
            val stack = ByteArray(MAX_CODES + 1)
            var codeSize = minCodeSize + 1
            var next = clear + 2
            var previous = NONE
            var first = 0
            var written = 0
            var bits = 0
            var bitCount = 0
            var blockEnd = pos

            while (written < out.size) {
                while (bitCount < codeSize) {
                    if (pos == blockEnd) {
                        val size = u8(pos)
                        if (size == 0) return written // the terminator stays for skipBlocks()
                        pos++
                        blockEnd = pos + size
                    }
                    bits = bits or (u8(pos++) shl bitCount)
                    bitCount += 8
                }
                val code = bits and ((1 shl codeSize) - 1)
                bits = bits ushr codeSize
                bitCount -= codeSize

                if (code == clear) {
                    codeSize = minCodeSize + 1
                    next = clear + 2
                    previous = NONE
                    continue
                }
                // End code, or a code that cannot exist yet in a valid file.
                if (code == clear + 1 || code > next || (previous == NONE && code > clear)) break

                var depth = 0
                var current = code
                if (code == next) { // the entry being defined right now: previous + its first pixel
                    stack[depth++] = first.toByte()
                    current = previous
                }
                while (current >= clear) {
                    stack[depth++] = suffix[current]
                    current = prefix[current]
                }
                first = current
                stack[depth++] = first.toByte()
                while (depth > 0 && written < out.size) out[written++] = stack[--depth]

                if (previous != NONE && next < MAX_CODES) {
                    prefix[next] = previous
                    suffix[next] = first.toByte()
                    next++
                    if (next == 1 shl codeSize && codeSize < MAX_CODE_SIZE) codeSize++
                }
                previous = code
            }
            pos = blockEnd
            return written
        }
    }

    companion object {
        /** Length of the text every GIF starts with. */
        const val SIGNATURE_SIZE = 6

        fun isGif(start: ByteArray): Boolean {
            if (start.size < SIGNATURE_SIZE) return false
            val signature = String(start, 0, SIGNATURE_SIZE, Charsets.ISO_8859_1)
            return signature == "GIF87a" || signature == "GIF89a"
        }

        private const val HEADER_SIZE = 13
        private const val MAX_PIXELS = 4096L * 4096
        private const val MAX_CODE_SIZE = 12
        private const val MAX_CODES = 1 shl MAX_CODE_SIZE
        private const val DEFAULT_DELAY_MS = 100L
        private const val NONE = -1

        private const val IMAGE = 0x2C
        private const val EXTENSION = 0x21
        private const val GRAPHIC_CONTROL = 0xF9
        private const val PADDING = 0x00
    }
}

/**
 * One frame as displayed.
 *
 * @param canvas luminance of the whole GIF canvas, row-major. Reused for the next frame, so
 *   use it before asking for that one.
 */
class GifFrame(val durationMs: Long, val canvas: ByteArray)
