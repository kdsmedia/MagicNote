package com.altomedia.magicnotes

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.util.NoteImageExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NoteImageExporterTest {
    @Test
    fun rendersNoteAsPngAtExpectedWidth() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bytes = NoteImageExporter.render(
            context,
            "Rencana minggu ini",
            "Dibuat: hari ini",
            "Senin: rapat tim.\nSelasa: menulis proposal.",
            "cream",
            "lines",
            "lora"
        )

        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull(bitmap)
        assertEquals(NoteImageExporter.WIDTH, bitmap!!.width)
        assertTrue(bitmap.height > 0)
    }
}
