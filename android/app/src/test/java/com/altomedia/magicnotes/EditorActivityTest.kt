package com.altomedia.magicnotes

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EditorActivityTest {
    private lateinit var context: Context
    private lateinit var database: NoteDatabase
    private lateinit var note: Note

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("magicnote.db")
        database = NoteDatabase(context)
        val now = System.currentTimeMillis()
        note = Note(
            id = "editor-note",
            title = "",
            contentJson = "{\"version\":1,\"runs\":[]}",
            plainText = "",
            bgColor = "cream",
            bgPattern = "lines",
            font = "lora",
            pinned = false,
            createdAt = now,
            updatedAt = now
        )
        database.insert(note)
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("magicnote.db")
    }

    @Test
    fun autosavesTitleAndBody() {
        val intent = Intent(context, EditorActivity::class.java)
            .putExtra(EditorActivity.EXTRA_NOTE_ID, note.id)

        ActivityScenario.launch<EditorActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<EditText>(R.id.title_input).setText("Rencana liburan")
                activity.findViewById<EditText>(R.id.editor)
                    .setText("Pergi ke pantai bersama keluarga.")
            }
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        }

        val saved = database.getById(note.id)
        assertNotNull(saved)
        assertEquals("Rencana liburan", saved?.title)
        assertEquals("Pergi ke pantai bersama keluarga.", saved?.plainText)
    }

    @Test
    fun closingWithoutChangesDoesNotBumpUpdatedAt() {
        val before = database.getById(note.id)?.updatedAt
        val intent = Intent(context, EditorActivity::class.java)
            .putExtra(EditorActivity.EXTRA_NOTE_ID, note.id)

        ActivityScenario.launch<EditorActivity>(intent).use { }

        val after = database.getById(note.id)?.updatedAt
        assertEquals(before, after)
    }

    @Test
    fun checklistButtonTogglesMarker() {
        val intent = Intent(context, EditorActivity::class.java)
            .putExtra(EditorActivity.EXTRA_NOTE_ID, note.id)

        ActivityScenario.launch<EditorActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val editor = activity.findViewById<EditText>(R.id.editor)
                editor.setText("☐ Beli susu")
                editor.setSelection(2)

                activity.findViewById<View>(R.id.btn_checklist).performClick()
                assertEquals("☑ Beli susu", editor.text.toString())

                activity.findViewById<View>(R.id.btn_checklist).performClick()
                assertEquals("☐ Beli susu", editor.text.toString())
            }
        }
    }

    @Test
    fun updatesLiveStatsWhileTyping() {
        val intent = Intent(context, EditorActivity::class.java)
            .putExtra(EditorActivity.EXTRA_NOTE_ID, note.id)

        ActivityScenario.launch<EditorActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<EditText>(R.id.editor)
                    .setText("satu dua tiga empat")

                val stats = activity.findViewById<android.widget.TextView>(R.id.editor_stats)
                assertEquals(
                    activity.getString(R.string.editor_stats, 4, 19, 1),
                    stats.text.toString()
                )
            }
        }
    }

    @Test
    fun lyricsReplaceWholeNoteEvenWhenTextIsSelected() {
        val intent = Intent(context, EditorActivity::class.java)
            .putExtra(EditorActivity.EXTRA_NOTE_ID, note.id)

        ActivityScenario.launch<EditorActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val editor = activity.findViewById<EditText>(R.id.editor)
                editor.setText("Isi lama yang tidak boleh tersisa")
                editor.setSelection(0, 4)

                activity.insertAltoResult(
                    result = "[Verse 1]\nLirik baru",
                    replace = true,
                    replaceAll = true
                )

                assertEquals("[Verse 1]\nLirik baru", editor.text.toString())
            }
        }
    }

    @Test
    fun loadsExistingContent() {
        note.title = "Catatan lama"
        note.contentJson =
            "{\"version\":1,\"runs\":[{\"type\":\"text\",\"text\":\"Isi lama\"}]}"
        note.plainText = "Isi lama"
        database.update(note)

        val intent = Intent(context, EditorActivity::class.java)
            .putExtra(EditorActivity.EXTRA_NOTE_ID, note.id)

        ActivityScenario.launch<EditorActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(
                    "Catatan lama",
                    activity.findViewById<EditText>(R.id.title_input).text.toString()
                )
                assertEquals(
                    "Isi lama",
                    activity.findViewById<EditText>(R.id.editor).text.toString()
                )
            }
        }
    }
}
