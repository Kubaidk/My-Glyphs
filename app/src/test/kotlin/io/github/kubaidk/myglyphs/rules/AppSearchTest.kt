package io.github.kubaidk.myglyphs.rules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {

    @Test
    fun `blank query matches everything`() {
        assertTrue(AppSearch.matches("Discord", ""))
        assertTrue(AppSearch.matches("Discord", "  "))
    }

    @Test
    fun `part of the name matches, ignoring case and surrounding spaces`() {
        assertTrue(AppSearch.matches("Instagram", " GRAM "))
        assertFalse(AppSearch.matches("Instagram", "discord"))
    }

    @Test
    fun `diacritics are ignored on both sides`() {
        assertTrue(AppSearch.matches("Česká spořitelna", "ceska"))
        assertTrue(AppSearch.matches("Zpravy", "zprávy"))
    }

    @Test
    fun `all words must match, in any order`() {
        assertTrue(AppSearch.matches("Google Play Store", "store google"))
        assertFalse(AppSearch.matches("Google Play Store", "google maps"))
    }
}
