package com.altomedia.magicnotes

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun magicNaskahUsesSharedFrontAppLoginOnly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val html = context.assets.open("MagicNaskah.html")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        assertFalse(html.contains("profileLoginBtn"))
        assertFalse(html.contains("profileLogoutBtn"))
        assertFalse(html.contains("adminSignOut"))
        assertFalse(html.contains("handleGoogleAuthAction"))
        assertFalse(html.contains("logoutCurrentAccount"))
        assertTrue(html.contains("Silakan login di halaman utama aplikasi"))
    }

    @Test
    fun magicNaskahPreservesLocalProjectsWhenSessionResets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val html = context.assets.open("MagicNaskah.html")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val reset = Regex(
            "function clearUserSessionData\\(\\)[\\s\\S]*?\\n        }"
        ).find(html)?.value
        assertNotNull(reset)
        assertFalse(reset.orEmpty().contains("localStorage.clear"))
        assertTrue(reset.orEmpty().contains("loadLocalProjects()"))
    }

    @Test
    fun magicNaskahMediaFailuresUseGenericRetryText() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val html = context.assets.open("MagicNaskah.html")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        assertTrue(html.contains("function getMediaFailureText"))
        assertTrue(html.contains("const failureText = getMediaFailureText('gambar', sceneNumber);"))
        assertTrue(html.contains("const failureText = getMediaFailureText('video', sceneNumber);"))
        assertTrue(html.contains("const failureText = getMediaFailureText('thumbnail');"))
        assertFalse(html.contains("Gagal render video:"))
        assertFalse(html.contains("Gagal merender Scene"))
    }

    @Test
    fun magicNaskahAndNativeUseSameFirebaseProject() {
        val moduleDir = listOf(File("."), File("app"), File("android/app"))
            .map(File::getAbsoluteFile)
            .firstOrNull { File(it, "google-services.json").isFile }
            ?: error("google-services.json not found")
        val nativeConfig = File(moduleDir, "google-services.json").readText()
        val webConfig = File(moduleDir, "src/main/assets/firebase-config.js").readText()
        val adminConfigFile = listOf(
            File(moduleDir, "../../ALTOMEDIA/admin/firebase-config.js"),
            File(moduleDir, "../ALTOMEDIA/admin/firebase-config.js"),
            File(moduleDir, "ALTOMEDIA/admin/firebase-config.js")
        ).map(File::getCanonicalFile).firstOrNull { it.isFile }
            ?: error("admin firebase-config.js not found")
        val adminConfig = adminConfigFile.readText()
        val nativeProject = Regex(""""project_id"\s*:\s*"([^"]+)"""")
            .find(nativeConfig)?.groupValues?.get(1)
        val webProject = Regex("""projectId\s*:\s*"([^"]+)"""")
            .find(webConfig)?.groupValues?.get(1)
        val webAppId = Regex("""appId\s*:\s*"([^"]+)"""")
            .find(webConfig)?.groupValues?.get(1)
        val adminProject = Regex("""projectId\s*:\s*"([^"]+)"""")
            .find(adminConfig)?.groupValues?.get(1)
        val adminAppId = Regex("""appId\s*:\s*"([^"]+)"""")
            .find(adminConfig)?.groupValues?.get(1)
        val webApiKey = Regex("""apiKey\s*:\s*"([^"]+)"""")
            .find(webConfig)?.groupValues?.get(1)
        val adminApiKey = Regex("""apiKey\s*:\s*"([^"]+)"""")
            .find(adminConfig)?.groupValues?.get(1)

        assertEquals("magicnotes-32d73", nativeProject)
        assertEquals(nativeProject, webProject)
        assertEquals(nativeProject, adminProject)
        assertEquals(webAppId, adminAppId)
        assertEquals(webApiKey, adminApiKey)
        assertTrue("MagicNaskah must use the Firebase Web app registration", webAppId?.contains(":web:") == true)
    }

    @Test
    fun naskahActivityStartsAsWebShell() {
        val activity = Robolectric.buildActivity(NaskahActivity::class.java).setup().get()
        assertEquals("MagicNaskah", activity.getString(R.string.naskah_title))
        activity.finish()
    }
}
