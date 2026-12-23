package io.github.kubaidk.myglyphs.rules

import java.text.Normalizer

/** Pure logic of the app picker's search field. */
object AppSearch {

    private val diacritics = Regex("\\p{Mn}+")

    /**
     * True if [label] contains every word of [query], ignoring case and diacritics
     * ("ceska" finds "Česká spořitelna"). A blank query matches everything.
     */
    fun matches(label: String, query: String): Boolean {
        val text = normalize(label)
        return normalize(query).split(' ').all { it in text }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFD).replace(diacritics, "").lowercase()
}
