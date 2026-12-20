package com.altomedia.magicnote

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.GridLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.altomedia.magicnote.data.Note
import com.altomedia.magicnote.data.NoteDatabase
import com.altomedia.magicnote.databinding.ActivityEditorBinding
import com.altomedia.magicnote.databinding.DialogLinkBinding
import com.altomedia.magicnote.util.NoteFonts
import com.altomedia.magicnote.util.Papers
import com.altomedia.magicnote.util.RichText
import com.altomedia.magicnote.util.applyEdgeToEdge
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EditorActivity : AppCompatActivity() {
    private lateinit var binding: ActivityEditorBinding
    private lateinit var database: NoteDatabase
    private lateinit var note: Note

    private var suppressWatcher = false
    private var noteDeleted = false
    private var pendingExportText: String? = null
    private var pendingImageSelection = 0

    private val saveHandler = Handler(Looper.getMainLooper())
    private val saveRunnable = Runnable { saveNote() }

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            binding.editor.setSelection(pendingImageSelection.coerceIn(0, binding.editor.text.length))
            if (!RichText.insertImage(this, binding.editor, uri)) {
                toast(getString(R.string.image_failed))
            } else {
                scheduleSave()
            }
        } catch (error: Exception) {
            toast(getString(R.string.image_failed))
        }
    }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            val text = pendingExportText
            pendingExportText = null
            if (uri == null || text == null) {
                toast(getString(R.string.export_cancelled))
                return@registerForActivityResult
            }
            try {
                contentResolver.openOutputStream(uri)?.use {
                    it.write(text.toByteArray(Charsets.UTF_8))
                }
                toast(getString(R.string.export_success))
            } catch (error: Exception) {
                toast(getString(R.string.export_failed))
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

        setupToolbar()
        loadNote()
        setupBackHandling()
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
            if (!suppressWatcher) scheduleSave()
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
            pendingImageSelection = binding.editor.selectionStart.coerceAtLeast(0)
            imagePicker.launch("image/*")
        }
        binding.btnDate.setOnClickListener { insertDate() }
        binding.btnPin.setOnClickListener { togglePin() }
        binding.btnExport.setOnClickListener { exportNote() }
        binding.btnDelete.setOnClickListener { confirmDelete() }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                saveAndFinish()
            }
        })
    }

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

    private fun exportNote() {
        saveNote()
        val title = note.title.trim().ifBlank { getString(R.string.untitled) }
        val body = RichText.plainText(binding.editor.text)
        val header = buildString {
            appendLine(title)
            appendLine("=".repeat(title.length.coerceIn(12, 60)))
            appendLine("Dibuat: ${formatFull(note.createdAt)}")
            appendLine("Diperbarui: ${formatFull(note.updatedAt)}")
            appendLine()
        }
        pendingExportText = "$header\n${body.ifBlank { getString(R.string.empty_note) }}\n"
        exportLauncher.launch("${slug(title)}-${stamp(note.updatedAt)}.txt")
    }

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

    private fun applyPaper() {
        val paper = Papers.color(note.bgColor)
        binding.paperContainer.background =
            Papers.background(this, note.bgColor, note.bgPattern)
        val ink = ContextCompat.getColor(this, R.color.magicnote_ink)
        val muted = ContextCompat.getColor(this, R.color.magicnote_muted)
        val bodyColor = if (paper.dark) Color.parseColor("#F4EFE4") else ink
        val bodyHint = if (paper.dark) Color.parseColor("#B9B4AA") else muted
        binding.titleInput.setTextColor(ink)
        binding.titleInput.setHintTextColor(muted)
        binding.meta.setTextColor(muted)
        binding.editor.setTextColor(bodyColor)
        binding.editor.setHintTextColor(bodyHint)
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

    private fun scheduleSave() {
        if (!::note.isInitialized || suppressWatcher || noteDeleted) return
        binding.saveStatus.setText(R.string.saving)
        saveHandler.removeCallbacks(saveRunnable)
        saveHandler.postDelayed(saveRunnable, 650)
    }

    private fun saveNote() {
        if (!::note.isInitialized || noteDeleted) return
        saveHandler.removeCallbacks(saveRunnable)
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
        if (saved) updateMeta()
    }

    private fun saveAndFinish() {
        saveNote()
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
                database.delete(note.id)
                finish()
            }
            .show()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onPause() {
        saveNote()
        super.onPause()
    }

    override fun onDestroy() {
        saveHandler.removeCallbacks(saveRunnable)
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NOTE_ID = "note_id"
    }
}
