package com.altomedia.magicnotes

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import com.altomedia.magicnotes.databinding.ActivityNaskahBinding
import com.altomedia.magicnotes.util.AdminStore
import com.altomedia.magicnotes.util.AuthManager
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.google.firebase.auth.FirebaseUser
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Native shell for the exact MagicNaskah web experience.
 *
 * MagicNaskah.html is bundled as an asset so the layout, copy, and features stay identical
 * to the reference. Android only supplies what a browser cannot: Google sign-in, file
 * picking, downloads, notifications, and system links.
 */
class NaskahActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNaskahBinding
    private lateinit var assetLoader: WebViewAssetLoader
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var pendingDownload: PendingDownload? = null
    private var sessionSynced = false
    private var authBusy = false
    private var backCheckInFlight = false

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = fileChooserCallback
        fileChooserCallback = null
        callback?.onReceiveValue(
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        )
    }

    private val createFileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingDownload
        pendingDownload = null
        val uri = result.data?.data
        if (result.resultCode != RESULT_OK || pending == null || uri == null) {
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { it.write(pending.bytes) }
                        ?: throw IllegalStateException("Tidak dapat membuka file.")
                }.isSuccess
            }
            toast(if (ok) "File berhasil disimpan." else "Gagal menyimpan file.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNaskahBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEdgeToEdge(binding.root)
        applyNaskahBars()

        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        setupWebView()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val web = binding.naskahWebView
                if (web.canGoBack()) {
                    web.goBack()
                    return
                }
                if (backCheckInFlight) return
                backCheckInFlight = true
                web.evaluateJavascript(CLOSE_OVERLAY_JS) { result ->
                    backCheckInFlight = false
                    if (result != "true") {
                        isEnabled = false
                        finish()
                    }
                }
            }
        })
        binding.naskahWebView.loadUrl(ASSET_URL)
    }

    override fun onDestroy() {
        binding.naskahWebView.removeJavascriptInterface(BRIDGE_NAME)
        binding.naskahWebView.destroy()
        super.onDestroy()
    }

    private fun applyNaskahBars() {
        window.navigationBarColor = ContextCompat.getColor(this, R.color.naskah_bg)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val web = binding.naskahWebView
        web.setBackgroundColor(ContextCompat.getColor(this, R.color.naskah_bg))
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = false
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = "$userAgentString MagicNote/${BuildConfig.VERSION_NAME}"
        }
        web.addJavascriptInterface(NativeBridge(), BRIDGE_NAME)
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean = openExternal(request.url)

            override fun onPageFinished(view: WebView, url: String) {
                sessionSynced = false
                syncNativeSession()
                injectNativeDefaultKey()
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                fileChooserCallback?.onReceiveValue(null)
                fileChooserCallback = filePathCallback
                return try {
                    val intent = fileChooserParams.createIntent()
                    intent.addCategory(Intent.CATEGORY_OPENABLE)
                    fileChooserLauncher.launch(intent)
                    true
                } catch (error: Exception) {
                    fileChooserCallback = null
                    false
                }
            }

            override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                Log.d("MagicNaskah", "${message.message()} (${message.lineNumber()})")
                return true
            }
        }
        web.setDownloadListener { url, _, _, _, _ ->
            if (url.startsWith("data:")) {
                saveDataUrl("MagicNote-${stamp()}", url)
            } else if (url.startsWith("http://") || url.startsWith("https://")) {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    .onFailure { toast("Tidak dapat membuka tautan unduhan.") }
            }
        }
    }

    private fun openExternal(uri: Uri): Boolean {
        if (uri.host == ASSET_HOST) return false
        return try {
            when (uri.scheme?.lowercase()) {
                "http", "https", "mailto", "tel", "whatsapp" -> {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                }
                else -> false
            }
        } catch (error: ActivityNotFoundException) {
            false
        }
    }

    private fun syncNativeSession(attempt: Int = 0) {
        if (sessionSynced) return
        val user = AuthManager.currentUser()
        if (user == null) {
            syncNativeSignedOut(attempt)
            return
        }
        val web = binding.naskahWebView
        web.evaluateJavascript(READY_STATE_JS) { state ->
            val parts = state?.trim('"')?.split('|', limit = 2).orEmpty()
            val ready = parts.getOrNull(0) == "1"
            val sameUser = parts.getOrNull(1) == user.uid
            if (ready && sameUser) {
                sessionSynced = true
            } else if (ready) {
                applyNativeGoogleSession(user)
            } else if (attempt < 40) {
                web.postDelayed({ syncNativeSession(attempt + 1) }, 250)
            }
        }
    }

    private fun applyNativeGoogleSession(user: FirebaseUser) {
        lifecycleScope.launch {
            val token = AuthManager.cachedGoogleIdToken(user.email)
                ?: AuthManager.silentGoogleIdToken(this@NaskahActivity)
            val tokenEmail = token?.let(::googleTokenEmail)
            if (token.isNullOrBlank() || tokenEmail.isNullOrBlank() ||
                !tokenEmail.equals(user.email, ignoreCase = true)
            ) {
                sessionSynced = true
                return@launch
            }
            binding.naskahWebView.evaluateJavascript(
                "window.onAltoGoogleSignIn(${JSONObject.quote(token)}, {silent:true})",
                null
            )
            sessionSynced = true
        }
    }

    private fun syncNativeSignedOut(attempt: Int = 0) {
        if (sessionSynced) return
        val web = binding.naskahWebView
        web.evaluateJavascript(SIGNED_OUT_READY_JS) { state ->
            if (state?.trim('"') == "1") {
                web.evaluateJavascript("window.onAltoNativeSignedOut()", null)
                sessionSynced = true
            } else if (attempt < 40) {
                web.postDelayed({ syncNativeSignedOut(attempt + 1) }, 250)
            }
        }
    }

    private fun googleTokenEmail(token: String): String? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return@runCatching null
        val decoded = Base64.decode(
            payload,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        JSONObject(String(decoded, Charsets.UTF_8)).optString("email").ifBlank { null }
    }.getOrNull()

    private fun injectNativeDefaultKey() {
        if (AuthManager.currentUser() == null) return
        lifecycleScope.launch {
            val key = withContext(Dispatchers.IO) {
                AdminStore.defaultGeminiKey().ifBlank {
                    runCatching {
                        AdminStore.loadAlto().keys
                            .firstOrNull { it.active && it.key.isNotBlank() }
                            ?.key
                    }.getOrNull().orEmpty()
                }
            }
            if (key.isNotBlank()) {
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                    .putString(PREF_DEFAULT_SCRIPT_KEY, key)
                    .apply()
                binding.naskahWebView.evaluateJavascript(
                    "try{window.__magicnoteNativeDefaultKey=${JSONObject.quote(key)};defaultScriptApiKey=${JSONObject.quote(key)};if(typeof updateAltoStatus==='function')updateAltoStatus();}catch(e){}",
                    null
                )
            }
        }
    }

    private fun launchNativeSignIn() {
        if (authBusy) return
        authBusy = true
        lifecycleScope.launch {
            try {
                val result = AuthManager.signInWithGoogle(this@NaskahActivity)
                binding.naskahWebView.evaluateJavascript(
                    "window.onAltoGoogleSignIn(${JSONObject.quote(result.idToken)})",
                    null
                )
                sessionSynced = true
            } catch (error: Exception) {
                binding.naskahWebView.evaluateJavascript(
                    "window.onAltoGoogleSignInError(${JSONObject.quote(AuthManager.message(error))})",
                    null
                )
            } finally {
                authBusy = false
            }
        }
    }

    private fun saveDataUrl(fileName: String, dataUrl: String) {
        val comma = dataUrl.indexOf(',')
        if (!dataUrl.startsWith("data:") || comma <= 5) {
            toast("Berkas tidak valid.")
            return
        }
        val meta = dataUrl.substring(5, comma)
        val payload = dataUrl.substring(comma + 1)
        val mime = meta.substringBefore(';').ifBlank { "application/octet-stream" }
        val bytes = runCatching {
            if (meta.contains(";base64", ignoreCase = true)) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
            }
        }.getOrNull()
        if (bytes == null) {
            toast("Berkas tidak valid.")
            return
        }
        saveFile(fileName, mime, bytes)
    }

    private fun saveFile(fileName: String, mimeType: String, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                            put(MediaStore.Downloads.MIME_TYPE, mimeType)
                            put(
                                MediaStore.Downloads.RELATIVE_PATH,
                                "${Environment.DIRECTORY_DOWNLOADS}/MagicNote"
                            )
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }
                        val resolver = contentResolver
                        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: throw IllegalStateException("Tidak dapat membuat file.")
                        resolver.openOutputStream(uri)?.use { it.write(bytes) }
                            ?: throw IllegalStateException("Tidak dapat menulis file.")
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    }.isSuccess
                }
                toast(if (ok) "File berhasil diunduh." else "Gagal mengunduh file.")
            }
            return
        }
        runOnUiThread {
            pendingDownload = PendingDownload(bytes)
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = mimeType
                putExtra(Intent.EXTRA_TITLE, fileName)
            }
            runCatching { createFileLauncher.launch(intent) }
                .onFailure {
                    pendingDownload = null
                    toast("Gagal membuka penyimpanan.")
                }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val manager = getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun openNotificationSettings() {
        runOnUiThread {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$packageName"))
            }
            runCatching { startActivity(intent) }
        }
    }

    private fun notificationsEnabled(): Boolean =
        NotificationManagerCompat.from(this).areNotificationsEnabled()

    private fun playNotificationSound() {
        runOnUiThread {
            runCatching {
                RingtoneManager.getRingtone(
                    this,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                )?.play()
            }
        }
    }

    private fun openPlayStore() {
        runOnUiThread {
            val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            try {
                startActivity(market)
            } catch (error: ActivityNotFoundException) {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                    )
                )
            }
        }
    }

    private fun openWhatsApp(url: String) {
        if (url.isBlank()) return
        runOnUiThread {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            runCatching { startActivity(intent) }
                .onFailure { toast("WhatsApp tidak tersedia.") }
        }
    }

    private fun ensureGenerationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(GENERATION_CHANNEL) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                GENERATION_CHANNEL,
                "MagicNaskah",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progres pembuatan naskah dan visual MagicNaskah"
            }
        )
    }

    @SuppressLint("MissingPermission")
    private fun showGenerationNotification(text: String, ongoing: Boolean) {
        if (!notificationsEnabled()) return
        ensureGenerationChannel()
        val intent = Intent(this, NaskahActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, GENERATION_CHANNEL)
            .setSmallIcon(R.drawable.ic_naskah)
            .setContentTitle("MagicNaskah")
            .setContentText(text.take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(500)))
            .setContentIntent(pending)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        runCatching {
            NotificationManagerCompat.from(this).notify(GENERATION_NOTIFICATION_ID, notification)
        }
    }

    private fun cancelGenerationNotification() {
        NotificationManagerCompat.from(this).cancel(GENERATION_NOTIFICATION_ID)
    }

    private fun toast(message: String) {
        runOnUiThread { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
    }

    private fun stamp(): String =
        java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.getDefault())
            .format(java.util.Date())

    private inner class NativeBridge {
        @JavascriptInterface
        fun signInWithGoogle() {
            runOnUiThread { launchNativeSignIn() }
        }

        @JavascriptInterface
        fun signOutGoogle() {
            runOnUiThread { AuthManager.signOut() }
        }

        @JavascriptInterface
        fun isNetworkAvailable(): Boolean = this@NaskahActivity.isNetworkAvailable()

        @JavascriptInterface
        fun getDefaultScriptApiKey(): String =
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString(PREF_DEFAULT_SCRIPT_KEY, "")
                .orEmpty()

        @JavascriptInterface
        fun copyText(text: String) {
            runOnUiThread {
                val clipboard = getSystemService(ClipboardManager::class.java) ?: return@runOnUiThread
                clipboard.setPrimaryClip(ClipData.newPlainText("MagicNaskah", text))
            }
        }

        @JavascriptInterface
        fun downloadText(fileName: String, text: String) {
            saveFile(
                fileName.ifBlank { "MagicNaskah.txt" },
                "text/plain",
                text.toByteArray(Charsets.UTF_8)
            )
        }

        @JavascriptInterface
        fun downloadDataUrl(fileName: String, dataUrl: String) {
            saveDataUrl(fileName.ifBlank { "MagicNaskah" }, dataUrl)
        }

        @JavascriptInterface
        fun openPlayStore() = this@NaskahActivity.openPlayStore()

        @JavascriptInterface
        fun openWhatsApp(url: String) = this@NaskahActivity.openWhatsApp(url)

        @JavascriptInterface
        fun playNotificationSound() = this@NaskahActivity.playNotificationSound()

        @JavascriptInterface
        fun requestOrOpenNotificationSettings() {
            runOnUiThread {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@NaskahActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4102)
                } else {
                    openNotificationSettings()
                }
            }
        }

        @JavascriptInterface
        fun openNotificationSettings() = this@NaskahActivity.openNotificationSettings()

        @JavascriptInterface
        fun getNotificationPermissionStatus(): String =
            if (notificationsEnabled()) "granted" else "denied"

        @JavascriptInterface
        fun showRewardedAd(requestId: String) {
            binding.naskahWebView.post {
                binding.naskahWebView.evaluateJavascript(
                    "window.onAltoRewardAdResult(${JSONObject.quote(requestId)}, 'unavailable')",
                    null
                )
            }
        }

        @JavascriptInterface
        fun startBackgroundGeneration(text: String) {
            showGenerationNotification(text.ifBlank { "Membuat naskah..." }, true)
        }

        @JavascriptInterface
        fun updateBackgroundGeneration(text: String) {
            showGenerationNotification(text.ifBlank { "Memproses..." }, true)
        }

        @JavascriptInterface
        fun finishBackgroundGeneration(success: Boolean, message: String) {
            if (success) {
                showGenerationNotification(message.ifBlank { "Selesai." }, false)
            } else {
                cancelGenerationNotification()
            }
        }

        @JavascriptInterface
        fun stopBackgroundGeneration() {
            cancelGenerationNotification()
        }
    }

    private data class PendingDownload(val bytes: ByteArray)

    companion object {
        private const val ASSET_URL =
            "https://appassets.androidplatform.net/assets/MagicNaskah.html"
        private const val ASSET_HOST = "appassets.androidplatform.net"
        private const val BRIDGE_NAME = "AltoNative"
        private const val PREFS_NAME = "magicnote"
        private const val PREF_DEFAULT_SCRIPT_KEY = "naskah_default_gemini_key"
        private const val GENERATION_CHANNEL = "magicnaskah_generation"
        private const val GENERATION_NOTIFICATION_ID = 4101
        private const val READY_STATE_JS =
            "(function(){try{var u=window.cloudStorageBridge&&window.cloudStorageBridge.getCurrentUser&&window.cloudStorageBridge.getCurrentUser();return (typeof window.onAltoGoogleSignIn==='function')?('1|'+(u&&!u.isAnonymous?u.uid:'')):'0|';}catch(e){return '0|';}})()"
        private const val SIGNED_OUT_READY_JS =
            "(function(){try{return (typeof window.onAltoNativeSignedOut==='function')?'1':'0';}catch(e){return '0';}})()"
        private const val CLOSE_OVERLAY_JS = """
            (function () {
              const visible = id => {
                const el = document.getElementById(id);
                return !!el && getComputedStyle(el).display !== 'none';
              };
              if (visible('magicConfirmModal')) { window.closeMagicConfirm?.(false); return true; }
              if (visible('promoPopup')) { window.closePromoPopup?.(); return true; }
              if (visible('profileModal')) { window.closeProfileModal?.(); return true; }
              if (visible('historyModal')) { window.toggleHistoryModal?.(false); return true; }
              if (visible('apiKeyModal')) { window.toggleApiKeyModal?.(false); return true; }
              if (visible('appInfoModal')) { window.toggleAppInfoModal?.(false); return true; }
              if (visible('adminApiKeyModal')) { window.toggleAdminApiKeyModal?.(false); return true; }
              if (visible('adminDetailModal')) { window.toggleAdminDetail?.(false); return true; }
              if (visible('adminPanel')) { window.closeAdminPanel?.(); return true; }
              if (visible('altoChatPanel')) { window.toggleAltoChat?.(false); return true; }
              return false;
            })()
        """

        fun intent(context: Context): Intent = Intent(context, NaskahActivity::class.java)
    }
}
