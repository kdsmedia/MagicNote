package com.altomedia.magicnotes.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.altomedia.magicnotes.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val size: Long,
    val changelog: String,
    val mandatory: Boolean,
    val apkUrlFallback: String? = null
)

object UpdateManager {
    const val MANIFEST_URL =
        "https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/latest.json"

    private const val MANIFEST_HOST = "raw.githubusercontent.com"
    private val DOWNLOAD_HOSTS = setOf(
        "raw.githubusercontent.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )
    private const val UPDATE_DIR = "updates"
    private const val MAX_APK_BYTES = 200L * 1024L * 1024L
    private const val TIMEOUT_MS = 15_000

    fun parseLatest(json: String): UpdateInfo? {
        return try {
            val objectValue = JSONObject(json)
            val versionCode = objectValue.optInt("versionCode", 0)
            val versionName = objectValue.optString("versionName", "").trim()
            val apkUrl = objectValue.optString("apkUrl", "").trim()
            val sha256 = objectValue.optString("sha256", "").trim().lowercase(Locale.US)
            val size = objectValue.optLong("size", 0L)
            val changelog = objectValue.optString("changelog", "").trim()
            val mandatory = objectValue.optBoolean("mandatory", false)
            val fallback = objectValue.optString("apkUrlFallback", "").trim()
                .takeIf { it.isNotBlank() && isAllowedUrl(it, DOWNLOAD_HOSTS) }

            if (versionCode <= 0 || versionName.isBlank() || size < 0L) return null
            if (!sha256.matches(Regex("[0-9a-f]{64}"))) return null
            if (!isAllowedUrl(apkUrl, DOWNLOAD_HOSTS)) return null

            UpdateInfo(
                versionCode,
                versionName,
                apkUrl,
                sha256,
                size,
                changelog,
                mandatory,
                fallback
            )
        } catch (error: Exception) {
            null
        }
    }

    fun isNewer(info: UpdateInfo, currentVersionCode: Int): Boolean =
        info.versionCode > currentVersionCode

    fun fetchLatest(): UpdateInfo? = fetchLatestResult().getOrNull()

    fun fetchLatestResult(): Result<UpdateInfo> {
        val manifest = URL("$MANIFEST_URL?t=${System.currentTimeMillis()}")
        val connection = (manifest.openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                return Result.failure(IOException("HTTP $code"))
            }
            if (connection.url.host != MANIFEST_HOST) {
                return Result.failure(IOException("Host manifest tidak diizinkan"))
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val info = parseLatest(body)
                ?: return Result.failure(IOException("Manifest pembaruan tidak valid"))
            Result.success(info)
        } catch (error: Exception) {
            Result.failure(error)
        } finally {
            connection.disconnect()
        }
    }

    @Throws(IOException::class)
    fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): File {
        val urls = listOfNotNull(info.apkUrl, info.apkUrlFallback).distinct()
        var failure: Exception? = null
        for (url in urls) {
            try {
                return downloadFrom(context, info, url, onProgress)
            } catch (error: Exception) {
                failure = error
            }
        }
        throw IOException(failure?.message ?: "Unduhan gagal", failure)
    }

    private fun downloadFrom(
        context: Context,
        info: UpdateInfo,
        url: String,
        onProgress: (Int) -> Unit
    ): File {
        if (!isAllowedUrl(url, DOWNLOAD_HOSTS)) {
            throw IOException("Alamat APK tidak diizinkan")
        }

        val directory = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
        directory.listFiles()?.forEach { it.delete() }
        val target = File(directory, "MagicNote-${safeFileName(info.versionName)}.apk")

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.android.package-archive")
        }

        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("Unduhan gagal: HTTP ${connection.responseCode}")
            }
            if (connection.url.host !in DOWNLOAD_HOSTS) {
                throw IOException("Host unduhan tidak diizinkan")
            }
            val contentLength = if (android.os.Build.VERSION.SDK_INT >= 24) {
                connection.contentLengthLong
            } else {
                connection.contentLength.toLong()
            }
            if (contentLength > MAX_APK_BYTES) {
                throw IOException("Ukuran APK terlalu besar")
            }

            var downloaded = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IOException("Ukuran APK terlalu besar")
                        }
                        output.write(buffer, 0, read)
                        if (contentLength > 0) {
                            onProgress(
                                ((downloaded * 100L) / contentLength)
                                    .toInt()
                                    .coerceIn(0, 100)
                            )
                        }
                    }
                }
            }

            if (info.size > 0L && downloaded != info.size) {
                throw IOException("Ukuran APK tidak sesuai")
            }
            if (!sha256Matches(target, info.sha256)) {
                throw IOException("Checksum APK tidak sesuai")
            }
            if (!BuildConfig.DEBUG && !signatureMatches(context, target)) {
                throw IOException("Tanda tangan APK tidak sesuai")
            }
            return target
        } catch (error: Exception) {
            target.delete()
            throw if (error is IOException) error else IOException(error)
        } finally {
            connection.disconnect()
        }
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openInstallSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun sha256Matches(file: File, expected: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        return actual.equals(expected, ignoreCase = true)
    }

    private fun signatureMatches(context: Context, apk: File): Boolean {
        val manager = context.packageManager
        val current = signatures(manager, context.packageName, null)
        val archive = signatures(manager, context.packageName, apk.absolutePath)
        return current.isNotEmpty() && archive.isNotEmpty() && archive.any { it in current }
    }

    @Suppress("DEPRECATION")
    private fun signatures(
        manager: PackageManager,
        packageName: String,
        archivePath: String?
    ): List<String> {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = try {
            if (archivePath == null) {
                manager.getPackageInfo(packageName, flags)
            } else {
                manager.getPackageArchiveInfo(archivePath, flags)
            }
        } catch (error: Exception) {
            null
        } ?: return emptyList()

        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return emptyList()

        return signatures.map { sha256(it.toByteArray()) }
    }

    private fun safeFileName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64).ifBlank { "update" }

    private fun isAllowedUrl(value: String, hosts: Set<String>): Boolean {
        return try {
            val url = URL(value)
            url.protocol == "https" && url.host in hosts
        } catch (error: Exception) {
            false
        }
    }
}
