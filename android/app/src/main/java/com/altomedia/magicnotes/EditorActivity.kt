package com.altomedia.magicnotes

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.databinding.ActivityEditorBinding
import com.altomedia.magicnotes.databinding.DialogFindReplaceBinding
import com.altomedia.magicnotes.databinding.DialogLinkBinding
import com.altomedia.magicnotes.util.AccountDisabledException
import com.altomedia.magicnotes.util.AltoAssistant
import com.altomedia.magicnotes.util.AltoException
import com.altomedia.magicnotes.util.AltoMode
import com.altomedia.magicnotes.util.AuthManager
import com.altomedia.magicnotes.util.CloudStore
import com.altomedia.magicnotes.util.EditorLinkMovementMethod
import com.altomedia.magicnotes.util.NoteFonts
import com.altomedia.magicnotes.util.NoteImageExporter
import com.altomedia.magicnotes.util.NoteStats
import com.altomedia.magicnotes.util.Papers
import com.altomedia.magicnotes.util.Reminders
import com.altomedia.magicnotes.util.RichText
import com.altomedia.magicnotes.util.SearchHighlightSpan
import com.altomedia.magicnotes.util.TagUtils
import com.altomedia.magicnotes.util.TextSearch
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.altomedia.magicnotes.widget.MagicNoteWidgetProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.ByteArrayOutputStream
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditorActivity : AppCompatActivity() {
    private lateinit var binding: ActivityEditorBinding
    private lateinit var database: NoteDatabase
    private lateinit var note: Note
    private var noteOwnerUid = ""

    private var suppressWatcher = false
    private var noteDeleted = false
    private var dirty = false
    private var focusMode = false
    private var pendingExportBytes: ByteArray? = null
    private var pendingImageSelectionStart = 0
    private var pendingImageSelectionEnd = 0
    private var pendingReminderTime: Long? = null

    private val saveHandler = Handler(Looper.getMainLooper())
    private val saveRunnable = Runnable { saveNote() }

    private val textExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> finishExport(uri, R.string.export_success_txt) }

    private val markdownExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri -> finishExport(uri, R.string.export_success_markdown) }

    private val htmlExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri -> finishExport(uri, R.string.export_success_html) }

    private val pdfExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> finishExport(uri, R.string.export_success_pdf) }

    private val imageExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri -> finishExport(uri, R.string.export_success_png) }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val at = pendingReminderTime
        pendingReminderTime = null
        if (at != null) {
            if (!granted) toast(getString(R.string.reminder_permission))
            applyReminder(at)
        }
    }

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val text = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (text.isNullOrBlank()) toast(getString(R.string.voice_empty))
            else insertTextAtCursor(text)
        }
    }

    private val ocrLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) runOcr(uri)
    }

    private val wordExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/msword")
    ) { uri -> finishExport(uri, R.string.export_success_word) }

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val start = pendingImageSelectionStart.coerceIn(0, binding.editor.text.length)
            val end = pendingImageSelectionEnd.coerceIn(start, binding.editor.text.length)
            binding.editor.setSelection(start, end)
            if (!RichText.insertImage(this, binding.editor, uri, start, end)) {
                toast(getString(R.string.image_failed))
            } else {
                scheduleSave()
            }
        } catch (error: Exception) {
            toast(getString(R.string.image_failed))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEdgeToEdge(binding.root)

        database = NoteDatabase(this)
        val id = intent.getStringExtra(EXTRA_NOTE_ID)
        if (id == null) {
            finish()
            return
        }
        note = database.getById(id) ?: run {
            finish()
            return
        }
        noteOwnerUid = database.currentOwner()

        setupToolbar()
        loadNote()
        setupBackHandling()
        savedInstanceState?.let { state ->
            pendingImageSelectionStart = state.getInt(STATE_PENDING_IMAGE_START, 0)
            pendingImageSelectionEnd = state.getInt(STATE_PENDING_IMAGE_END, pendingImageSelectionStart)
            val selection = state.getInt(STATE_EDITOR_SELECTION, -1)
            if (selection >= 0) {
                binding.editor.setSelection(selection.coerceIn(0, binding.editor.text.length))
            }
            val scroll = state.getInt(STATE_EDITOR_SCROLL, 0)
            if (scroll > 0) {
                binding.editorScroll.post { binding.editorScroll.scrollTo(0, scroll) }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::binding.isInitialized) {
            outState.putInt(STATE_EDITOR_SELECTION, binding.editor.selectionStart)
            outState.putInt(STATE_EDITOR_SCROLL, binding.editorScroll.scrollY)
            outState.putInt(STATE_PENDING_IMAGE_START, pendingImageSelectionStart)
            outState.putInt(STATE_PENDING_IMAGE_END, pendingImageSelectionEnd)
        }
    }

    private fun loadNote() {
        suppressWatcher = true
        binding.titleInput.setText(note.title)
        binding.editor.setText(RichText.decode(this, note.contentJson))
        binding.editor.setSelection(binding.editor.text.length)
        suppressWatcher = false

        applyPaper()
        applyFont()
        updateMeta()
        updateStats()
        updateClassification()
        updateReminderButton()
        updatePin()
        setupWatchers()

        if (note.title.isBlank() && note.plainText.isBlank()) {
            binding.titleInput.requestFocus()
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        } else {
            binding.editorRoot.isFocusableInTouchMode = true
            binding.editorRoot.requestFocus()
        }
    }

    private fun setupWatchers() {
        binding.titleInput.doAfterTextChanged {
            if (!suppressWatcher) scheduleSave()
        }
        binding.editor.doAfterTextChanged {
            if (!suppressWatcher) {
                updateStats()
                scheduleSave()
            }
        }
        binding.titleInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT || actionId == EditorInfo.IME_ACTION_DONE) {
                binding.editor.requestFocus()
                true
            } else {
                false
            }
        }
    }

    private fun setupToolbar() {
        binding.editor.movementMethod = EditorLinkMovementMethod()
        binding.btnBold.setTypeface(null, Typeface.BOLD)
        binding.btnItalic.setTypeface(null, Typeface.ITALIC)
        binding.btnUnderline.paintFlags =
            binding.btnUnderline.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        binding.btnStrike.paintFlags =
            binding.btnStrike.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG

        binding.btnBack.setOnClickListener { saveAndFinish() }
        binding.btnBold.setOnClickListener { toggleStyle(Typeface.BOLD) }
        binding.btnItalic.setOnClickListener { toggleStyle(Typeface.ITALIC) }
        binding.btnUnderline.setOnClickListener { toggleUnderline() }
        binding.btnStrike.setOnClickListener { toggleStrike() }
        binding.btnColor.setOnClickListener { showColorDialog() }
        binding.btnFont.setOnClickListener { showFontDialog() }
        binding.btnPaper.setOnClickListener { showPaperDialog() }
        binding.btnLink.setOnClickListener { showLinkDialog() }
        binding.btnImage.setOnClickListener {
            pendingImageSelectionStart = minOf(binding.editor.selectionStart, binding.editor.selectionEnd)
                .coerceAtLeast(0)
            pendingImageSelectionEnd = maxOf(binding.editor.selectionStart, binding.editor.selectionEnd)
                .coerceAtLeast(pendingImageSelectionStart)
            imagePicker.launch("image/*")
        }
        binding.btnDate.setOnClickListener { insertDate() }
        binding.btnReminder.setOnClickListener { showReminderDialog() }
        binding.btnChecklist.setOnClickListener { insertChecklist() }
        binding.btnCode.setOnClickListener {
            if (!RichText.toggleCode(binding.editor)) {
                toast(getString(R.string.select_text_first))
            } else {
                scheduleSave()
            }
        }
        binding.btnVoice.setOnClickListener { startVoiceInput() }
        binding.btnOcr.setOnClickListener { ocrLauncher.launch("image/*") }
        binding.btnFind.setOnClickListener { showFindReplaceDialog() }
        binding.btnFolder.setOnClickListener { showFolderDialog() }
        binding.btnTags.setOnClickListener { showTagsDialog() }
        binding.btnPin.setOnClickListener { togglePin() }
        binding.btnAlto.setOnClickListener { showAltoDialog() }
        binding.btnLyric.setOnClickListener { showLyricDialog() }
        binding.btnExport.setOnClickListener { showExportDialog() }
        binding.btnMore.setOnClickListener { showEditorMoreDialog() }
        binding.btnDelete.setOnClickListener { confirmDelete() }
    }

    private fun showAltoDialog() {
        val labels = arrayOf(
            getString(R.string.alto_continue),
            getString(R.string.alto_improve),
            getString(R.string.alto_summarize),
            getString(R.string.alto_suggest_title),
            getString(R.string.alto_suggest_tags),
            getString(R.string.lyric_menu),
            getString(R.string.alto_ask)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.alto_title)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> runAlto(AltoMode.CONTINUE)
                    1 -> runAlto(AltoMode.IMPROVE)
                    2 -> runAlto(AltoMode.SUMMARIZE)
                    3 -> runAlto(AltoMode.TITLE)
                    4 -> runAlto(AltoMode.TAGS)
                    5 -> showLyricDialog()
                    else -> askAlto()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showLyricDialog() {
        if (CloudStore.user() == null) {
            toast(getString(R.string.alto_sign_in))
            return
        }
        if (binding.editor.text?.toString().isNullOrBlank()) {
            toast(getString(R.string.lyric_empty))
            return
        }
        val view = layoutInflater.inflate(R.layout.dialog_lyric, null)
        val bpmInput = view.findViewById<EditText>(R.id.lyricBpm)
        val genreInput = view.findViewById<EditText>(R.id.lyricGenre)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.lyric_title)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.lyric_action, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val bpm = bpmInput.text?.toString()?.trim()?.toIntOrNull()
                if (bpm == null || bpm !in 40..220) {
                    bpmInput.error = getString(R.string.lyric_bpm_invalid)
                    return@setOnClickListener
                }
                val genre = genreInput.text?.toString()?.trim().orEmpty()
                dialog.dismiss()
                runAlto(
                    AltoMode.LYRICS,
                    bpm = bpm,
                    genre = genre,
                    progressText = R.string.lyric_thinking
                )
            }
        }
        dialog.show()
    }

    private fun askAlto() {
        val input = EditText(this).apply {
            hint = getString(R.string.alto_ask_hint)
            minLines = 2
            maxLines = 5
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        val container = FrameLayout(this).apply { addView(input) }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.alto_ask_title)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.alto_ask) { _, _ ->
                val question = input.text?.toString()?.trim().orEmpty()
                if (question.isBlank()) {
                    toast(getString(R.string.alto_question_empty))
                } else {
                    runAlto(AltoMode.ASK, question)
                }
            }
            .show()
    }

    private fun runAlto(
        mode: AltoMode,
        question: String? = null,
        bpm: Int = 80,
        genre: String = "",
        progressText: Int = R.string.alto_thinking
    ) {
        saveNote()
        val title = binding.titleInput.text?.toString().orEmpty()
        val content = binding.editor.text?.toString().orEmpty()
        if (content.isBlank() && mode != AltoMode.TITLE && mode != AltoMode.TAGS) {
            toast(getString(R.string.alto_empty))
            return
        }
        val start = binding.editor.selectionStart.coerceAtLeast(0)
        val end = binding.editor.selectionEnd.coerceAtLeast(0)
        val selection = if (start != end) {
            content.substring(minOf(start, end), maxOf(start, end))
        } else {
            ""
        }

        val progress = MaterialAlertDialogBuilder(this)
            .setMessage(progressText)
            .setCancelable(false)
            .create()
        progress.show()

        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    if (CloudStore.user() != null) CloudStore.ensureProfile(database)
                    AltoAssistant.assist(
                        this@EditorActivity,
                        mode,
                        title,
                        content,
                        selection,
                        question,
                        bpm,
                        genre
                    )
                }
                if (isFinishing || isDestroyed) return@launch
                progress.dismiss()
                applyAltoResult(mode, result)
            } catch (error: AccountDisabledException) {
                AuthManager.signOut()
                if (!isFinishing && !isDestroyed) {
                    progress.dismiss()
                    toast(getString(R.string.cloud_account_disabled))
                }
            } catch (error: Exception) {
                if (!isFinishing && !isDestroyed) {
                    progress.dismiss()
                    val message = if (error is AltoException) {
                        error.message ?: getString(R.string.update_failed)
                    } else {
                        error.message ?: getString(R.string.update_failed)
                    }
                    toast(getString(R.string.alto_failed, message))
                }
            }
        }
    }

    private fun applyAltoResult(mode: AltoMode, result: String) {
        val value = result.trim()
        when (mode) {
            AltoMode.TITLE -> {
                binding.titleInput.setText(value.trim('"', '“', '”'))
                scheduleSave()
                toast(getString(R.string.alto_applied_title))
            }
            AltoMode.TAGS -> {
                note.tags = TagUtils.join(value.replace("#", ""))
                updateClassification()
                scheduleSave()
                toast(getString(R.string.alto_applied_tags))
            }
            else -> showAltoResultDialog(mode, value)
        }
    }

    private fun showAltoResultDialog(mode: AltoMode, result: String) {
        val text = TextView(this).apply {
            this.text = result
            textSize = 16f
            setTextIsSelectable(true)
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }
        val scroll = ScrollView(this).apply { addView(text) }
        val replace = mode == AltoMode.LYRICS ||
            (mode == AltoMode.IMPROVE &&
                binding.editor.selectionStart != binding.editor.selectionEnd)
        MaterialAlertDialogBuilder(this)
            .setTitle(
                if (mode == AltoMode.LYRICS) R.string.lyric_result_title
                else R.string.alto_result_title
            )
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.alto_copy) { _, _ -> copyAltoResult(result) }
            .setPositiveButton(
                if (replace) R.string.alto_replace else R.string.alto_insert
            ) { _, _ ->
                insertAltoResult(
                    result,
                    replace = replace,
                    replaceAll = mode == AltoMode.LYRICS
                )
            }
            .show()
    }

    private fun copyAltoResult(result: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.alto_title), result))
        toast(getString(R.string.alto_copied))
    }

    internal fun insertAltoResult(
        result: String,
        replace: Boolean,
        replaceAll: Boolean = false
    ) {
        val start = binding.editor.selectionStart.coerceAtLeast(0)
        val end = binding.editor.selectionEnd.coerceAtLeast(0)
        when {
            replaceAll -> binding.editor.setText(result)
            replace && start != end ->
                binding.editor.text.replace(minOf(start, end), maxOf(start, end), result)
            replace -> binding.editor.setText(result)
            else -> binding.editor.text.insert(start, result)
        }
        binding.editor.setSelection(binding.editor.length())
        scheduleSave()
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (focusMode) setFocusMode(false) else saveAndFinish()
            }
        })
    }

    private fun updateStats() {
        val stats = NoteStats.from(binding.editor.text)
        binding.editorStats.text = getString(
            R.string.editor_stats,
            stats.words,
            stats.characters,
            stats.readingMinutes
        )
    }

    private fun setFocusMode(enabled: Boolean) {
        focusMode = enabled
        binding.titleInput.isVisible = !enabled
        binding.meta.isVisible = !enabled
        binding.classificationRow.isVisible = !enabled
        binding.toolbarScroll.isVisible = !enabled
        binding.editorStats.isVisible = !enabled
        binding.btnPin.isVisible = !enabled
        binding.btnAlto.isVisible = !enabled
        binding.btnLyric.isVisible = !enabled
        binding.btnExport.isVisible = !enabled
        binding.btnDelete.isVisible = !enabled
        binding.btnMore.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                this,
                if (enabled) R.color.magicnote_purple else R.color.magicnote_ink
            )
        )
        binding.btnMore.contentDescription = getString(
            if (enabled) R.string.focus_off else R.string.more_actions
        )
        binding.editor.requestFocus()
    }

    private fun showEditorMoreDialog() {
        val labels = arrayOf(
            getString(if (focusMode) R.string.focus_off else R.string.focus_on),
            getString(R.string.duplicate_note),
            getString(R.string.find_replace)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.more_actions)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> setFocusMode(!focusMode)
                    1 -> duplicateNote()
                    else -> showFindReplaceDialog()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun duplicateNote() {
        saveNote()
        val now = System.currentTimeMillis()
        val title = if (note.title.isBlank()) {
            getString(R.string.untitled_copy)
        } else {
            "${note.title} (salinan)"
        }
        val copy = note.copy(
            id = UUID.randomUUID().toString(),
            title = title,
            pinned = false,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            reminderAt = null
        )
        try {
            database.insert(copy)
            toast(getString(R.string.duplicated))
            startActivity(
                Intent(this, EditorActivity::class.java)
                    .putExtra(EXTRA_NOTE_ID, copy.id)
            )
            finish()
        } catch (error: Exception) {
            toast(getString(R.string.save_failed))
        }
    }

    private fun showFindReplaceDialog() {
        val dialogBinding = DialogFindReplaceBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.find_replace)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.close, null)
            .create()

        dialog.setOnShowListener {
            dialogBinding.findInput.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialogBinding.btnFindNext.setOnClickListener { findNext(dialogBinding) }
            dialogBinding.btnReplace.setOnClickListener { replaceCurrent(dialogBinding) }
            dialogBinding.btnReplaceAll.setOnClickListener { replaceAll(dialogBinding) }
            dialogBinding.findInput.doAfterTextChanged {
                dialogBinding.findInputLayout.error = null
                updateFindStatus(dialogBinding)
            }
            updateFindStatus(dialogBinding)
        }
        dialog.setOnDismissListener { clearSearchHighlights() }
        dialog.show()
    }

    private fun findQuery(dialogBinding: DialogFindReplaceBinding): String =
        dialogBinding.findInput.text?.toString().orEmpty()

    private fun updateFindStatus(dialogBinding: DialogFindReplaceBinding) {
        val query = findQuery(dialogBinding)
        clearSearchHighlights()
        if (query.isEmpty()) {
            dialogBinding.findStatus.text = ""
            return
        }
        val matches = TextSearch.findAll(binding.editor.text, query)
        dialogBinding.findStatus.text = if (matches.isEmpty()) {
            getString(R.string.find_no_results)
        } else {
            getString(R.string.find_results, matches.size)
        }
        if (matches.isNotEmpty()) {
            val editable = binding.editor.text
            matches.forEach { match ->
                editable.setSpan(
                    SearchHighlightSpan(),
                    match.start,
                    match.end,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            binding.editor.invalidate()
        }
    }

    private fun clearSearchHighlights() {
        val editable = binding.editor.text
        editable.getSpans(0, editable.length, SearchHighlightSpan::class.java)
            .forEach { editable.removeSpan(it) }
        binding.editor.invalidate()
    }

    private fun findNext(dialogBinding: DialogFindReplaceBinding) {
        val query = findQuery(dialogBinding)
        if (query.isEmpty()) {
            dialogBinding.findInputLayout.error = getString(R.string.find_empty)
            return
        }
        val text = binding.editor.text
        val from = maxOf(binding.editor.selectionStart, binding.editor.selectionEnd)
        var match = TextSearch.next(text, query, from)
        if (match == null && from > 0) match = TextSearch.next(text, query, 0)
        if (match == null) {
            dialogBinding.findStatus.text = getString(R.string.find_no_results)
            return
        }
        binding.editor.requestFocus()
        binding.editor.setSelection(match.start, match.end)
        binding.editor.post {
            val layout = binding.editor.layout ?: return@post
            val line = layout.getLineForOffset(match.start)
            binding.editorScroll.smoothScrollTo(
                0,
                (binding.editor.top + layout.getLineTop(line) - dp(72)).coerceAtLeast(0)
            )
        }
    }

    private fun replaceCurrent(dialogBinding: DialogFindReplaceBinding) {
        val query = findQuery(dialogBinding)
        if (query.isEmpty()) {
            dialogBinding.findInputLayout.error = getString(R.string.find_empty)
            return
        }
        val editable = binding.editor.text
        val start = minOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, editable.length)
        val end = maxOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, editable.length)
        val selected = editable.subSequence(start, end).toString()
        if (selected.equals(query, ignoreCase = true)) {
            clearSearchHighlights()
            editable.replace(start, end, dialogBinding.replaceInput.text?.toString().orEmpty())
            binding.editor.setSelection((start + dialogBinding.replaceInput.text?.length.orZero())
                .coerceAtMost(editable.length))
            scheduleSave()
            updateStats()
        }
        updateFindStatus(dialogBinding)
        findNext(dialogBinding)
    }

    private fun replaceAll(dialogBinding: DialogFindReplaceBinding) {
        val query = findQuery(dialogBinding)
        if (query.isEmpty()) {
            dialogBinding.findInputLayout.error = getString(R.string.find_empty)
            return
        }
        val matches = TextSearch.findAll(binding.editor.text, query)
        if (matches.isEmpty()) {
            dialogBinding.findStatus.text = getString(R.string.find_no_results)
            return
        }
        val replacement = dialogBinding.replaceInput.text?.toString().orEmpty()
        val editable = binding.editor.text
        clearSearchHighlights()
        matches.asReversed().forEach { match ->
            editable.replace(match.start, match.end, replacement)
        }
        binding.editor.setSelection((matches.first().start + replacement.length)
            .coerceAtMost(editable.length))
        scheduleSave()
        updateStats()
        updateFindStatus(dialogBinding)
        toast(getString(R.string.replaced_count, matches.size))
    }

    private fun Int?.orZero(): Int = this ?: 0

    private fun toggleStyle(style: Int) {
        if (!RichText.toggleStyle(binding.editor, style)) {
            toast(getString(R.string.select_text_first))
        } else {
            scheduleSave()
        }
    }

    private fun toggleUnderline() {
        if (!RichText.toggleUnderline(binding.editor)) {
            toast(getString(R.string.select_text_first))
        } else {
            scheduleSave()
        }
    }

    private fun toggleStrike() {
        if (!RichText.toggleStrike(binding.editor)) {
            toast(getString(R.string.select_text_first))
        } else {
            scheduleSave()
        }
    }

    private fun insertDate() {
        val text = DateFormat.getDateInstance(DateFormat.FULL, Locale("id", "ID"))
            .format(Date())
        RichText.insertText(binding.editor, text)
        scheduleSave()
    }

    private fun showColorDialog() {
        val colors = listOf(
            "Tinta" to 0xFF2F2B26.toInt(),
            "Merah" to 0xFFC0392B.toInt(),
            "Jingga" to 0xFFD97706.toInt(),
            "Kuning" to 0xFFB8860B.toInt(),
            "Hijau" to 0xFF1E7D4F.toInt(),
            "Teal" to 0xFF0F766E.toInt(),
            "Biru" to 0xFF1D4ED8.toInt(),
            "Indigo" to 0xFF4F46E5.toInt(),
            "Ungu" to 0xFF7C3AED.toInt(),
            "Merah muda" to 0xFFBE185D.toInt(),
            "Cokelat" to 0xFF8B5E3C.toInt(),
            "Abu" to 0xFF6B7280.toInt(),
            "Krem" to 0xFFF4EFE4.toInt(),
            "Putih" to 0xFFFFFFFF.toInt()
        )

        var dialog: AlertDialog? = null
        val grid = GridLayout(this).apply {
            columnCount = 4
            rowCount = 4
            setPadding(dp(16), dp(12), dp(16), dp(4))
        }
        colors.forEach { (name, color) ->
            val swatch = android.view.View(this).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(52)
                    height = dp(52)
                    setMargins(dp(6), dp(6), dp(6), dp(6))
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(dp(1), Color.argb(40, 0, 0, 0))
                }
                contentDescription = name
                setOnClickListener {
                    if (!RichText.applyColor(binding.editor, color)) {
                        toast(getString(R.string.select_text_first))
                    } else {
                        scheduleSave()
                    }
                    dialog?.dismiss()
                }
            }
            grid.addView(swatch)
        }

        dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.text_color_title)
            .setView(grid)
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun showFontDialog() {
        val labels = NoteFonts.all.map { it.label }.toTypedArray()
        val current = NoteFonts.all.indexOfFirst { it.id == note.font }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.font_title)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                note.font = NoteFonts.all[which].id
                applyFont()
                scheduleSave()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showPaperDialog() {
        val items = arrayOf(
            getString(R.string.paper_color),
            getString(R.string.paper_pattern)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.paper_title)
            .setItems(items) { _, which ->
                if (which == 0) showPaperColorDialog() else showPaperPatternDialog()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showPaperColorDialog() {
        var dialog: AlertDialog? = null
        val grid = GridLayout(this).apply {
            columnCount = 4
            rowCount = 2
            setPadding(dp(16), dp(12), dp(16), dp(4))
        }
        Papers.colors.forEach { paper ->
            val selected = paper.id == note.bgColor
            val swatch = android.view.View(this).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = dp(56)
                    height = dp(56)
                    setMargins(dp(6), dp(6), dp(6), dp(6))
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(paper.color)
                    setStroke(
                        dp(if (selected) 3 else 1),
                        if (selected) {
                            ContextCompat.getColor(context, R.color.magicnote_purple)
                        } else {
                            ContextCompat.getColor(context, R.color.magicnote_line)
                        }
                    )
                }
                contentDescription = paper.name
                setOnClickListener {
                    note.bgColor = paper.id
                    applyPaper()
                    scheduleSave()
                    dialog?.dismiss()
                }
            }
            grid.addView(swatch)
        }

        dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.paper_color)
            .setView(grid)
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun showPaperPatternDialog() {
        val labels = Papers.patterns.map { it.name }.toTypedArray()
        val current = Papers.patterns.indexOfFirst { it.id == note.bgPattern }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.paper_pattern)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                note.bgPattern = Papers.patterns[which].id
                applyPaper()
                scheduleSave()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showLinkDialog() {
        val dialogBinding = DialogLinkBinding.inflate(layoutInflater)
        val start = minOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, binding.editor.text.length)
        val end = maxOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, binding.editor.text.length)
        val selected = binding.editor.text.subSequence(start, end).toString()
        dialogBinding.linkText.setText(selected)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.link_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.insert, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val url = normalizeUrl(dialogBinding.linkUrl.text?.toString().orEmpty())
                if (url == null) {
                    dialogBinding.linkUrlLayout.error = getString(R.string.link_invalid)
                    return@setOnClickListener
                }
                dialogBinding.linkUrlLayout.error = null
                binding.editor.setSelection(start, end)
                RichText.insertLink(
                    binding.editor,
                    dialogBinding.linkText.text?.toString().orEmpty(),
                    url
                )
                scheduleSave()
                dialog.dismiss()
            }
        }

        dialog.show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialogBinding.linkUrl.requestFocus()
    }

    private fun normalizeUrl(raw: String): String? {
        var value = raw.trim()
        if (value.isEmpty()) return null

        val lower = value.lowercase(Locale.ROOT)
        val hasAllowedScheme = lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("mailto:") ||
            lower.startsWith("tel:")
        if (!hasAllowedScheme) {
            if (Regex("^[a-z][a-z0-9+.-]*:", RegexOption.IGNORE_CASE).containsMatchIn(value)) {
                return null
            }
            value = "https://$value"
        }

        val uri = Uri.parse(value)
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme !in setOf("http", "https", "mailto", "tel")) return null
        if ((scheme == "http" || scheme == "https") && uri.host.isNullOrBlank()) return null
        return value
    }

    private fun showExportDialog() {
        val labels = arrayOf(
            getString(R.string.export_txt),
            getString(R.string.export_markdown),
            getString(R.string.export_html),
            getString(R.string.export_pdf),
            getString(R.string.export_word),
            getString(R.string.export_png),
            getString(R.string.share),
            getString(R.string.summary)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.export_choose_format)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> exportTxt()
                    1 -> exportMarkdown()
                    2 -> exportHtml()
                    3 -> exportPdf()
                    4 -> exportWord()
                    5 -> exportImage()
                    6 -> shareNote()
                    else -> showSummaryDialog()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun exportTxt() {
        saveNote()
        pendingExportBytes = buildTextExport().toByteArray(Charsets.UTF_8)
        textExportLauncher.launch(exportFileName("txt"))
    }

    private fun exportMarkdown() {
        saveNote()
        pendingExportBytes = buildMarkdownExport().toByteArray(Charsets.UTF_8)
        markdownExportLauncher.launch(exportFileName("md"))
    }

    private fun exportHtml() {
        saveNote()
        pendingExportBytes = buildHtmlExport().toByteArray(Charsets.UTF_8)
        htmlExportLauncher.launch(exportFileName("html"))
    }

    private fun exportPdf() {
        saveNote()
        try {
            pendingExportBytes = buildPdfExport()
            pdfExportLauncher.launch(exportFileName("pdf"))
        } catch (error: Exception) {
            toast(getString(R.string.export_failed))
        }
    }

    private fun exportWord() {
        saveNote()
        pendingExportBytes = buildWordExport().toByteArray(Charsets.UTF_8)
        wordExportLauncher.launch(exportFileName("doc"))
    }

    private fun exportImage() {
        saveNote()
        try {
            val body = SpannableStringBuilder(binding.editor.text)
            if (body.isBlank()) body.append(getString(R.string.empty_note))
            pendingExportBytes = NoteImageExporter.render(
                this,
                noteTitle(),
                buildImageMeta(),
                body,
                note.bgColor,
                note.bgPattern,
                note.font
            )
            imageExportLauncher.launch(exportFileName("png"))
        } catch (error: IllegalArgumentException) {
            toast(error.message ?: getString(R.string.export_image_too_large))
        } catch (error: OutOfMemoryError) {
            toast(getString(R.string.export_image_too_large))
        } catch (error: Exception) {
            toast(getString(R.string.export_image_failed))
        }
    }

    private fun buildImageMeta(): String = buildString {
        append("Dibuat: ").append(formatFull(note.createdAt))
        append("  ·  Diperbarui: ").append(formatFull(note.updatedAt))
        if (note.folder.isNotBlank()) append("  ·  Folder: ").append(note.folder)
        val tags = TagUtils.parse(note.tags)
        if (tags.isNotEmpty()) append("  ·  ").append(tags.joinToString(" ") { "#$it" })
    }

    private fun insertTextAtCursor(text: String) {
        val editable = binding.editor.text
        val start = minOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, editable.length)
        val end = maxOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, editable.length)
        editable.replace(start, end, text)
        binding.editor.setSelection(start + text.length)
        scheduleSave()
    }

    private fun insertChecklist() {
        val editable = binding.editor.text
        val start = minOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, editable.length)
        val end = maxOf(binding.editor.selectionStart, binding.editor.selectionEnd)
            .coerceIn(0, editable.length)
        if (start == end) {
            val lineStart = editable.lastIndexOf('\n', start - 1).let {
                if (it < 0) 0 else it + 1
            }
            val prefix = editable.subSequence(
                lineStart,
                minOf(lineStart + 2, editable.length)
            ).toString()
            when (prefix) {
                "☐ " -> {
                    editable.replace(lineStart, lineStart + 1, "☑")
                    binding.editor.setSelection(start)
                    scheduleSave()
                }
                "☑ " -> {
                    editable.replace(lineStart, lineStart + 1, "☐")
                    binding.editor.setSelection(start)
                    scheduleSave()
                }
                else -> insertTextAtCursor("☐ ")
            }
            return
        }
        val selected = editable.subSequence(start, end).toString()
        val prefixed = selected.split("\n").joinToString("\n") { line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("☐") || trimmed.startsWith("☑")) line else "☐ $line"
        }
        editable.replace(start, end, prefixed)
        binding.editor.setSelection(start + prefixed.length)
        scheduleSave()
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
        }
        try {
            speechLauncher.launch(intent)
        } catch (error: ActivityNotFoundException) {
            toast(getString(R.string.voice_unavailable))
        }
    }

    private fun runOcr(uri: Uri) {
        toast(getString(R.string.ocr_processing))
        val image = try {
            InputImage.fromFilePath(this, uri)
        } catch (error: Exception) {
            toast(getString(R.string.ocr_failed))
            return
        }
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(image)
            .addOnSuccessListener { result ->
                if (result.text.isBlank()) {
                    toast(getString(R.string.ocr_empty))
                } else {
                    insertTextAtCursor(result.text.trim())
                }
            }
            .addOnFailureListener {
                toast(getString(R.string.ocr_failed))
            }
    }

    private fun showSummaryDialog() {
        val summary = summarize(exportBody())
        if (summary.isBlank()) {
            toast(getString(R.string.summary_empty))
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.summary_title)
            .setMessage(summary)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.summary_copy) { _, _ -> copyToClipboard(summary) }
            .setPositiveButton(R.string.summary_insert) { _, _ ->
                insertTextAtCursor(summary + "\n\n")
            }
            .show()
    }

    private fun copyToClipboard(text: String) {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText(getString(R.string.summary_title), text))
        toast(getString(R.string.copied))
    }

    private fun summarize(text: String): String {
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        if (normalized.length < 120) return ""
        val sentences = normalized
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length >= 25 }
        if (sentences.size < 3) return ""
        val stopWords = setOf(
            "yang", "dan", "di", "ke", "dari", "untuk", "dengan", "ini", "itu",
            "adalah", "akan", "pada", "dalam", "tidak", "juga", "atau", "the",
            "and", "for", "with", "that", "this", "from", "have", "has"
        )
        val frequencies = mutableMapOf<String, Int>()
        sentences.forEach { sentence ->
            sentence.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length > 3 && it !in stopWords }
                .forEach { word -> frequencies[word] = (frequencies[word] ?: 0) + 1 }
        }
        return sentences.mapIndexed { index, sentence ->
            val words = sentence.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length > 3 && it !in stopWords }
            val score = words.sumOf { frequencies[it] ?: 0 }.toDouble() / maxOf(1, words.size)
            Triple(index, sentence, score)
        }
            .sortedByDescending { it.third }
            .take(3)
            .sortedBy { it.first }
            .joinToString(" ") { it.second }
    }

    private fun shareNote() {
        saveNote()
        val title = noteTitle()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, buildTextExport())
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_chooser)))
    }

    private fun finishExport(uri: Uri?, successRes: Int) {
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri == null || bytes == null) {
            toast(getString(R.string.export_cancelled))
            return
        }
        try {
            val output = contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membuka file.")
            output.use { it.write(bytes) }
            toast(getString(successRes))
        } catch (error: Exception) {
            toast(getString(R.string.export_failed))
        }
    }

    private fun exportFileName(extension: String): String =
        "${slug(noteTitle())}-${stamp(note.updatedAt)}.$extension"

    private fun noteTitle(): String =
        note.title.trim().ifBlank { getString(R.string.untitled) }

    private fun exportBody(): String =
        RichText.plainTextWithLinks(binding.editor.text).ifBlank { getString(R.string.empty_note) }

    private fun exportHeader(): String = buildString {
        appendLine(noteTitle())
        appendLine("=".repeat(noteTitle().length.coerceIn(12, 60)))
        appendLine("Dibuat: ${formatFull(note.createdAt)}")
        appendLine("Diperbarui: ${formatFull(note.updatedAt)}")
        if (note.folder.isNotBlank()) appendLine("Folder: ${note.folder}")
        val tags = TagUtils.parse(note.tags)
        if (tags.isNotEmpty()) appendLine("Tag: ${tags.joinToString(" ") { "#$it" }}")
        appendLine()
    }

    private fun buildTextExport(): String = "${exportHeader()}\n${exportBody()}\n"

    private fun buildMarkdownExport(): String = buildString {
        appendLine("# ${noteTitle()}")
        appendLine()
        appendLine("Dibuat: ${formatFull(note.createdAt)}")
        appendLine("Diperbarui: ${formatFull(note.updatedAt)}")
        if (note.folder.isNotBlank()) appendLine("Folder: ${note.folder}")
        val tags = TagUtils.parse(note.tags)
        if (tags.isNotEmpty()) appendLine("Tag: ${tags.joinToString(" ") { "#$it" }}")
        appendLine()
        appendLine(exportBody())
    }

    private fun buildHtmlExport(): String {
        val body = escapeHtml(exportBody()).replace("\n", "<br>")
        val folder = if (note.folder.isBlank()) "" else
            "<p><strong>Folder:</strong> ${escapeHtml(note.folder)}</p>"
        val tags = TagUtils.parse(note.tags)
        val tagLine = if (tags.isEmpty()) "" else
            "<p><strong>Tag:</strong> ${escapeHtml(tags.joinToString(" ") { "#$it" })}</p>"
        return buildString {
            appendLine("<!doctype html>")
            appendLine("<html lang=\"id\"><head><meta charset=\"utf-8\">")
            appendLine("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            appendLine("<title>${escapeHtml(noteTitle())}</title>")
            appendLine("<style>body{font-family:Georgia,serif;line-height:1.65;max-width:760px;margin:40px auto;padding:0 20px;color:#2f2b26;background:#f4efe4}h1{line-height:1.2}small{color:#7a7368}</style>")
            appendLine("</head><body>")
            appendLine("<h1>${escapeHtml(noteTitle())}</h1>")
            appendLine("<p><small>Dibuat: ${escapeHtml(formatFull(note.createdAt))}<br>Diperbarui: ${escapeHtml(formatFull(note.updatedAt))}</small></p>")
            appendLine(folder)
            appendLine(tagLine)
            appendLine("<hr>")
            appendLine("<p>$body</p>")
            appendLine("</body></html>")
        }
    }

    private fun buildPdfExport(): ByteArray {
        val content = buildString {
            appendLine(noteTitle())
            appendLine()
            appendLine("Dibuat: ${formatFull(note.createdAt)}")
            appendLine("Diperbarui: ${formatFull(note.updatedAt)}")
            if (note.folder.isNotBlank()) appendLine("Folder: ${note.folder}")
            val tags = TagUtils.parse(note.tags)
            if (tags.isNotEmpty()) appendLine("Tag: ${tags.joinToString(" ") { "#$it" }}")
            appendLine()
            append(exportBody())
        }
        val paper = Papers.color(note.bgColor)
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            color = if (paper.dark) Color.parseColor("#F4EFE4") else Color.parseColor("#2F2B26")
            typeface = NoteFonts.typeface(this@EditorActivity, note.font)
        }
        val layout = StaticLayout.Builder.obtain(
            content,
            0,
            content.length,
            paint,
            (pageWidth - margin * 2).toInt()
        )
            .setLineSpacing(4f, 1f)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()

        val document = PdfDocument()
        val pageContentHeight = (pageHeight - margin * 2).toInt()
        var top = 0
        var pageNumber = 1
        while (top < layout.height) {
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            val canvas = page.canvas
            canvas.drawColor(paper.color)
            canvas.save()
            canvas.translate(margin, margin)
            canvas.clipRect(0f, 0f, (pageWidth - margin * 2), pageContentHeight.toFloat())
            canvas.translate(0f, -top.toFloat())
            layout.draw(canvas)
            canvas.restore()
            document.finishPage(page)
            top += pageContentHeight
            pageNumber++
        }
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun buildWordExport(): String = buildString {
        appendLine("<html xmlns:o=\"urn:schemas-microsoft-com:office:office\" xmlns:w=\"urn:schemas-microsoft-com:office:word\" xmlns=\"http://www.w3.org/TR/REC-html40\">")
        appendLine("<head><meta charset=\"utf-8\"><title>${escapeHtml(noteTitle())}</title></head><body>")
        appendLine("<h1>${escapeHtml(noteTitle())}</h1>")
        appendLine("<p>Dibuat: ${escapeHtml(formatFull(note.createdAt))}<br>Diperbarui: ${escapeHtml(formatFull(note.updatedAt))}</p>")
        if (note.folder.isNotBlank()) appendLine("<p>Folder: ${escapeHtml(note.folder)}</p>")
        val tags = TagUtils.parse(note.tags)
        if (tags.isNotEmpty()) appendLine("<p>Tag: ${escapeHtml(tags.joinToString(" ") { "#$it" })}</p>")
        appendLine("<hr>")
        appendLine("<p>${escapeHtml(exportBody()).replace("\n", "<br>")}</p>")
        appendLine("</body></html>")
    }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun slug(value: String): String {
        val normalized = value.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return normalized.ifBlank { "catatan" }.take(48)
    }

    private fun stamp(timestamp: Long): String =
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(timestamp))

    private fun formatFull(timestamp: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale("id", "ID"))
            .format(Date(timestamp))

    private fun togglePin() {
        saveNote()
        note.pinned = !note.pinned
        database.update(note)
        updatePin()
    }

    private fun updatePin() {
        val color = ContextCompat.getColor(
            this,
            if (note.pinned) R.color.magicnote_purple else R.color.magicnote_muted
        )
        binding.btnPin.imageTintList = ColorStateList.valueOf(color)
        binding.btnPin.contentDescription = getString(
            if (note.pinned) R.string.unpin_description else R.string.pin_description
        )
    }

    private fun updateReminderButton() {
        val at = note.reminderAt
        binding.btnReminder.text = if (at != null) {
            "⏰ " + SimpleDateFormat("dd/MM HH:mm", Locale("id", "ID")).format(Date(at))
        } else {
            getString(R.string.reminder)
        }
    }

    private fun showReminderDialog() {
        val labels = mutableListOf(getString(R.string.reminder_set))
        if (note.reminderAt != null) labels += getString(R.string.reminder_clear)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reminder)
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == 0) pickReminderDateTime() else clearReminder()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickReminderDateTime() {
        val calendar = Calendar.getInstance().apply {
            note.reminderAt?.let { timeInMillis = it }
        }
        DatePickerDialog(
            this,
            { _, year, month, day ->
                val selected = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                    set(Calendar.HOUR_OF_DAY, calendar.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, calendar.get(Calendar.MINUTE))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        selected.set(Calendar.HOUR_OF_DAY, hour)
                        selected.set(Calendar.MINUTE, minute)
                        selected.set(Calendar.SECOND, 0)
                        selected.set(Calendar.MILLISECOND, 0)
                        val at = selected.timeInMillis
                        if (at <= System.currentTimeMillis()) {
                            toast(getString(R.string.reminder_past))
                        } else {
                            requestReminder(at)
                        }
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun requestReminder(at: Long) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingReminderTime = at
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            applyReminder(at)
        }
    }

    private fun applyReminder(at: Long) {
        saveNote()
        note.reminderAt = at
        database.update(note)
        Reminders.schedule(this, note)
        updateReminderButton()
        toast(getString(R.string.reminder_saved))
    }

    private fun clearReminder() {
        saveNote()
        note.reminderAt = null
        database.update(note)
        Reminders.cancel(this, note.id)
        updateReminderButton()
        toast(getString(R.string.reminder_removed))
    }

    private fun applyPaper() {
        val paper = Papers.color(note.bgColor)
        val pattern = Papers.pattern(note.bgPattern)
        binding.paperContainer.background = when (pattern.id) {
            "lines", "grid" -> Papers.solid(note.bgColor)
            else -> Papers.background(this, note.bgColor, note.bgPattern)
        }
        binding.editor.setPaper(paper, pattern)
        val ink = ContextCompat.getColor(this, R.color.magicnote_ink)
        val muted = ContextCompat.getColor(this, R.color.magicnote_muted)
        val bodyColor = if (paper.dark) Color.parseColor("#F4EFE4") else ink
        val bodyHint = if (paper.dark) Color.parseColor("#B9B4AA") else muted
        binding.titleInput.setTextColor(bodyColor)
        binding.titleInput.setHintTextColor(bodyHint)
        binding.meta.setTextColor(bodyHint)
        binding.editor.setTextColor(bodyColor)
        binding.editor.setHintTextColor(bodyHint)
        binding.editorStats.setTextColor(bodyHint)
    }

    private fun applyFont() {
        binding.editor.typeface = NoteFonts.typeface(this, note.font)
    }

    private fun updateMeta() {
        binding.meta.text = getString(
            R.string.note_meta,
            formatFull(note.createdAt),
            formatFull(note.updatedAt)
        )
    }

    private fun updateClassification() {
        binding.btnFolder.text = note.folder.ifBlank { getString(R.string.folder_title) }
        binding.btnTags.text = TagUtils.display(note.tags).ifBlank { getString(R.string.tags_title) }
    }

    private fun showFolderDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.folder_hint)
            setText(note.folder)
            setSelection(text.length)
            setSingleLine(true)
        }
        val container = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.folder_title)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                note.folder = input.text?.toString()?.trim().orEmpty()
                updateClassification()
                scheduleSave()
            }
            .show()
    }

    private fun showTagsDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.tags_hint)
            setText(note.tags)
            setSelection(text.length)
            setSingleLine(true)
        }
        val container = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.tags_title)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                note.tags = TagUtils.join(input.text?.toString())
                updateClassification()
                scheduleSave()
            }
            .show()
    }

    private fun scheduleSave() {
        if (!::note.isInitialized || suppressWatcher || noteDeleted) return
        dirty = true
        binding.saveStatus.setText(R.string.saving)
        saveHandler.removeCallbacks(saveRunnable)
        saveHandler.postDelayed(saveRunnable, 650)
    }

    private fun saveNote() {
        if (!::note.isInitialized || noteDeleted) return
        saveHandler.removeCallbacks(saveRunnable)
        if (!dirty) return
        note.title = binding.titleInput.text.toString()
        note.contentJson = RichText.encode(binding.editor.text)
        note.plainText = RichText.plainText(binding.editor.text)
        note.updatedAt = System.currentTimeMillis()

        val saved = try {
            database.update(note)
        } catch (error: Exception) {
            false
        }
        binding.saveStatus.setText(if (saved) R.string.save_status else R.string.save_failed)
        if (saved) {
            dirty = false
            updateMeta()
        }
    }

    private fun saveAndFinish() {
        saveNote()
        if (dirty) {
            toast(getString(R.string.save_failed))
            return
        }
        finish()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_note_title)
            .setMessage(R.string.delete_note_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                noteDeleted = true
                saveHandler.removeCallbacks(saveRunnable)
                Reminders.cancel(this, note.id)
                database.trash(note.id)
                setResult(
                    RESULT_OK,
                    Intent().putExtra(EXTRA_DELETED_ID, note.id)
                )
                finish()
            }
            .show()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        if (::database.isInitialized && ::note.isInitialized &&
            database.currentOwner() != noteOwnerUid
        ) {
            noteDeleted = true
            toast(getString(R.string.account_changed))
            finish()
        }
    }

    override fun onPause() {
        saveNote()
        MagicNoteWidgetProvider.refresh(this)
        super.onPause()
    }

    override fun onDestroy() {
        saveHandler.removeCallbacks(saveRunnable)
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NOTE_ID = "note_id"
        const val EXTRA_DELETED_ID = "deleted_id"
        private const val STATE_EDITOR_SELECTION = "editor_selection"
        private const val STATE_EDITOR_SCROLL = "editor_scroll"
        private const val STATE_PENDING_IMAGE_START = "pending_image_start"
        private const val STATE_PENDING_IMAGE_END = "pending_image_end"
    }
}
