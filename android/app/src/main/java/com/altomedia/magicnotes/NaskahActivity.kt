package com.altomedia.magicnotes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.databinding.ActivityNaskahBinding
import com.altomedia.magicnotes.util.AccountDisabledException
import com.altomedia.magicnotes.util.AltoAssistant
import com.altomedia.magicnotes.util.AltoException
import com.altomedia.magicnotes.util.AuthManager
import com.altomedia.magicnotes.util.CloudStore
import com.altomedia.magicnotes.util.RichText
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.google.android.gms.common.SignInButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NaskahActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNaskahBinding
    private lateinit var database: NoteDatabase
    private var lastScript = ""
    private var pendingDownload = ""
    private var pendingSignInAction: (() -> Unit)? = null
    private var authBusy = false
    private var signInDialogShowing = false

    private val durationLabels = arrayOf("3 menit", "5 menit", "10 menit", "15 menit", "30 menit")
    private val durationValues = intArrayOf(3, 5, 10, 15, 30)
    private val genres = arrayOf(
        "Drama",
        "Drama Keluarga",
        "Aksi",
        "Komedi",
        "Romansa",
        "Horor",
        "Thriller",
        "Sci-Fi",
        "Fantasi",
        "Animasi",
        "Dokumenter"
    )
    private val styles = arrayOf(
        "Live Action Cinematic",
        "Realistis",
        "Film Noir",
        "Vintage Film",
        "Animasi 3D",
        "Anime",
        "Fantasi Epik",
        "Dokumenter"
    )

    private val createDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        if (pendingDownload.isBlank()) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(pendingDownload)
            } ?: throw IllegalStateException("Tidak dapat membuka file.")
            toast(getString(R.string.naskah_downloaded))
        } catch (error: Exception) {
            toast(getString(R.string.naskah_download_failed))
        } finally {
            pendingDownload = ""
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNaskahBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEdgeToEdge(binding.root)
        database = NoteDatabase(this)

        setupSpinners()
        binding.naskahBack.setOnClickListener { finish() }
        binding.naskahGenerate.setOnClickListener { generateNaskah() }
        binding.naskahCopy.setOnClickListener { copyScript() }
        binding.naskahSave.setOnClickListener { saveAsNote() }
        binding.naskahDownload.setOnClickListener { downloadScript() }
        updateAuthStatus()
    }

    override fun onResume() {
        super.onResume()
        updateAuthStatus()
    }

    override fun onDestroy() {
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }

    private fun setupSpinners() {
        bindSpinner(binding.naskahDuration, durationLabels, 1)
        bindSpinner(binding.naskahGenre, genres, 0)
        bindSpinner(binding.naskahStyle, styles, 0)
    }

    private fun bindSpinner(spinner: Spinner, values: Array<String>, defaultIndex: Int) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, values)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(defaultIndex)
    }

    private fun updateAuthStatus() {
        val user = CloudStore.user()
        binding.naskahAuthStatus.text = if (user == null) {
            getString(R.string.naskah_login_hint)
        } else {
            getString(
                R.string.naskah_signed_in,
                user.email ?: user.displayName ?: user.uid
            )
        }
    }

    private fun generateNaskah() {
        val idea = binding.naskahIdea.text?.toString()?.trim().orEmpty()
        if (idea.isBlank()) {
            toast(getString(R.string.naskah_empty))
            binding.naskahIdea.requestFocus()
            return
        }
        val duration = durationValues[binding.naskahDuration.selectedItemPosition.coerceIn(0, durationValues.lastIndex)]
        val genre = binding.naskahGenre.selectedItem?.toString().orEmpty()
        val style = binding.naskahStyle.selectedItem?.toString().orEmpty()
        requireSignIn { runGeneration(idea, duration, genre, style) }
    }

    private fun requireSignIn(action: () -> Unit) {
        if (CloudStore.user() != null) {
            action()
            return
        }
        if (authBusy || signInDialogShowing) return
        pendingSignInAction = action
        showSignInDialog()
    }

    private fun showSignInDialog() {
        if (signInDialogShowing) return
        signInDialogShowing = true
        val view = layoutInflater.inflate(R.layout.dialog_google_sign_in, null)
        val dialog = MaterialAlertDialogBuilder(this)
            .setView(view)
            .setNegativeButton(R.string.cancel) { _, _ -> pendingSignInAction = null }
            .setOnCancelListener { pendingSignInAction = null }
            .create()
        dialog.setOnDismissListener { signInDialogShowing = false }
        view.findViewById<SignInButton>(R.id.googleSignInButton).apply {
            setSize(SignInButton.SIZE_STANDARD)
            setColorScheme(SignInButton.COLOR_LIGHT)
            setOnClickListener {
                dialog.dismiss()
                signInGoogle()
            }
        }
        dialog.show()
    }

    private fun signInGoogle() {
        if (authBusy) return
        authBusy = true
        lifecycleScope.launch {
            try {
                AuthManager.signIn(this@NaskahActivity)
                withContext(Dispatchers.IO) { CloudStore.ensureProfile(database) }
                updateAuthStatus()
                val action = pendingSignInAction
                pendingSignInAction = null
                action?.invoke()
            } catch (error: AccountDisabledException) {
                pendingSignInAction = null
                AuthManager.signOut()
                toast(getString(R.string.cloud_account_disabled))
            } catch (error: Exception) {
                pendingSignInAction = null
                toast(AuthManager.message(error))
            } finally {
                authBusy = false
            }
        }
    }

    private fun runGeneration(idea: String, duration: Int, genre: String, style: String) {
        hideKeyboard()
        binding.naskahGenerate.isEnabled = false
        binding.naskahProgress.isVisible = true
        binding.naskahResult.isVisible = false
        binding.naskahActions.isVisible = false
        binding.naskahStatus.text = getString(R.string.naskah_generating)

        lifecycleScope.launch {
            try {
                val script = withContext(Dispatchers.IO) {
                    CloudStore.ensureProfile(database)
                    AltoAssistant.generateNaskah(idea, duration, genre, style)
                }
                if (isFinishing || isDestroyed) return@launch
                if (script.isBlank()) throw AltoException("Naskah kosong. Coba lagi.")
                lastScript = script.trim()
                binding.naskahResult.text = lastScript
                binding.naskahResult.isVisible = true
                binding.naskahActions.isVisible = true
                binding.naskahStatus.text = getString(R.string.naskah_success)
            } catch (error: AccountDisabledException) {
                AuthManager.signOut()
                if (!isFinishing && !isDestroyed) {
                    updateAuthStatus()
                    binding.naskahStatus.text = getString(R.string.cloud_account_disabled)
                }
            } catch (error: Exception) {
                if (!isFinishing && !isDestroyed) {
                    val message = error.message ?: getString(R.string.update_failed)
                    binding.naskahStatus.text = getString(R.string.naskah_failed, message)
                    toast(getString(R.string.naskah_failed, message))
                }
            } finally {
                if (!isFinishing && !isDestroyed) {
                    binding.naskahProgress.isVisible = false
                    binding.naskahGenerate.isEnabled = true
                }
            }
        }
    }

    private fun copyScript() {
        if (lastScript.isBlank()) return
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.naskah_title), lastScript))
        toast(getString(R.string.naskah_copied))
    }

    private fun saveAsNote() {
        if (lastScript.isBlank()) return
        val now = System.currentTimeMillis()
        val title = extractTitle(lastScript).ifBlank {
            getString(R.string.naskah_default_title, stamp())
        }
        val note = Note(
            id = UUID.randomUUID().toString(),
            title = title,
            contentJson = RichText.encode(SpannableStringBuilder(lastScript)),
            plainText = lastScript,
            bgColor = "cream",
            bgPattern = "lines",
            font = "lora",
            pinned = false,
            createdAt = now,
            updatedAt = now,
            folder = "Naskah",
            tags = "naskah,film"
        )
        try {
            database.insert(note)
            toast(getString(R.string.naskah_saved))
        } catch (error: Exception) {
            toast(getString(R.string.save_failed))
        }
    }

    private fun downloadScript() {
        if (lastScript.isBlank()) return
        pendingDownload = lastScript
        createDocument.launch("MagicNaskah-${stamp()}.txt")
    }

    private fun extractTitle(script: String): String {
        val line = script.lineSequence()
            .firstOrNull { it.trim().startsWith("JUDUL:", ignoreCase = true) }
            ?: return ""
        return line.substringAfter(':').trim().trim('"', '“', '”').take(80)
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())

    private fun hideKeyboard() {
        val manager = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        manager.hideSoftInputFromWindow(binding.naskahIdea.windowToken, 0)
        binding.naskahIdea.clearFocus()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, NaskahActivity::class.java)
    }
}
