package io.github.kubaidk.myglyphs.core.data.db

import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import java.nio.ByteBuffer

/**
 * Compact binary form of all frames of an animation, stored as one BLOB column.
 *
 * Layout (big-endian): `[codecVersion: Byte][frameCount: Int]` then per frame
 * `[durationMs: Int][MATRIX_CELLS pixel bytes]`. Frames are always loaded and saved as a
 * whole, so a separate table row per frame would only add overhead.
 */
internal object FrameBlobCodec {

    private const val CODEC_VERSION: Byte = 1
    private const val HEADER_BYTES = 1 + Int.SIZE_BYTES
    private const val FRAME_BYTES = Int.SIZE_BYTES + MATRIX_CELLS

    fun encode(frames: List<Frame>): ByteArray {
        val buffer = ByteBuffer.allocate(HEADER_BYTES + frames.size * FRAME_BYTES)
        buffer.put(CODEC_VERSION)
        buffer.putInt(frames.size)
        frames.forEach { frame ->
            buffer.putInt(Math.toIntExact(frame.durationMs))
            frame.toIntArray().forEach { buffer.put(it.toByte()) }
        }
        return buffer.array()
    }

    /** @throws IllegalArgumentException if the data is corrupt. */
    fun decode(bytes: ByteArray): List<Frame> {
        require(bytes.size >= HEADER_BYTES) { "Frame blob too short" }
        val buffer = ByteBuffer.wrap(bytes)
        val version = buffer.get()
        require(version == CODEC_VERSION) { "Unknown frame blob version $version" }
        val count = buffer.getInt()
        require(count >= 0 && bytes.size == HEADER_BYTES + count * FRAME_BYTES) {
            "Frame blob size ${bytes.size} does not match $count frames"
        }
        return List(count) {
            val durationMs = buffer.getInt().toLong()
            val pixels = IntArray(MATRIX_CELLS) { buffer.get().toInt() and 0xFF }
            Frame(pixels, durationMs)
        }
    }
}
