package com.altomedia.magicnotes

import com.altomedia.magicnotes.util.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateManagerTest {
    private val hash = "a".repeat(64)

    @Test
    fun parsesValidManifest() {
        val info = UpdateManager.parseLatest(
            """
            {
              "versionCode": 3,
              "versionName": "1.2.0",
              "apkUrl": "https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/MagicNote-1.2.0.apk",
              "sha256": "$hash",
              "size": 12345,
              "changelog": "Perbaikan OTA",
              "mandatory": false
            }
            """.trimIndent()
        )

        assertNotNull(info)
        assertEquals(3, info?.versionCode)
        assertEquals("1.2.0", info?.versionName)
        assertEquals(hash, info?.sha256)
        assertEquals(12345L, info?.size)
        assertEquals("Perbaikan OTA", info?.changelog)
    }

    @Test
    fun rejectsUnsafeOrIncompleteManifest() {
        assertNull(
            UpdateManager.parseLatest(
                """{"versionCode":3,"versionName":"1.2.0","apkUrl":"http://evil.test/app.apk","sha256":"$hash"}"""
            )
        )
        assertNull(
            UpdateManager.parseLatest(
                """{"versionCode":3,"versionName":"1.2.0","apkUrl":"https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/app.apk","sha256":"bad"}"""
            )
        )
        assertNull(UpdateManager.parseLatest("not json"))
    }

    @Test
    fun acceptsGitHubReleaseAssetUrl() {
        val info = UpdateManager.parseLatest(
            """{"versionCode":7,"versionName":"1.2.4","apkUrl":"https://github.com/kdsmedia/MagicNote/releases/download/v1.2.4/MagicNote-1.2.4.apk","sha256":"$hash","size":12345}"""
        )

        assertNotNull(info)
        assertEquals(7, info?.versionCode)
    }

    @Test
    fun parsesFallbackDownloadUrl() {
        val info = UpdateManager.parseLatest(
            """{"versionCode":10,"versionName":"1.2.7","apkUrl":"https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/app.apk","apkUrlFallback":"https://github.com/kdsmedia/MagicNote/releases/download/v1.2.7/app.apk","sha256":"$hash","size":12345}"""
        )

        assertNotNull(info)
        assertEquals(
            "https://github.com/kdsmedia/MagicNote/releases/download/v1.2.7/app.apk",
            info?.apkUrlFallback
        )
    }

    @Test
    fun ignoresUnsafeFallbackDownloadUrl() {
        val info = UpdateManager.parseLatest(
            """{"versionCode":10,"versionName":"1.2.7","apkUrl":"https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/app.apk","apkUrlFallback":"http://evil.test/app.apk","sha256":"$hash","size":12345}"""
        )

        assertNotNull(info)
        assertNull(info?.apkUrlFallback)
    }

    @Test
    fun comparesVersionCodes() {
        val info = UpdateManager.parseLatest(
            """{"versionCode":4,"versionName":"1.3.0","apkUrl":"https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/app.apk","sha256":"$hash"}"""
        )
        assertNotNull(info)
        assertTrue(UpdateManager.isNewer(info!!, 3))
        assertFalse(UpdateManager.isNewer(info, 4))
    }

    @Test
    fun computesSha256() {
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            UpdateManager.sha256("hello".toByteArray())
        )
    }
}
