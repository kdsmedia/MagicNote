package com.altomedia.magicnotes

import com.altomedia.magicnotes.util.TextImport
import org.junit.Assert.assertEquals
import org.junit.Test

class TextImportTest {
    @Test
    fun usesMarkdownHeadingAsTitle() {
        assertEquals(
            "Rencana mingguan",
            TextImport.title("catatan.md", "# Rencana mingguan\n\nIsi catatan")
        )
    }

    @Test
    fun fallsBackToFileNameWithoutExtension() {
        assertEquals("catatan", TextImport.title("catatan.txt", "Isi tanpa judul"))
    }

    @Test
    fun fallsBackToFirstNonBlankLine() {
        assertEquals("Baris pertama", TextImport.title(null, "\n\nBaris pertama\nBaris kedua"))
    }

    @Test
    fun removesBomAndTrailingBlankLines() {
        assertEquals("Isi", TextImport.body("\uFEFFIsi\n\n"))
    }
}
