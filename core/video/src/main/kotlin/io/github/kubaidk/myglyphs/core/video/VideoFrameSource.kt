package io.github.kubaidk.myglyphs.core.video

/** Basic facts about a video; width/height are as displayed (rotation applied). */
data class VideoInfo(val durationMs: Long, val width: Int, val height: Int)

/** Thrown when a video cannot be opened or decoded. */
class VideoReadException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Decodes video frames. The uri is a String so ViewModels stay testable on the JVM; the Android
 * implementation is [MediaRetrieverFrameSource].
 */
interface VideoFrameSource {

    /** @throws VideoReadException */
    suspend fun info(uri: String): VideoInfo

    /**
     * Small grayscale images at the given timestamps. Cancellable between frames.
     * @throws VideoReadException
     */
    suspend fun extract(
        uri: String,
        timestampsUs: List<Long>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<GrayImage>
}
