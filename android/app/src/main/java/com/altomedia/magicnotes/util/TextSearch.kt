package com.altomedia.magicnotes.util

data class TextMatch(val start: Int, val end: Int)

object TextSearch {
    fun findAll(text: CharSequence, query: String, caseSensitive: Boolean = false): List<TextMatch> {
        if (query.isEmpty()) return emptyList()
        val source = text.toString()
        if (query.length > source.length) return emptyList()

        val matches = mutableListOf<TextMatch>()
        var index = 0
        while (index <= source.length - query.length) {
            if (source.regionMatches(index, query, 0, query.length, !caseSensitive)) {
                matches += TextMatch(index, index + query.length)
                index += query.length
            } else {
                index++
            }
        }
        return matches
    }

    fun next(
        text: CharSequence,
        query: String,
        from: Int,
        caseSensitive: Boolean = false
    ): TextMatch? {
        if (query.isEmpty()) return null
        val source = text.toString()
        if (query.length > source.length) return null
        var index = from.coerceIn(0, source.length)
        while (index <= source.length - query.length) {
            if (source.regionMatches(index, query, 0, query.length, !caseSensitive)) {
                return TextMatch(index, index + query.length)
            }
            index++
        }
        return null
    }
}
