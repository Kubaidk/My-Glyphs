package io.github.kubaidk.myglyphs.core.data.file

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Why an animation file could not be imported. The app maps each reason to a message. */
sealed class AnimationFileException(message: String) : Exception(message) {
    class NotAnAnimationFile(detail: String) : AnimationFileException("Not a My Glyphs animation: $detail")
    class NewerVersion(val version: Int) : AnimationFileException("File version $version is newer than supported")
    class UnsupportedSize(val size: Int) : AnimationFileException("Matrix size $size is not supported")
    class InvalidContent(detail: String) : AnimationFileException("Invalid animation: $detail")
}

/** Name and playable content read from a file; the library assigns a new id and timestamps. */
data class ImportedAnimation(val name: String, val animation: Animation)

/**
 * Share-able JSON file format for one animation.
 *
 * ```json
 * { "format": "myglyphs-animation", "version": 1, "name": "Pulse", "loop": true, "size": 13,
 *   "frames": [ { "durationMs": 100, "pixels": "<base64 of 169 bytes, row-major, 0-255>" } ] }
 * ```
 * Pixels are base64 instead of a number array: ~228 instead of ~600 characters per frame,
 * which matters for converted videos with hundreds of frames. `version` allows migrations.
 */
object AnimationFile {

    const val FORMAT = "myglyphs-animation"
    const val VERSION = 1
    const val FILE_EXTENSION = "myglyphs.json"

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true // newer minor additions must not break older app versions
        encodeDefaults = true
    }

    fun export(animation: SavedAnimation): String = json.encodeToString(
        FileDto.serializer(),
        FileDto(
            name = animation.name,
            loop = animation.animation.loop,
            frames = animation.animation.frames.map { frame ->
                FrameDto(frame.durationMs, encodePixels(frame.toIntArray()))
            },
        ),
    )

    /** @throws AnimationFileException if [text] is not a valid, supported animation file. */
    fun import(text: String): ImportedAnimation {
        val dto = try {
            json.decodeFromString(FileDto.serializer(), text)
        } catch (e: SerializationException) {
            throw AnimationFileException.NotAnAnimationFile(e.message.orEmpty())
        } catch (e: IllegalArgumentException) {
            throw AnimationFileException.NotAnAnimationFile(e.message.orEmpty())
        }
        if (dto.format != FORMAT) throw AnimationFileException.NotAnAnimationFile("format '${dto.format}'")
        if (dto.version > VERSION) throw AnimationFileException.NewerVersion(dto.version)
        if (dto.size != MATRIX_SIZE) throw AnimationFileException.UnsupportedSize(dto.size)

        val name = dto.name.trim().take(SavedAnimation.MAX_NAME_LENGTH)
        if (name.isEmpty()) throw AnimationFileException.InvalidContent("empty name")
        return try {
            val frames = dto.frames.map { Frame(decodePixels(it.pixels), it.durationMs) }
            ImportedAnimation(name, Animation(frames, dto.loop))
        } catch (e: IllegalArgumentException) {
            throw AnimationFileException.InvalidContent(e.message.orEmpty())
        }
    }

    /** File name suggested when exporting, e.g. "Pulse.myglyphs.json". */
    fun suggestedFileName(name: String): String {
        val safe = name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifEmpty { "animation" }
        return "$safe.$FILE_EXTENSION"
    }

    private fun encodePixels(pixels: IntArray): String =
        Base64.getEncoder().encodeToString(ByteArray(pixels.size) { pixels[it].toByte() })

    private fun decodePixels(text: String): IntArray {
        val bytes = Base64.getDecoder().decode(text) // throws IllegalArgumentException
        require(bytes.size == MATRIX_CELLS) { "frame has ${bytes.size} pixels, expected $MATRIX_CELLS" }
        return IntArray(bytes.size) { bytes[it].toInt() and 0xFF }
    }

    @Serializable
    private data class FileDto(
        val format: String = FORMAT,
        val version: Int = VERSION,
        val name: String,
        val loop: Boolean = true,
        val size: Int = MATRIX_SIZE,
        val frames: List<FrameDto>,
    )

    @Serializable
    private data class FrameDto(
        val durationMs: Long,
        val pixels: String,
    )
}
