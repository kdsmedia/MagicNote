package com.altomedia.magicnotes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteDatabaseTest {
    private lateinit var context: Context
    private lateinit var database: NoteDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("magicnote.db")
        database = NoteDatabase(context)
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("magicnote.db")
    }

    @Test
    fun insertsSearchesUpdatesAndDeletesNotes() {
        val first = note("note-1", "Liburan", "Rencana ke pantai")
        val second = note("note-2", "Belanja", "Beli kopi dan susu")
        database.insert(first)
        database.insert(second)

        assertEquals(2, database.getSummaries("").size)
        assertEquals(1, database.getSummaries("pantai").size)
        assertEquals("note-1", database.getSummaries("pantai").first().id)

        first.title = "Liburan panjang"
        first.plainText = "Rencana ke pantai dan gunung"
        first.updatedAt += 10
        assertTrue(database.update(first))

        val loaded = database.getById("note-1")
        assertNotNull(loaded)
        assertEquals("Liburan panjang", loaded?.title)
        assertEquals(1, database.getSummaries("gunung").size)

        database.deleteMany(listOf("note-1", "note-2"))
        assertNull(database.getById("note-1"))
        assertEquals(0, database.getSummaries("").size)
    }

    @Test
    fun keepsVeryLongNotesWithoutTruncation() {
        val content = "x".repeat(300_000)
        val plain = "y".repeat(300_000)
        val note = note("note-long", "Panjang", plain).copy(contentJson = content)

        database.insert(note)
        val loaded = database.getById("note-long")

        assertNotNull(loaded)
        assertEquals(content.length, loaded?.contentJson?.length)
        assertEquals(plain.length, loaded?.plainText?.length)
    }

    @Test
    fun filtersFoldersTagsAndRestoresFromTrash() {
        val work = note("note-work", "Rapat", "Agenda rapat").copy(
            folder = "Kerja",
            tags = "ide,kerja"
        )
        val home = note("note-home", "Belanja", "Beli susu").copy(
            folder = "Rumah",
            tags = "belanja"
        )
        database.insert(work)
        database.insert(home)

        assertEquals(1, database.getSummaries("", folder = "Kerja").size)
        assertEquals("note-work", database.getSummaries("", folder = "Kerja").first().id)
        assertEquals(1, database.getSummaries("", tag = "ide").size)
        assertEquals(listOf("Kerja", "Rumah"), database.getFolders())
        assertEquals(listOf("belanja", "ide", "kerja"), database.getTags())

        database.trash(work.id)
        assertEquals(1, database.getSummaries("").size)
        assertEquals(1, database.getSummaries("", onlyDeleted = true).size)
        assertEquals("note-work", database.getSummaries("", onlyDeleted = true).first().id)

        database.restore(work.id)
        assertEquals(2, database.getSummaries("").size)
        assertEquals(0, database.getSummaries("", onlyDeleted = true).size)
    }

    @Test
    fun storesAndClearsReminder() {
        val note = note("note-reminder", "Pengingat", "Isi")
        database.insert(note)

        database.setReminder(note.id, 1_900_000_000_000L)
        assertEquals(1_900_000_000_000L, database.getById(note.id)?.reminderAt)

        database.setReminder(note.id, null)
        assertEquals(null, database.getById(note.id)?.reminderAt)
    }

    @Test
    fun summaryQueryOnlyLoadsPreviewText() {
        val note = note("note-preview", "Judul", "z".repeat(1_000))
        database.insert(note)

        val summary = database.getSummaries("").first()

        assertEquals("", summary.contentJson)
        assertTrue(summary.plainText.length <= 240)
    }

    private fun note(id: String, title: String, plain: String): Note {
        val now = System.currentTimeMillis()
        return Note(
            id = id,
            title = title,
            contentJson = "{\"version\":1,\"runs\":[]}",
            plainText = plain,
            bgColor = "cream",
            bgPattern = "lines",
            font = "lora",
            pinned = false,
            createdAt = now,
            updatedAt = now
        )
    }
}
