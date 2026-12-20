package com.altomedia.magicnotes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.util.BackupManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupManagerTest {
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
    fun backsUpAndRestoresNotesWithFoldersTagsAndTrash() {
        val now = System.currentTimeMillis()
        val note = Note(
            id = "backup-note",
            title = "Backup",
            contentJson = "{\"version\":1,\"runs\":[{\"type\":\"text\",\"text\":\"Isi\"}]}",
            plainText = "Isi",
            bgColor = "sky",
            bgPattern = "grid",
            font = "poppins",
            pinned = true,
            createdAt = now,
            updatedAt = now,
            folder = "Arsip",
            tags = "penting,backup"
        )
        database.insert(note)

        val archive = ByteArrayOutputStream()
        BackupManager.backup(context, database, archive)
        database.delete(note.id)
        assertEquals(0, database.getSummaries("").size)

        val restored = BackupManager.restore(
            context,
            database,
            ByteArrayInputStream(archive.toByteArray())
        )

        assertEquals(1, restored)
        val loaded = database.getById(note.id)
        assertNotNull(loaded)
        assertEquals("Backup", loaded?.title)
        assertEquals("Arsip", loaded?.folder)
        assertEquals("penting,backup", loaded?.tags)
        assertEquals("sky", loaded?.bgColor)
        assertEquals("grid", loaded?.bgPattern)
        assertEquals("poppins", loaded?.font)
    }
}
