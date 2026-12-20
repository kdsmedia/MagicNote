package com.altomedia.magicnotes

import com.altomedia.magicnotes.util.NoteStats
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteStatsTest {
    @Test
    fun countsWordsCharactersAndReadingTime() {
        val stats = NoteStats.from("Satu dua tiga empat.")

        assertEquals(4, stats.words)
        assertEquals(20, stats.characters)
        assertEquals(17, stats.charactersWithoutSpaces)
        assertEquals(1, stats.readingMinutes)
    }

    @Test
    fun emptyTextHasNoWordsOrReadingTime() {
        val stats = NoteStats.from("   \n ")

        assertEquals(0, stats.words)
        assertEquals(5, stats.characters)
        assertEquals(0, stats.charactersWithoutSpaces)
        assertEquals(0, stats.readingMinutes)
    }

    @Test
    fun imagePlaceholderIsNotCountedAsAWord() {
        val stats = NoteStats.from("Halo \uFFFC dunia")

        assertEquals(2, stats.words)
    }
}
