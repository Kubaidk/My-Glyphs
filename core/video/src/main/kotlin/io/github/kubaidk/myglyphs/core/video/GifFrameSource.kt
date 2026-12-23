package io.github.kubaidk.myglyphs.core.video

import android.content.Context
import android.net.Uri
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Reads GIFs with [GifDecoder] and hands every other file to [video]. */
class GifFrameSource(
    context: Context,
    private val video: VideoFrameSource,
    private val maxSide: Int = MediaRetrieverFrameSource.DEFAULT_MAX_SIDE,
) : VideoFrameSource {

    private val resolver = context.applicationContext.contentResolver

    override suspend fun info(uri: String): VideoInfo {
        val gif = open(uri) ?: return video.info(uri)
        return withContext(Dispatchers.Default) {
            val durations = gif.frameDurationsMs()
            if (durations.isEmpty()) throw VideoReadException("GIF has no frames")
            VideoInfo(durations.sum(), gif.width, gif.height, durations)
        }
    }

    override suspend fun extract(
        uri: String,
        timestampsUs: List<Long>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<GrayImage> {
        val gif = open(uri) ?: return video.extract(uri, timestampsUs, onProgress)
        return withContext(Dispatchers.Default) {
            val images = ArrayList<GrayImage>(timestampsUs.size)
            var endUs = 0L
            // Frames build on each other, so all of them are decoded up to the last one needed.
            for (frame in gif.frames()) {
                coroutineContext.ensureActive()
                endUs += frame.durationMs * 1000
                if (timestampsUs[images.size] >= endUs) continue
                val image = GrayImage(gif.width, gif.height, frame.canvas.copyOf()).scaledTo(maxSide)
                while (images.size < timestampsUs.size && timestampsUs[images.size] < endUs) images += image
                onProgress(images.size, timestampsUs.size)
                if (images.size == timestampsUs.size) break
            }
            if (images.isEmpty()) throw VideoReadException("No frame could be decoded")
            images
        }
    }

    /** @return null if the file is not a GIF; decided by its content, not by the reported type */
    private suspend fun open(uri: String): GifDecoder? = withContext(Dispatchers.IO) {
        try {
            val stream = resolver.openInputStream(Uri.parse(uri)) ?: throw VideoReadException("Cannot open file")
            stream.use {
                val start = it.readNBytes(GifDecoder.SIGNATURE_SIZE)
                if (!GifDecoder.isGif(start)) return@withContext null
                val rest = it.readNBytes(MAX_FILE_BYTES)
                if (it.read() != -1) throw VideoReadException("GIF is larger than $MAX_FILE_BYTES bytes")
                GifDecoder(start + rest)
            }
        } catch (e: IOException) {
            throw VideoReadException("Cannot open file: ${e.message}", e)
        } catch (e: SecurityException) {
            // The picker's temporary permission is gone, e.g. after process death.
            throw VideoReadException("Cannot open file: ${e.message}", e)
        }
    }

    private companion object {
        const val MAX_FILE_BYTES = 32 * 1024 * 1024
    }
}
