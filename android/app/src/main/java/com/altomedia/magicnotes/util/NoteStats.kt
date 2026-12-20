package com.altomedia.magicnotes.util

data class NoteStats(
    val words: Int,
    val characters: Int,
    val charactersWithoutSpaces: Int,
    val readingMinutes: Int
) {
    companion object {
        private const val WORDS_PER_MINUTE = 200
        private const val IMAGE_PLACEHOLDER = '\uFFFC'

        fun from(text: CharSequence): NoteStats {
            val normalized = text.toString().replace(IMAGE_PLACEHOLDER, ' ')
            val words = normalized.split(Regex("\\s+")).count { it.isNotBlank() }
            val readingMinutes = if (words == 0) 0 else (words + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE
            return NoteStats(
                words = words,
                characters = normalized.length,
                charactersWithoutSpaces = normalized.count { !it.isWhitespace() },
                readingMinutes = readingMinutes
            )
        }
    }
}
