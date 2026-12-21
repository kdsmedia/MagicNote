package com.altomedia.magicnotes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.util.BackupManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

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

    @Test
    fun backupOnlyContainsImagesReferencedByCurrentOwner() {
        val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        val aliceImage = File(imagesDir, "alice.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val bobImage = File(imagesDir, "bob.png").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val alice = NoteDatabase(context, "alice")
        val bob = NoteDatabase(context, "bob")
        try {
            val now = System.currentTimeMillis()
            alice.insert(
                Note(
                    id = "alice-note",
                    title = "Alice",
                    contentJson = """{"version":1,"runs":[{"type":"image","path":"${aliceImage.absolutePath}"}]}""",
                    plainText = "[Gambar]",
                    bgColor = "cream",
                    bgPattern = "lines",
                    font = "lora",
                    pinned = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
            bob.insert(
                Note(
                    id = "bob-note",
                    title = "Bob",
                    contentJson = """{"version":1,"runs":[{"type":"image","path":"${bobImage.absolutePath}"}]}""",
                    plainText = "[Gambar]",
                    bgColor = "cream",
                    bgPattern = "lines",
                    font = "lora",
                    pinned = false,
                    createdAt = now,
                    updatedAt = now
                )
            )

            val archive = ByteArrayOutputStream()
            BackupManager.backup(context, alice, archive)
            val entries = mutableSetOf<String>()
            ZipInputStream(ByteArrayInputStream(archive.toByteArray())).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries.add(entry.name)
                    zip.closeEntry()
                }
            }

            assertTrue("images/alice.png" in entries)
            assertTrue("images/bob.png" !in entries)
        } finally {
            alice.close()
            bob.close()
            aliceImage.delete()
            bobImage.delete()
        }
    }
}
