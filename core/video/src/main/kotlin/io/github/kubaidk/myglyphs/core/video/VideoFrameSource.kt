package io.github.kubaidk.myglyphs.core.video

/**
 * Basic facts about a video or GIF; width/height are as displayed (rotation applied).
 *
 * @param frameDurationsMs length of every frame if the file defines it (GIF); null for videos,
 *   which are sampled at a chosen frame rate instead
 */
data class VideoInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val frameDurationsMs: List<Long>? = null,
)

/** Thrown when a video cannot be opened or decoded. */
class VideoReadException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Decodes frames of a video or GIF. The uri is a String so ViewModels stay testable on the JVM;
 * the Android implementations are [MediaRetrieverFrameSource] and [GifFrameSource].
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
