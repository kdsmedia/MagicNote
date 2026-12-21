package com.altomedia.magicnotes

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.TextView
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
        assertNotNull(view.findViewById(R.id.naskahCountry))
        assertNotNull(view.findViewById(R.id.naskahLanguage))
        assertNotNull(view.findViewById(R.id.naskahCustomLanguage))
        assertNotNull(view.findViewById(R.id.naskahAspect))
        assertNotNull(view.findViewById(R.id.naskahGenre))
        assertNotNull(view.findViewById(R.id.naskahStyle))
        assertNotNull(view.findViewById(R.id.naskahCinematography))
        assertNotNull(view.findViewById(R.id.naskahCastNames))
        assertNotNull(view.findViewById(R.id.naskahPickCastPhotos))
        assertNotNull(view.findViewById(R.id.naskahCastPhotoList))
        assertNotNull(view.findViewById(R.id.naskahGenerate))
        assertNotNull(view.findViewById(R.id.naskahEpisodeFilter))
        assertNotNull(view.findViewById(R.id.naskahSceneList))
        assertNotNull(view.findViewById(R.id.naskahCopy))
        assertNotNull(view.findViewById(R.id.naskahSave))
        assertNotNull(view.findViewById(R.id.naskahDownload))
        assertNotNull(view.findViewById(R.id.naskahResult))
        assertNotNull(view.findViewById(R.id.naskahHistory))
    }

    @Test
    fun naskahSceneCardContainsContinuityAndCopyActions() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_MagicNote
        )
        val view = LayoutInflater.from(context)
            .inflate(R.layout.item_naskah_scene, null)
        assertNotNull(view.findViewById<TextView>(R.id.sceneNumber))
        assertNotNull(view.findViewById<TextView>(R.id.sceneMeta))
        assertNotNull(view.findViewById<TextView>(R.id.sceneDialogue))
        assertNotNull(view.findViewById(R.id.sceneCopyText))
        assertNotNull(view.findViewById(R.id.sceneCopyPrompt))
    }

    @Test
    fun naskahActivityStartsAsNativePage() {
        val activity = Robolectric.buildActivity(NaskahActivity::class.java).setup().get()
        assertEquals("MagicNaskah", activity.getString(R.string.naskah_title))
        activity.finish()
    }
}
