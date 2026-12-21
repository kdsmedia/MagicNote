package com.altomedia.magicnotes

import android.content.Context
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.util.AppLock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppLock.setEnabled(context, false)
        context.deleteDatabase("magicnote.db")
    }

    @After
    fun tearDown() {
        context.deleteDatabase("magicnote.db")
    }

    @Test
    fun selectModeShowsCheckboxes() {
        val database = NoteDatabase(context)
        val now = System.currentTimeMillis()
        database.insert(
            com.altomedia.magicnotes.data.Note(
                id = "select-note",
                title = "Pilih aku",
                contentJson = "{\"version\":1,\"runs\":[]}",
                plainText = "Isi",
                bgColor = "cream",
                bgPattern = "lines",
                font = "lora",
                pinned = false,
                createdAt = now,
                updatedAt = now
            )
        )
        database.close()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.btn_select).performClick()
                val recycler = activity.findViewById<androidx.recyclerview.widget.RecyclerView>(
                    R.id.notes_list
                )
                recycler.measure(
                    View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY)
                )
                recycler.layout(0, 0, 720, 900)
                val item = recycler.getChildAt(0)
                assertNotNull(item)
                val checkbox = item.findViewById<android.widget.CheckBox>(R.id.checkbox)
                assertTrue(checkbox.isVisible)
                assertTrue(
                    item.findViewById<View>(R.id.btn_pin).visibility == View.GONE
                )
            }
        }
    }

    @Test
    fun opensRequestedNoteFromWidgetIntent() {
        val database = NoteDatabase(context)
        val now = System.currentTimeMillis()
        database.insert(
            com.altomedia.magicnotes.data.Note(
                id = "widget-note",
                title = "Dari widget",
                contentJson = "{\"version\":1,\"runs\":[]}",
                plainText = "Isi",
                bgColor = "cream",
                bgPattern = "lines",
                font = "lora",
                pinned = false,
                createdAt = now,
                updatedAt = now
            )
        )
        database.close()

        val intent = android.content.Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_NOTE, "widget-note")
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val next = Shadows.shadowOf(activity).nextStartedActivity
                assertNotNull(next)
                assertEquals(EditorActivity::class.java.name, next.component?.className)
                assertEquals("widget-note", next.getStringExtra(EditorActivity.EXTRA_NOTE_ID))
            }
        }
    }

    @Test
    fun showsBrandAndCreatesNativeEditor() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val brand = activity.findViewById<TextView>(R.id.brand)
                assertTrue(brand.text.toString().contains("MagicNote"))

                val shadow = Shadows.shadowOf(activity)
                activity.findViewById<View>(R.id.btn_new).performClick()
                val next = shadow.nextStartedActivity
                assertNotNull(next)
                assertEquals(EditorActivity::class.java.name, next.component?.className)
            }
        }

        val database = NoteDatabase(context)
        val notes = database.getSummaries("")
        database.close()
        assertEquals(1, notes.size)
    }
}
