package com.altomedia.magicnotes

import com.altomedia.magicnotes.util.TextSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextSearchTest {
    @Test
    fun findAllFindsEveryNonOverlappingMatch() {
        val matches = TextSearch.findAll("Halo halo HALO", "halo")

        assertEquals(3, matches.size)
        assertEquals(0, matches[0].start)
        assertEquals(4, matches[0].end)
    }

    @Test
    fun caseSensitiveSearchRespectsCase() {
        val matches = TextSearch.findAll("Halo halo HALO", "halo", caseSensitive = true)

        assertEquals(1, matches.size)
        assertEquals(5, matches[0].start)
    }

    @Test
    fun nextCanFindAfterCursorAndWrapAround() {
        val text = "satu dua satu"

        assertEquals(9, TextSearch.next(text, "satu", 5)?.start)
        assertEquals(0, TextSearch.next(text, "satu", 0)?.start)
        assertNull(TextSearch.next(text, "tidak ada", 0))
    }

    @Test
    fun emptyQueryFindsNothing() {
        assertEquals(0, TextSearch.findAll("teks", "").size)
        assertNull(TextSearch.next("teks", "", 0))
    }
}
