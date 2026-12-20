package com.altomedia.magicnotes

import android.content.Context
import android.view.LayoutInflater
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetTest {
    @Test
    fun inflatesWidgetLayout() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val view = LayoutInflater.from(context).inflate(R.layout.widget_magicnote, null)

        assertNotNull(view.findViewById(R.id.widget_title))
        assertNotNull(view.findViewById(R.id.widget_note_1))
        assertNotNull(view.findViewById(R.id.widget_note_2))
        assertNotNull(view.findViewById(R.id.widget_note_3))
        assertNotNull(view.findViewById(R.id.widget_empty))
        assertNotNull(view.findViewById(R.id.widget_new))
    }
}
