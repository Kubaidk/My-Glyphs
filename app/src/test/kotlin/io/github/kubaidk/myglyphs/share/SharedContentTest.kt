package io.github.kubaidk.myglyphs.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedContentTest {

    private val send = "android.intent.action.SEND"
    private val uri = "content://gallery/1"

    @Test
    fun `gifs and videos are converted, json is imported`() {
        assertEquals(SharedContent.Media(uri), SharedContent.of(send, "image/gif", uri))
        assertEquals(SharedContent.Media(uri), SharedContent.of(send, "video/mp4", uri))
        assertEquals(SharedContent.AnimationFile(uri), SharedContent.of(send, "application/json", uri))
    }

    @Test
    fun `other intents and types are ignored`() {
        assertNull(SharedContent.of("android.intent.action.MAIN", null, null))
        assertNull(SharedContent.of(send, "image/png", uri))
        assertNull(SharedContent.of(send, null, uri))
        assertNull(SharedContent.of(send, "image/gif", null))
    }

    @Test
    fun `file paths are refused`() {
        assertNull(SharedContent.of(send, "application/json", "file:///data/data/some.app/secret.json"))
    }
}
