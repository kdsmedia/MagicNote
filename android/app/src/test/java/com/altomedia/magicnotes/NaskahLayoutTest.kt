package com.altomedia.magicnotes

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NaskahLayoutTest {
    @Test
    fun naskahLayoutHostsTheBundledMagicNaskahPage() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext<Context>(),
            R.style.Theme_MagicNote
        )
        val view = LayoutInflater.from(context).inflate(R.layout.activity_naskah, null)
        assertNotNull(view.findViewById<WebView>(R.id.naskahWebView))
    }

    @Test
    fun bundledMagicNaskahContainsReferenceSections() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val html = context.assets.open("MagicNaskah.html")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        listOf(
            "Pengaturan Produksi Film",
            "HASILKAN NASKAH",
            "Thumbnail / Poster Resmi Film",
            "Kunci Pemeran & Busana Tetap",
            "Daftar Episode & Adegan",
            "episodesContainer",
            "altoChatPanel",
            "adminPanel",
            "magicConfirmModal",
            "showMagicConfirm",
            "onAltoNativeSignedOut",
            "firebase-config.js",
            "tailwind.js"
        ).forEach { marker ->
            assertTrue("Missing MagicNaskah marker: $marker", html.contains(marker))
        }
        context.assets.open("tailwind.js").close()
        context.assets.open("firebase-config.js").close()
    }

    @Test
    fun naskahActivityStartsAsWebShell() {
        val activity = Robolectric.buildActivity(NaskahActivity::class.java).setup().get()
        assertEquals("MagicNaskah", activity.getString(R.string.naskah_title))
        activity.finish()
    }
}
