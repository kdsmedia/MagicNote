package com.altomedia.magicnotes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.TextWatcher
import android.util.Base64
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.databinding.ActivityNaskahBinding
import com.altomedia.magicnotes.util.AccountDisabledException
import com.altomedia.magicnotes.util.AltoException
import com.altomedia.magicnotes.util.AuthManager
import com.altomedia.magicnotes.util.CloudStore
import com.altomedia.magicnotes.util.NaskahEngine
import com.altomedia.magicnotes.util.NaskahPhoto
import com.altomedia.magicnotes.util.NaskahRequest
import com.altomedia.magicnotes.util.NaskahResult
import com.altomedia.magicnotes.util.NaskahScene
import com.altomedia.magicnotes.util.NaskahStyles
import com.altomedia.magicnotes.util.RichText
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.google.android.gms.common.SignInButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NaskahActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNaskahBinding
    private lateinit var database: NoteDatabase
    private var lastResult: NaskahResult? = null
    private var lastScript = ""
    private var pendingDownload = ""
    private var pendingSignInAction: (() -> Unit)? = null
    private var authBusy = false
    private var signInDialogShowing = false
    private var generationBusy = false

    private val durationLabels = arrayOf(
        "1 Menit — 1 Episode (6 Scene @ 10 detik)",
        "2 Menit — 2 Episode (12 Scene @ 10 detik)",
        "3 Menit — 3 Episode (18 Scene @ 10 detik)",
        "5 Menit — 5 Episode (30 Scene @ 10 detik)",
        "10 Menit — 10 Episode (60 Scene @ 10 detik)",
        "15 Menit — 5 Episode (90 Scene @ 10 detik)",
        "30 Menit — 6 Episode (180 Scene @ 10 detik)",
        "60 Menit / 1 Jam — 6 Episode (360 Scene)",
        "120 Menit / 2 Jam — 8 Episode (720 Scene)"
    )
    private val durationValues = intArrayOf(1, 2, 3, 5, 10, 15, 30, 60, 120)
    private val countries = arrayOf(
        "Indonesia",
        "Jepang",
        "Korea Selatan",
        "Amerika Serikat",
        "Inggris",
        "China",
        "Prancis",
        "Italia",
        "Timur Tengah",
        "Fantasi / Dunia Fiksi"
    )
    private val languageLabels = arrayOf(
        "Indonesia",
        "Jawa",
        "Inggris",
        "China (Mandarin)",
        "Jepang",
        "Korea",
        "Sunda",
        "Arab",
        "Prancis",
        "Spanyol",
        "Lainnya…"
    )
    private val languageValues = arrayOf(
        "Bahasa Indonesia",
        "Bahasa Jawa",
        "Bahasa Inggris (English)",
        "Bahasa China (Mandarin)",
        "Bahasa Jepang (Japanese)",
        "Bahasa Korea (Korean)",
        "Bahasa Sunda",
        "Bahasa Arab",
        "Bahasa Prancis",
        "Bahasa Spanyol",
        "OTHER"
    )
    private val aspectLabels = arrayOf(
        "16:9 (YouTube / Bioskop)",
        "9:16 (TikTok / Reels / Shorts)"
    )
    private val aspectValues = arrayOf("16:9", "9:16")
    private val genres = arrayOf(
        "Drama Keluarga & Emosional",
        "Petualangan & Misteri",
        "Romantis & Kehidupan",
        "Komedi Hangat",
        "Komedi Absurd",
        "Sejarah & Budaya",
        "Sci-Fi & Fantasi",
        "Dokumenter & Biografi"
    )

    private val castPhotos = mutableListOf<NaskahPhoto>()

    private val castPhotoPicker = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        val remaining = 3 - castPhotos.size
        if (remaining <= 0) {
            toast(getString(R.string.naskah_cast_photo_limit))
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            val encoded = withContext(Dispatchers.IO) {
                uris.take(remaining).mapNotNull { uri ->
                    runCatching { encodePhoto(uri) }.getOrNull()
                }
            }
            if (encoded.isEmpty()) {
                toast(getString(R.string.naskah_cast_photo_failed))
            } else {
                castPhotos += encoded
                renderCastPhotos()
                toast(getString(R.string.naskah_cast_photo_loaded, castPhotos.size))
            }
        }
    }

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
        applyNaskahBars()
        database = NoteDatabase(this)

        setupSpinners()
        setupIdeaInput()
        updateBlueprint()
        binding.naskahBack.setOnClickListener { finish() }
        binding.naskahGenerate.setOnClickListener { generateNaskah() }
        binding.naskahExample.setOnClickListener { fillExample() }
        binding.naskahHistory.setOnClickListener { showHistory() }
        binding.naskahPickCastPhotos.setOnClickListener { castPhotoPicker.launch("image/*") }
        binding.naskahCopy.setOnClickListener { copyScript() }
        binding.naskahSave.setOnClickListener { saveAsNote() }
        binding.naskahDownload.setOnClickListener { downloadScript() }
        renderCastPhotos()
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

    private fun applyNaskahBars() {
        window.navigationBarColor = ContextCompat.getColor(this, R.color.naskah_bg)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    private fun setupSpinners() {
        bindSpinner(binding.naskahDuration, durationLabels, 2)
        bindSpinner(binding.naskahCountry, countries, 0)
        bindSpinner(binding.naskahLanguage, languageLabels, 0)
        bindSpinner(binding.naskahAspect, aspectLabels, 0)
        bindSpinner(binding.naskahGenre, genres, 0)
        bindSpinner(
            binding.naskahStyle,
            NaskahStyles.all.map { it.label }.toTypedArray(),
            NaskahStyles.all.indexOfFirst { it.key == NaskahStyles.default.key }.coerceAtLeast(0)
        )
        updateStyleSelection()

        binding.naskahDuration.onItemSelectedListener = simpleItemSelectedListener {
            updateBlueprint()
        }
        binding.naskahStyle.onItemSelectedListener = simpleItemSelectedListener {
            updateStyleSelection()
        }
        binding.naskahLanguage.onItemSelectedListener = simpleItemSelectedListener {
            binding.naskahCustomLanguage.isVisible =
                binding.naskahLanguage.selectedItemPosition == languageLabels.lastIndex
        }
    }

    private fun bindSpinner(spinner: Spinner, values: Array<String>, defaultIndex: Int) {
        val adapter = ArrayAdapter(this, R.layout.item_naskah_spinner, values)
        adapter.setDropDownViewResource(R.layout.item_naskah_spinner_dropdown)
        spinner.adapter = adapter
        spinner.setSelection(defaultIndex)
    }

    private fun simpleItemSelectedListener(action: () -> Unit) =
        object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: android.view.View?,
                position: Int,
                id: Long
            ) {
                action()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

    private fun updateStyleSelection() {
        val index = binding.naskahStyle.selectedItemPosition.coerceAtLeast(0)
        val style = NaskahStyles.all.getOrElse(index) { NaskahStyles.default }
        binding.naskahStyleDescription.text = style.description
        val adapter = ArrayAdapter(
            this,
            R.layout.item_naskah_spinner,
            style.cinematography
        )
        adapter.setDropDownViewResource(R.layout.item_naskah_spinner_dropdown)
        binding.naskahCinematography.adapter = adapter
        binding.naskahCinematography.setSelection(0)
    }

    private fun updateBlueprint() {
        val index = binding.naskahDuration.selectedItemPosition.coerceIn(0, durationValues.lastIndex)
        val blueprint = NaskahEngine.blueprint(durationValues[index])
        binding.naskahBlueprint.text = getString(
            R.string.naskah_blueprint_format,
            blueprint.totalMinutes,
            blueprint.totalScenes,
            blueprint.episodesCount,
            blueprint.scenesPerEpisode
        )
    }

    private fun setupIdeaInput() {
        binding.naskahIdea.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val length = s?.length ?: 0
                binding.naskahCharCount.text = if (length == 0) {
                    getString(R.string.naskah_char_count_empty)
                } else {
                    getString(R.string.naskah_char_count, length)
                }
            }
        })
    }

    private fun fillExample() {
        binding.naskahIdea.setText(getString(R.string.naskah_example_story))
        binding.naskahIdea.setSelection(binding.naskahIdea.text?.length ?: 0)
    }

    private fun showHistory() {
        val notes = try {
            database.getSummaries(
                query = "",
                folder = "Naskah",
                sort = NoteDatabase.SORT_UPDATED_DESC
            ).take(30)
        } catch (error: Exception) {
            emptyList()
        }
        if (notes.isEmpty()) {
            toast(getString(R.string.naskah_history_empty))
            return
        }
        val labels = notes.map {
            it.title.ifBlank { getString(R.string.naskah_title) }
        }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.naskah_history_title)
            .setItems(labels) { _, index ->
                val note = notes.getOrNull(index) ?: return@setItems
                startActivity(
                    Intent(this, EditorActivity::class.java)
                        .putExtra(EditorActivity.EXTRA_NOTE_ID, note.id)
                )
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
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
        if (generationBusy) return
        val idea = binding.naskahIdea.text?.toString()?.trim().orEmpty()
        if (idea.isBlank()) {
            toast(getString(R.string.naskah_empty))
            binding.naskahIdea.requestFocus()
            return
        }
        val duration = durationValues[
            binding.naskahDuration.selectedItemPosition.coerceIn(0, durationValues.lastIndex)
        ]
        val request = NaskahRequest(
            idea = idea,
            durationMinutes = duration,
            country = selected(binding.naskahCountry, countries),
            dialogueLanguage = dialogueLanguage(),
            aspectRatio = aspectValues[
                binding.naskahAspect.selectedItemPosition.coerceIn(0, aspectValues.lastIndex)
            ],
            genre = selected(binding.naskahGenre, genres),
            characterStyle = selectedStyle().key,
            cinematography = binding.naskahCinematography.selectedItem?.toString().orEmpty()
                .ifBlank { selectedStyle().cinematography.first() },
            castNames = parseCastNames(),
            castPhotos = castPhotos.toList()
        )
        requireSignIn {
            val blueprint = NaskahEngine.blueprint(duration)
            val batches = ceil(blueprint.totalScenes / 6.0).toInt()
            if (blueprint.totalScenes > 90) {
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.naskah_title)
                    .setMessage(getString(R.string.naskah_long_warning, blueprint.totalScenes, batches))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.naskah_generate) { _, _ ->
                        runGeneration(request)
                    }
                    .show()
            } else {
                runGeneration(request)
            }
        }
    }

    private fun selected(spinner: Spinner, values: Array<String>): String =
        values[spinner.selectedItemPosition.coerceIn(0, values.lastIndex)]

    private fun dialogueLanguage(): String {
        val selectedLanguage = selected(binding.naskahLanguage, languageValues)
        if (selectedLanguage != "OTHER") return selectedLanguage
        return binding.naskahCustomLanguage.text?.toString()?.trim()
            ?.takeIf { it.isNotBlank() } ?: "Bahasa Indonesia"
    }

    private fun selectedStyle() = NaskahStyles.all.getOrElse(
        binding.naskahStyle.selectedItemPosition.coerceAtLeast(0)
    ) { NaskahStyles.default }

    private fun parseCastNames(): List<String> =
        binding.naskahCastNames.text?.toString().orEmpty()
            .split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(8)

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

    private fun runGeneration(request: NaskahRequest) {
        if (generationBusy) return
        hideKeyboard()
        generationBusy = true
        binding.naskahGenerate.isEnabled = false
        binding.naskahProgress.isVisible = true
        binding.naskahProgress.progress = 0
        binding.naskahProjectTitle.isVisible = false
        binding.naskahLogline.isVisible = false
        binding.naskahSynopsis.isVisible = false
        binding.naskahEpisodeFilter.isVisible = false
        binding.naskahSceneList.isVisible = false
        binding.naskahSceneList.removeAllViews()
        binding.naskahActions.isVisible = false
        binding.naskahResult.isVisible = false
        binding.naskahStatus.text = getString(R.string.naskah_generating)

        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    CloudStore.ensureProfile(database)
                    NaskahEngine.generate(request) { stage, percent ->
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                binding.naskahStatus.text = stage
                                binding.naskahProgress.progress = percent
                            }
                        }
                    }
                }
                if (isFinishing || isDestroyed) return@launch
                lastResult = result
                lastScript = result.scriptText().trim()
                renderResult(result)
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
                    generationBusy = false
                    binding.naskahProgress.isVisible = false
                    binding.naskahGenerate.isEnabled = true
                }
            }
        }
    }

    private fun renderResult(result: NaskahResult) {
        binding.naskahProjectTitle.text = result.bible.title
        binding.naskahProjectTitle.isVisible = true
        binding.naskahLogline.text = result.bible.logline
        binding.naskahLogline.isVisible = result.bible.logline.isNotBlank()
        binding.naskahSynopsis.text = result.bible.synopsis
        binding.naskahSynopsis.isVisible = result.bible.synopsis.isNotBlank()
        binding.naskahResult.text = lastScript
        binding.naskahResult.isVisible = lastScript.isNotBlank()
        binding.naskahActions.isVisible = true
        setupEpisodeFilter(result)
    }

    private fun setupEpisodeFilter(result: NaskahResult) {
        val labels = mutableListOf(getString(R.string.naskah_episode_all, result.scenes.size))
        result.bible.episodeOutlines.sortedBy { it.number }.forEach { episode ->
            labels += getString(R.string.naskah_episode_item, episode.number, episode.title)
        }
        val adapter = ArrayAdapter(this, R.layout.item_naskah_spinner, labels)
        adapter.setDropDownViewResource(R.layout.item_naskah_spinner_dropdown)
        binding.naskahEpisodeFilter.adapter = adapter
        binding.naskahEpisodeFilter.isVisible = true
        binding.naskahEpisodeFilter.onItemSelectedListener = object :
            AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: android.view.View?,
                position: Int,
                id: Long
            ) {
                val episodeNumber = if (position <= 0) 0 else {
                    result.bible.episodeOutlines.sortedBy { it.number }
                        .getOrNull(position - 1)?.number ?: 0
                }
                renderScenes(result, episodeNumber)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        binding.naskahEpisodeFilter.setSelection(0)
        renderScenes(result, 0)
    }

    private fun renderScenes(result: NaskahResult, episodeNumber: Int) {
        binding.naskahSceneList.removeAllViews()
        val scenes = if (episodeNumber <= 0) {
            result.scenes
        } else {
            result.scenes.filter { it.episodeNumber == episodeNumber }
        }
        val limit = 60
        scenes.take(limit).forEach { scene ->
            binding.naskahSceneList.addView(buildSceneCard(scene))
        }
        if (scenes.size > limit) {
            val note = TextView(this).apply {
                text = getString(R.string.naskah_scene_limit, limit, scenes.size)
                setTextColor(ContextCompat.getColor(context, R.color.naskah_muted))
                textSize = 11f
                setPadding(4, 4, 4, 12)
            }
            binding.naskahSceneList.addView(note)
        }
        binding.naskahSceneList.isVisible = scenes.isNotEmpty()
    }

    private fun buildSceneCard(scene: NaskahScene) = layoutInflater
        .inflate(R.layout.item_naskah_scene, binding.naskahSceneList, false)
        .apply {
            findViewById<TextView>(R.id.sceneNumber).text = getString(
                R.string.naskah_scene_header,
                scene.sceneNumber,
                scene.episodeNumber,
                scene.durationSeconds
            )
            findViewById<TextView>(R.id.sceneMeta).text = getString(
                R.string.naskah_scene_meta,
                "INT./EXT. ${scene.locationName}",
                scene.timeOfDay,
                scene.cameraShot
            )
            findViewById<TextView>(R.id.sceneCharacters).text = getString(
                R.string.naskah_scene_characters,
                scene.charactersPresent.joinToString(", ")
            )
            findViewById<TextView>(R.id.sceneAction).text = scene.actionDescription
            findViewById<TextView>(R.id.sceneDialogue).apply {
                text = scene.dialog
                isVisible = scene.dialog.isNotBlank()
            }
            findViewById<TextView>(R.id.sceneBeat).text = getString(
                R.string.naskah_scene_beat,
                scene.storyBeatId,
                scene.plotPurpose
            )
            findViewById<TextView>(R.id.sceneContinuity).text = getString(
                R.string.naskah_scene_continuity,
                scene.outfitState,
                scene.propLock,
                scene.locationLock,
                scene.continuityNote
            )
            findViewById<com.google.android.material.button.MaterialButton>(R.id.sceneCopyText)
                .setOnClickListener {
                    copyText(sceneText(scene), getString(R.string.naskah_scene_copied))
                }
            findViewById<com.google.android.material.button.MaterialButton>(R.id.sceneCopyPrompt)
                .setOnClickListener {
                    copyText(scene.videoPrompt, getString(R.string.naskah_visual_prompt_copied))
                }
        }

    private fun encodePhoto(uri: Uri): NaskahPhoto? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        val maxDimension = 640f
        val scale = maxDimension / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, output)
        if (scaled !== bitmap) bitmap.recycle()
        scaled.recycle()
        return NaskahPhoto(
            mimeType = "image/jpeg",
            base64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        )
    }

    private fun renderCastPhotos() {
        binding.naskahCastPhotoList.removeAllViews()
        val size = (64 * resources.displayMetrics.density).toInt()
        castPhotos.forEachIndexed { index, photo ->
            val bytes = Base64.decode(photo.base64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            val image = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginEnd = (8 * resources.displayMetrics.density).toInt()
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(bitmap)
                contentDescription = getString(R.string.naskah_cast_photo_label)
                setOnClickListener {
                    castPhotos.removeAt(index)
                    renderCastPhotos()
                }
            }
            binding.naskahCastPhotoList.addView(image)
        }
        binding.naskahCastPhotoHint.text = if (castPhotos.isEmpty()) {
            getString(R.string.naskah_cast_photo_empty)
        } else {
            getString(R.string.naskah_cast_photo_loaded, castPhotos.size)
        }
    }

    private fun sceneText(scene: NaskahScene): String = buildString {
        appendLine(
            "SCENE ${String.format(Locale.ROOT, "%03d", scene.sceneNumber)} — " +
                "INT./EXT. ${scene.locationName} — ${scene.timeOfDay}"
        )
        appendLine(scene.actionDescription)
        if (scene.dialogueLines.isEmpty()) {
            appendLine("[Tanpa dialog, fokus ekspresi & suasana]")
        } else {
            scene.dialogueLines.forEach { line ->
                appendLine()
                appendLine(line.speaker)
                val direction = listOf(line.expression, line.bodyLanguage)
                    .filter { it.isNotBlank() }
                    .joinToString(" / ")
                if (direction.isNotBlank()) appendLine("($direction)")
                appendLine("\"${line.line}\"")
            }
        }
        appendLine()
        appendLine("KOSTUM: ${scene.outfitState}")
        appendLine("PROPERTI: ${scene.propLock}")
        appendLine("LOKASI: ${scene.locationLock}")
        appendLine("BEAT: ${scene.storyBeatId} — ${scene.plotPurpose}")
        appendLine("KONTINUITAS: ${scene.continuityNote}")
    }

    private fun copyScript() {
        if (lastScript.isBlank()) return
        copyText(lastScript, getString(R.string.naskah_copied))
    }

    private fun copyText(text: String, message: String) {
        if (text.isBlank()) return
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.naskah_title), text))
        toast(message)
    }

    private fun saveAsNote() {
        if (lastScript.isBlank()) return
        val now = System.currentTimeMillis()
        val result = lastResult
        val title = result?.bible?.title?.takeIf { it.isNotBlank() }
            ?: getString(R.string.naskah_default_title, stamp())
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
