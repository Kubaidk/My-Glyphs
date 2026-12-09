package io.github.kubaidk.myglyphs.core.data.file

import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.SavedAnimation
import java.time.Instant
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationFileTest {

    private val frames = listOf(
        Frame(IntArray(MATRIX_CELLS) { it % 256 }, 120),
        Frame(IntArray(MATRIX_CELLS) { 255 - it % 256 }, 40),
    )
    private val saved = SavedAnimation("id-1", "Wave", Animation(frames, loop = false), Instant.EPOCH, Instant.EPOCH)

    private fun pixels(count: Int) = Base64.getEncoder().encodeToString(ByteArray(count))

    private fun file(
        format: String = "\"myglyphs-animation\"",
        version: Int = 1,
        name: String = "\"Test\"",
        size: Int = 13,
        frames: String = """[{"durationMs":100,"pixels":"${pixels(MATRIX_CELLS)}"}]""",
    ) = """{"format":$format,"version":$version,"name":$name,"loop":true,"size":$size,"frames":$frames}"""

    private inline fun <reified T : AnimationFileException> assertRejected(text: String) {
        try {
            AnimationFile.import(text)
        } catch (e: AnimationFileException) {
            assertTrue("expected ${T::class.simpleName}, got $e", e is T)
            return
        }
        throw AssertionError("expected ${T::class.simpleName}, nothing was thrown")
    }

    @Test
    fun `export then import gives the same name and content`() {
        val imported = AnimationFile.import(AnimationFile.export(saved))

        assertEquals("Wave", imported.name)
        assertEquals(saved.animation, imported.animation)
    }

    @Test
    fun `export writes format marker, version and base64 pixels`() {
        val text = AnimationFile.export(saved)

        assertTrue(text.contains("\"format\": \"myglyphs-animation\""))
        assertTrue(text.contains("\"version\": 1"))
        assertTrue(text.contains("\"size\": 13"))
        assertTrue(text.contains("\"pixels\": \""))
    }

    @Test
    fun `unknown extra fields are ignored`() {
        val text = file().dropLast(1) + ""","comment":"from a newer app"}"""
        assertEquals("Test", AnimationFile.import(text).name)
    }

    @Test
    fun `name is trimmed`() {
        assertEquals("Test", AnimationFile.import(file(name = "\"  Test  \"")).name)
    }

    @Test
    fun `invalid files are rejected with a specific reason`() {
        assertRejected<AnimationFileException.NotAnAnimationFile>("not json at all")
        assertRejected<AnimationFileException.NotAnAnimationFile>("""{"hello":"world"}""")
        assertRejected<AnimationFileException.NotAnAnimationFile>(file(format = "\"something-else\""))
        assertRejected<AnimationFileException.NewerVersion>(file(version = 2))
        assertRejected<AnimationFileException.UnsupportedSize>(file(size = 25))
        assertRejected<AnimationFileException.InvalidContent>(file(name = "\"   \""))
        assertRejected<AnimationFileException.InvalidContent>(file(frames = "[]"))
        assertRejected<AnimationFileException.InvalidContent>(
            file(frames = """[{"durationMs":100,"pixels":"${pixels(10)}"}]"""),
        )
        assertRejected<AnimationFileException.InvalidContent>(
            file(frames = """[{"durationMs":0,"pixels":"${pixels(MATRIX_CELLS)}"}]"""),
        )
        assertRejected<AnimationFileException.InvalidContent>(
            file(frames = """[{"durationMs":3000000000,"pixels":"${pixels(MATRIX_CELLS)}"}]"""),
        )
        val tooMany = List(Animation.MAX_FRAMES + 1) { """{"durationMs":10,"pixels":"${pixels(MATRIX_CELLS)}"}""" }
        assertRejected<AnimationFileException.InvalidContent>(file(frames = tooMany.joinToString(",", "[", "]")))
        assertRejected<AnimationFileException.InvalidContent>(
            file(frames = """[{"durationMs":100,"pixels":"%%% not base64"}]"""),
        )
    }

    @Test
    fun `suggested file name is safe for file systems`() {
        assertEquals("Pulse.myglyphs.json", AnimationFile.suggestedFileName("Pulse"))
        assertEquals("a_b_c.myglyphs.json", AnimationFile.suggestedFileName("a/b:c"))
    }
}
