package com.altomedia.magicnotes

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NaskahLayoutTest {
    @Test
    fun naskahLayoutInflatesWithNativeFormAndActions() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_MagicNote
        )
        val view = LayoutInflater.from(context).inflate(R.layout.activity_naskah, null)
        assertNotNull(view.findViewById(R.id.naskahIdea))
        assertNotNull(view.findViewById(R.id.naskahDuration))
        assertNotNull(view.findViewById(R.id.naskahGenre))
        assertNotNull(view.findViewById(R.id.naskahStyle))
        assertNotNull(view.findViewById(R.id.naskahGenerate))
        assertNotNull(view.findViewById(R.id.naskahCopy))
        assertNotNull(view.findViewById(R.id.naskahSave))
        assertNotNull(view.findViewById(R.id.naskahDownload))
        assertNotNull(view.findViewById(R.id.naskahResult))
    }

    @Test
    fun naskahActivityStartsAsNativePage() {
        val activity = Robolectric.buildActivity(NaskahActivity::class.java).setup().get()
        assertEquals("MagicNaskah", activity.getString(R.string.naskah_title))
        activity.finish()
    }
}
