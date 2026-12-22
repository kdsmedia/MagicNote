package com.altomedia.magicnotes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.util.NoteImageStore
import java.io.File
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
    fun hidesTrashedNotesFromGetByIdButKeepsThemForRestore() {
        val note = note("note-trashed", "Sampah", "Isi")
        database.insert(note)

        database.trash(note.id)

        assertNull(database.getById(note.id))
        assertNotNull(database.getById(note.id, includeDeleted = true))
    }

    @Test
    fun claimsDeviceLocalNotesWhenAnAccountSignsIn() {
        val local = NoteDatabase(context, "local")
        local.insert(note("local-note", "Lokal", "Isi lokal"))
        local.close()

        val alice = NoteDatabase(context, "alice")
        try {
            assertEquals(1, alice.claimLocalNotes())
            assertEquals(listOf("local-note"), alice.getSummaries("").map { it.id })
            assertEquals(0, alice.claimLocalNotes())
        } finally {
            alice.close()
        }
    }

    @Test
    fun imageCleanupKeepsReferencedFilesAndDeletesOrphans() {
        val images = File(context.filesDir, "images").apply { mkdirs() }
        val kept = File(images, "kept.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val orphan = File(images, "orphan.jpg").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val note = note("image-note", "Gambar", "Isi").copy(
            contentJson = """{"version":1,"runs":[{"type":"image","path":"${kept.absolutePath}"}]}"""
        )
        database.insert(note)

        NoteImageStore.cleanup(context, database)
        assertTrue(kept.exists())
        assertTrue(!orphan.exists())

        database.delete(note.id)
        NoteImageStore.cleanup(context, database)
        assertTrue(!kept.exists())
    }

    @Test
    fun summaryQueryOnlyLoadsPreviewText() {
        val note = note("note-preview", "Judul", "z".repeat(1_000))
        database.insert(note)

        val summary = database.getSummaries("").first()

        assertEquals("", summary.contentJson)
        assertTrue(summary.plainText.length <= 240)
    }

    @Test
    fun isolatesNotesFoldersTagsAndMutationsByOwner() {
        val alice = NoteDatabase(context, "alice")
        val bob = NoteDatabase(context, "bob")
        try {
            alice.insert(note("alice-note", "Rahasia Alice", "Isi Alice").copy(
                folder = "Pribadi",
                tags = "alice"
            ))
            bob.insert(note("bob-note", "Rahasia Bob", "Isi Bob").copy(
                folder = "Kerja",
                tags = "bob"
            ))

            assertEquals(listOf("alice-note"), alice.getSummaries("").map { it.id })
            assertEquals(listOf("bob-note"), bob.getSummaries("").map { it.id })
            assertEquals(listOf("Pribadi"), alice.getFolders())
            assertEquals(listOf("Kerja"), bob.getFolders())
            assertEquals(listOf("alice"), alice.getTags())
            assertEquals(listOf("bob"), bob.getTags())

            assertNull(bob.getById("alice-note"))
            bob.delete("alice-note")
            bob.trash("alice-note")
            bob.setPinned("alice-note", true)
            assertNotNull(alice.getById("alice-note"))
            assertEquals(false, alice.getById("alice-note")?.pinned)
            assertEquals(null, alice.getById("alice-note")?.deletedAt)
        } finally {
            alice.close()
            bob.close()
        }
    }

    @Test
    fun migratesLegacyNotesToTheActiveOwner() {
        database.close()
        context.deleteDatabase("magicnote.db")
        val old = context.openOrCreateDatabase("magicnote.db", Context.MODE_PRIVATE, null)
        old.execSQL(
            """
            CREATE TABLE notes (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                content_json TEXT NOT NULL,
                plain_text TEXT NOT NULL,
                bg_color TEXT NOT NULL,
                bg_pattern TEXT NOT NULL,
                font TEXT NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                folder TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '',
                deleted_at INTEGER,
                reminder_at INTEGER,
                is_private INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        old.execSQL(
            """
            INSERT INTO notes (
                id, title, content_json, plain_text, bg_color, bg_pattern, font,
                pinned, created_at, updated_at
            ) VALUES ('legacy-note', 'Lama', '{}', 'Isi lama', 'cream', 'lines', 'lora', 0, 1, 1)
            """.trimIndent()
        )
        old.version = 2
        old.close()

        val alice = NoteDatabase(context, "alice")
        val bob = NoteDatabase(context, "bob")
        try {
            assertEquals(listOf("legacy-note"), alice.getSummaries("").map { it.id })
            assertEquals(0, bob.getSummaries("").size)
        } finally {
            alice.close()
            bob.close()
        }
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
