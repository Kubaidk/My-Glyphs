package io.github.kubaidk.myglyphs.music

import io.github.kubaidk.myglyphs.core.data.VolumeGlyph
import io.github.kubaidk.myglyphs.core.data.VolumeStyle
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.glyph.api.PlaybackState
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import io.github.kubaidk.myglyphs.volume.VolumePictures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MusicControllerTest {

    private val renderer = FakeGlyphRenderer()
    private val isMet = MutableStateFlow(true)
    private var opened = 0
    private var closed = 0
    private val capture = AudioCapture.Factory {
        opened++
        object : AudioCapture {
            override val samplingRateHz = 48_000
            override val size = 1024
            override fun read(fft: ByteArray) = fft.fill(100)
            override fun close() { closed++ }
        }
    }
    private var volume = 50
    private val pictures = VolumePictures { VolumeGlyph.pixels(VolumeStyle.NUMBER, it) }
    private val controller = MusicController(renderer, capture, { volume }, pictures) { isMet }
    private val shown get() = (renderer.state.value as? PlaybackState.Playing)?.frame?.toIntArray()

    private fun TestScope.start() = launch { controller.run() }.also { runCurrent() }

    @Test
    fun `turning it off releases the audio`() = runTest {
        val job = start()
        assertEquals(MusicState.SHOWING, controller.state.value)
        assertTrue(shown!!.sum() > 0)
        job.cancel()
        runCurrent()
        assertEquals(MusicState.OFF, controller.state.value)
        assertEquals(PlaybackState.Idle, renderer.state.value)
        assertEquals(1, closed)
    }

    @Test
    fun `reads the audio only while the condition is met`() = runTest {
        isMet.value = false
        val job = start()
        assertEquals(MusicState.WAITING, controller.state.value)
        assertEquals(0, opened)

        isMet.value = true
        runCurrent()
        assertEquals(MusicState.SHOWING, controller.state.value)
        isMet.value = false
        runCurrent()
        assertEquals(MusicState.WAITING, controller.state.value)
        assertEquals(PlaybackState.Idle, renderer.state.value)
        assertEquals(1, closed)
        job.cancel()
    }

    @Test
    fun `comes back after a notification`() = runTest {
        val job = start()
        launch { renderer.play(Animation(listOf(Frame.blank(5_000)))) }
        advanceTimeBy(1_000)
        assertEquals(0, shown!!.sum())
        advanceTimeBy(6_000)
        assertTrue(shown!!.sum() > 0)
        job.cancel()
    }

    @Test
    fun `does not interrupt a notification that is already playing`() = runTest {
        launch { renderer.play(Animation(listOf(Frame.blank(5_000)))) }
        runCurrent()
        val job = start()
        advanceTimeBy(4_000)
        assertEquals(0, shown!!.sum())
        advanceTimeBy(3_000)
        assertTrue(shown!!.sum() > 0)
        job.cancel()
    }

    @Test
    fun `after the tile turned the matrix off, waits for the next time`() = runTest {
        val job = start()
        renderer.stop()
        runCurrent()
        assertEquals(MusicState.WAITING, controller.state.value)
        assertEquals(1, closed)
        isMet.value = false
        runCurrent()
        isMet.value = true
        runCurrent()
        assertEquals(MusicState.SHOWING, controller.state.value)
        job.cancel()
    }

    @Test
    fun `shows a changed volume for a while`() = runTest {
        val job = start()
        volume = 60
        // Frames, not time: the fake renderer measures real time, which hardly passes here.
        while (renderer.renderedFrameCount < 5) advanceTimeBy(50)
        assertArrayEquals(VolumeGlyph.pixels(VolumeStyle.NUMBER, 60), shown)
        while (renderer.renderedFrameCount < 60) advanceTimeBy(50)
        assertFalse(VolumeGlyph.pixels(VolumeStyle.NUMBER, 60).contentEquals(shown))
        job.cancel()
    }

    @Test
    fun `tells missing notification access from a refused capture`() = runTest {
        val refused = MusicController(renderer, { throw IllegalStateException("no") }, { volume }, pictures) { isMet }
        refused.run()
        assertEquals(MusicState.FAILED, refused.state.value)
        val noAccess = MusicController(renderer, capture, { volume }, pictures) { flow { throw SecurityException("no") } }
        noAccess.run()
        assertEquals(MusicState.NO_NOTIFICATION_ACCESS, noAccess.state.value)
    }

    @Test
    fun `face down needs a clear move to change`() {
        val tracker = FaceDownTracker()
        assertFalse(tracker.onZ(9.8f))
        assertFalse(tracker.onZ(-6f))
        assertTrue(tracker.onZ(-9.8f))
        assertTrue(tracker.onZ(-6f))
        assertFalse(tracker.onZ(0f))
    }
}
