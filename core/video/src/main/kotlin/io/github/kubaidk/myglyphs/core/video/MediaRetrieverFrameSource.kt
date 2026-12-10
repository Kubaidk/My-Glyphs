package io.github.kubaidk.myglyphs.core.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Decodes frames with [MediaMetadataRetriever]: no extra dependency and good enough for short
 * clips. Each frame is decoded already scaled down to [maxSide] px and turned into luminance
 * right away, so a clip of hundreds of frames needs only a few MB.
 */
class MediaRetrieverFrameSource(
    context: Context,
    private val maxSide: Int = DEFAULT_MAX_SIDE,
) : VideoFrameSource {

    private val appContext = context.applicationContext

    override suspend fun info(uri: String): VideoInfo = withContext(Dispatchers.IO) {
        withRetriever(uri) { retriever ->
            val meta = retriever.meta()
            VideoInfo(meta.durationMs, meta.displayWidth, meta.displayHeight)
        }
    }

    override suspend fun extract(
        uri: String,
        timestampsUs: List<Long>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<GrayImage> = withContext(Dispatchers.IO) {
        withRetriever(uri) { retriever ->
            val meta = retriever.meta()
            val params = MediaMetadataRetriever.BitmapParams().apply {
                preferredConfig = Bitmap.Config.ARGB_8888
            }
            val started = SystemClock.elapsedRealtime()
            val images = ArrayList<GrayImage>(timestampsUs.size)
            timestampsUs.forEachIndexed { index, timeUs ->
                coroutineContext.ensureActive() // cancel between frames
                val bitmap = retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    maxSide,
                    maxSide,
                    params,
                )
                // A frame that cannot be decoded repeats the previous one, so timing stays right.
                val image = bitmap?.let { toGray(upright(it, meta)) } ?: images.lastOrNull()
                if (image != null) images += image
                onProgress(index + 1, timestampsUs.size)
            }
            if (images.isEmpty()) throw VideoReadException("No frame could be decoded")
            val elapsed = SystemClock.elapsedRealtime() - started
            // Kept on purpose: extraction speed on real phones is still to be measured.
            Log.i(TAG, "extracted ${images.size} frames in $elapsed ms (${elapsed / images.size} ms/frame)")
            images
        }
    }

    private inline fun <T> withRetriever(uri: String, block: (MediaMetadataRetriever) -> T): T {
        val retriever = MediaMetadataRetriever()
        try {
            try {
                retriever.setDataSource(appContext, Uri.parse(uri))
            } catch (e: RuntimeException) {
                // IllegalArgumentException for broken files, SecurityException when the
                // temporary permission from the picker is gone (e.g. after process death).
                throw VideoReadException("Cannot open video: ${e.message}", e)
            }
            return block(retriever)
        } finally {
            retriever.release()
        }
    }

    private class Meta(val durationMs: Long, val displayWidth: Int, val displayHeight: Int, val rotation: Int)

    private fun MediaMetadataRetriever.meta(): Meta {
        fun int(key: Int) = extractMetadata(key)?.toIntOrNull()
        val duration = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        val width = int(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val height = int(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        if (duration == null || width == null || height == null || duration <= 0) {
            throw VideoReadException("Not a playable video")
        }
        val rotation = int(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0
        val swap = rotation == 90 || rotation == 270
        return Meta(duration, if (swap) height else width, if (swap) width else height, rotation)
    }

    /**
     * Returns the frame as displayed. Whether the retriever already applied the rotation is not
     * documented, so we compare orientations and rotate only if they don't match.
     */
    private fun upright(bitmap: Bitmap, meta: Meta): Bitmap {
        val bitmapLandscape = bitmap.width > bitmap.height
        val displayLandscape = meta.displayWidth > meta.displayHeight
        if (meta.rotation == 0 || bitmap.width == bitmap.height || bitmapLandscape == displayLandscape) {
            return bitmap
        }
        val matrix = Matrix().apply { postRotate(meta.rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            .also { if (it !== bitmap) bitmap.recycle() }
    }

    private fun toGray(bitmap: Bitmap): GrayImage {
        val w = bitmap.width
        val h = bitmap.height
        val argb = IntArray(w * h)
        bitmap.getPixels(argb, 0, w, 0, 0, w, h)
        bitmap.recycle()
        val luma = ByteArray(w * h) { i ->
            val c = argb[i]
            // ITU-R BT.601 luma weights, in integers.
            ((299 * (c shr 16 and 0xFF) + 587 * (c shr 8 and 0xFF) + 114 * (c and 0xFF)) / 1000).toByte()
        }
        return GrayImage(w, h, luma)
    }

    companion object {
        /** Long side of decoded frames; plenty for a 13×13 result even when zoomed in 6×. */
        const val DEFAULT_MAX_SIDE = 160
        private const val TAG = "VideoFrameSource"
    }
}
