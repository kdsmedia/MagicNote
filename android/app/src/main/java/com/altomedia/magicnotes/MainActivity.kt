package com.altomedia.magicnotes

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.databinding.ActivityMainBinding
import com.altomedia.magicnotes.util.AppLock
import com.altomedia.magicnotes.util.BackupManager
import com.altomedia.magicnotes.util.NoteTemplates
import com.altomedia.magicnotes.util.Reminders
import com.altomedia.magicnotes.util.RichText
import com.altomedia.magicnotes.util.TextImport
import com.altomedia.magicnotes.util.UpdateInfo
import com.altomedia.magicnotes.util.UpdateManager
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.altomedia.magicnotes.widget.MagicNoteWidgetProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity() {
    private enum class Filter { ALL, PINNED, TRASH, FOLDER, TAG }

    private data class FilterOption(
        val type: Filter,
        val value: String,
        val label: String
    )

    private lateinit var binding: ActivityMainBinding
    private lateinit var database: NoteDatabase
    private lateinit var adapter: NoteAdapter

    private val selectedIds = linkedSetOf<String>()
    private var selectMode = false
    private var query = ""
    private var visibleNotes: List<Note> = emptyList()
    private var filter = Filter.ALL
    private var filterValue = ""
    private var sort = NoteDatabase.SORT_UPDATED_DESC
    private var unlocked = false
    private var intentHandled = false
    private var updateCheckInProgress = false
    private var pendingUpdate: UpdateInfo? = null

    private val editorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val deletedId = result.data?.getStringExtra(EditorActivity.EXTRA_DELETED_ID)
        if (result.resultCode == RESULT_OK && deletedId != null) {
            showUndoSnackbar(listOf(deletedId), getString(R.string.moved_to_trash))
        }
        loadNotes()
    }

    private val backupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri)?.use { output ->
                BackupManager.backup(this, database, output)
            }
            toast(getString(R.string.backup_success))
        } catch (error: Exception) {
            toast(getString(R.string.backup_failed))
        }
    }

    private val restoreLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.restore_confirm_title)
            .setMessage(R.string.restore_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.restore) { _, _ ->
                try {
                    val count = contentResolver.openInputStream(uri)?.use { input ->
                        BackupManager.restore(this, database, input)
                    } ?: 0
                    loadNotes()
                    toast(getString(R.string.restore_success, count))
                } catch (error: Exception) {
                    toast(getString(R.string.restore_failed))
                }
            }
            .show()
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) importText(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEdgeToEdge(binding.root)
        binding.mainRoot.isFocusableInTouchMode = true
        binding.mainRoot.requestFocus()

        database = NoteDatabase(this)
        Reminders.ensureChannel(this)
        setupBrand()
        setupList()
        setupActions()
        setupSearch()
        setupBackHandling()
        loadNotes()
        promptUnlockIfNeeded()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null || intentHandled) return
        when {
            intent.getBooleanExtra(EXTRA_NEW_NOTE, false) -> {
                intentHandled = true
                intent.removeExtra(EXTRA_NEW_NOTE)
                createNote()
            }
            intent.action == Intent.ACTION_SEND && intent.type == "text/plain" -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (text.isNotBlank()) {
                    intentHandled = true
                    createNoteFromShare(text, intent.getStringExtra(Intent.EXTRA_SUBJECT))
                }
            }
        }
    }

    private fun promptUnlockIfNeeded() {
        if (!AppLock.isEnabled(this)) {
            unlocked = true
            handleIntent(intent)
            return
        }
        if (!AppLock.canAuthenticate(this)) {
            toast(getString(R.string.lock_unavailable))
            unlocked = true
            handleIntent(intent)
            return
        }
        AppLock.authenticate(
            this,
            onSuccess = {
                unlocked = true
                handleIntent(intent)
                maybeCheckForUpdates(false)
            },
            onFailure = { message ->
                toast(message.ifBlank { getString(R.string.lock_failed) })
                finish()
            }
        )
    }

    private fun setupBrand() {
        val brand = SpannableString(getString(R.string.brand))
        brand.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(this, R.color.magicnote_purple)),
            5,
            brand.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        binding.brand.text = brand
    }

    private fun setupList() {
        adapter = NoteAdapter(
            onClick = { note ->
                when {
                    selectMode -> toggleSelection(note.id)
                    filter == Filter.TRASH -> showTrashItemDialog(note)
                    else -> openEditor(note.id)
                }
            },
            onLongClick = { note ->
                if (!selectMode) {
                    setSelectMode(true)
                    toggleSelection(note.id)
                }
            },
            onCheck = { note -> toggleSelection(note.id) },
            onPin = { note -> togglePin(note) }
        )
        binding.notesList.layoutManager = LinearLayoutManager(this)
        binding.notesList.adapter = adapter
    }

    private fun setupActions() {
        binding.btnNew.setOnClickListener { createNote() }
        binding.btnEmptyNew.setOnClickListener { createNote() }
        binding.btnSelect.setOnClickListener { setSelectMode(!selectMode) }
        binding.btnCancelSelect.setOnClickListener { setSelectMode(false) }
        binding.btnSelectAll.setOnClickListener { toggleSelectAll() }
        binding.btnFilter.setOnClickListener { showFilterDialog() }
        binding.btnSort.setOnClickListener { showSortDialog() }
        binding.btnMore.setOnClickListener { showMoreDialog() }
        binding.btnEditSelected.setOnClickListener {
            if (filter == Filter.TRASH) {
                restoreSelected()
            } else {
                selectedIds.firstOrNull()?.let { openEditor(it) }
            }
        }
        binding.btnDeleteSelected.setOnClickListener {
            if (filter == Filter.TRASH) confirmPermanentDeleteSelected()
            else confirmTrashSelected()
        }
    }

    private fun setupSearch() {
        binding.searchInput.doAfterTextChanged { text ->
            query = text?.toString()?.trim().orEmpty()
            if (selectMode) {
                selectedIds.clear()
                adapter.selectedIds = emptySet()
            }
            loadNotes()
        }
        binding.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard()
                true
            } else {
                false
            }
        }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    selectMode -> setSelectMode(false)
                    filter != Filter.ALL -> setFilter(Filter.ALL, "")
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun loadNotes() {
        visibleNotes = when (filter) {
            Filter.ALL -> database.getSummaries(query, sort = sort)
            Filter.PINNED -> database.getSummaries(query, pinnedOnly = true, sort = sort)
            Filter.TRASH -> database.getSummaries(
                query,
                onlyDeleted = true,
                sort = NoteDatabase.SORT_UPDATED_DESC
            )
            Filter.FOLDER -> database.getSummaries(query, folder = filterValue, sort = sort)
            Filter.TAG -> database.getSummaries(query, tag = filterValue, sort = sort)
        }
        adapter.submitList(visibleNotes)
        binding.emptyState.isVisible = visibleNotes.isEmpty()
        binding.notesList.isVisible = visibleNotes.isNotEmpty()
        updateEmptyState()
        updateFilterUi()
        updateSelectionUi()
        MagicNoteWidgetProvider.refresh(this)
    }

    private fun updateEmptyState() {
        when {
            filter == Filter.TRASH -> {
                binding.emptyTitle.setText(R.string.empty_trash_title)
                binding.emptyText.setText(R.string.empty_trash_text)
            }
            query.isNotBlank() -> {
                binding.emptyTitle.setText(R.string.empty_search_title)
                binding.emptyText.setText(R.string.empty_search_text)
            }
            else -> {
                binding.emptyTitle.setText(R.string.empty_title)
                binding.emptyText.setText(R.string.empty_text)
            }
        }
        binding.btnEmptyNew.isVisible = filter != Filter.TRASH && query.isBlank()
    }

    private fun updateFilterUi() {
        binding.filterStatus.text = when (filter) {
            Filter.ALL -> getString(R.string.filter_all)
            Filter.PINNED -> getString(R.string.filter_pinned)
            Filter.TRASH -> getString(R.string.filter_trash)
            Filter.FOLDER -> getString(R.string.filter_folder, filterValue)
            Filter.TAG -> getString(R.string.filter_tag, filterValue)
        }
        binding.btnNew.isVisible = filter != Filter.TRASH
        binding.btnSort.isEnabled = filter != Filter.TRASH
        binding.btnSort.alpha = if (filter == Filter.TRASH) 0.38f else 1f
    }

    private fun setFilter(type: Filter, value: String) {
        filter = type
        filterValue = value
        if (selectMode) setSelectMode(false)
        loadNotes()
    }

    private fun buildFilterOptions(): List<FilterOption> {
        val options = mutableListOf(
            FilterOption(Filter.ALL, "", getString(R.string.filter_all)),
            FilterOption(Filter.PINNED, "", getString(R.string.filter_pinned)),
            FilterOption(Filter.TRASH, "", getString(R.string.filter_trash))
        )
        database.getFolders().forEach { folder ->
            options += FilterOption(Filter.FOLDER, folder, getString(R.string.filter_folder, folder))
        }
        database.getTags().forEach { tag ->
            options += FilterOption(Filter.TAG, tag, getString(R.string.filter_tag, tag))
        }
        return options
    }

    private fun showFilterDialog() {
        val options = buildFilterOptions()
        val labels = options.map { it.label }.toTypedArray()
        val current = options.indexOfFirst {
            it.type == filter && it.value == filterValue
        }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.filter)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                val option = options[which]
                dialog.dismiss()
                setFilter(option.type, option.value)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showSortDialog() {
        val labels = arrayOf(
            getString(R.string.sort_updated_desc),
            getString(R.string.sort_updated_asc),
            getString(R.string.sort_title_asc),
            getString(R.string.sort_title_desc)
        )
        val values = arrayOf(
            NoteDatabase.SORT_UPDATED_DESC,
            NoteDatabase.SORT_UPDATED_ASC,
            NoteDatabase.SORT_TITLE_ASC,
            NoteDatabase.SORT_TITLE_DESC
        )
        val current = values.indexOf(sort).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sort)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                sort = values[which]
                dialog.dismiss()
                loadNotes()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showMoreDialog() {
        val lockLabel = getString(
            if (AppLock.isEnabled(this)) R.string.app_lock_off else R.string.app_lock_on
        )
        val labels = arrayOf(
            getString(R.string.backup),
            getString(R.string.restore_backup),
            getString(R.string.import_text),
            getString(R.string.template),
            getString(R.string.update_check),
            lockLabel
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.more)
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> backupLauncher.launch("magicnote-backup-${stamp()}.zip")
                    1 -> restoreLauncher.launch(
                        arrayOf("application/zip", "application/octet-stream")
                    )
                    2 -> importLauncher.launch(
                        arrayOf(
                            "text/plain",
                            "text/markdown",
                            "text/x-markdown",
                            "application/octet-stream"
                        )
                    )
                    3 -> showTemplateDialog()
                    4 -> maybeCheckForUpdates(true)
                    else -> toggleAppLock()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showTemplateDialog() {
        val templates = NoteTemplates.all()
        val labels = templates.map { it.name }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.template_title)
            .setItems(labels) { _, which ->
                createNoteFromTemplate(templates[which])
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun importText(uri: Uri) {
        val text = try {
            contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
        } catch (error: Exception) {
            null
        }
        if (text == null) {
            toast(getString(R.string.import_failed))
            return
        }
        if (text.length > TextImport.MAX_CHARS) {
            toast(getString(R.string.import_too_large))
            return
        }

        val body = TextImport.body(text)
        if (body.isBlank()) {
            toast(getString(R.string.import_empty))
            return
        }

        if (filter == Filter.TRASH) {
            filter = Filter.ALL
            filterValue = ""
        }
        val now = System.currentTimeMillis()
        val note = Note(
            id = UUID.randomUUID().toString(),
            title = TextImport.title(displayName(uri), body),
            contentJson = RichText.encode(SpannableStringBuilder(body)),
            plainText = body,
            bgColor = "cream",
            bgPattern = "lines",
            font = "lora",
            pinned = false,
            createdAt = now,
            updatedAt = now,
            folder = if (filter == Filter.FOLDER) filterValue else ""
        )
        database.insert(note)
        loadNotes()
        toast(getString(R.string.import_success))
        openEditor(note.id)
    }

    private fun displayName(uri: Uri): String? = try {
        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (error: Exception) {
        uri.lastPathSegment
    }

    private fun createNoteFromTemplate(template: com.altomedia.magicnotes.util.NoteTemplate) {
        val now = System.currentTimeMillis()
        val note = Note(
            id = UUID.randomUUID().toString(),
            title = template.title,
            contentJson = RichText.encode(SpannableStringBuilder(template.body)),
            plainText = template.body,
            bgColor = "cream",
            bgPattern = "lines",
            font = "lora",
            pinned = false,
            createdAt = now,
            updatedAt = now,
            folder = if (filter == Filter.FOLDER) filterValue else ""
        )
        database.insert(note)
        openEditor(note.id)
    }

    private fun createNoteFromShare(text: String, subject: String?) {
        val now = System.currentTimeMillis()
        val title = subject?.trim()?.takeIf { it.isNotBlank() }
            ?: text.lineSequence().firstOrNull()?.trim()?.take(60).orEmpty()
        val note = Note(
            id = UUID.randomUUID().toString(),
            title = title,
            contentJson = RichText.encode(SpannableStringBuilder(text)),
            plainText = text,
            bgColor = "cream",
            bgPattern = "lines",
            font = "lora",
            pinned = false,
            createdAt = now,
            updatedAt = now,
            folder = if (filter == Filter.FOLDER) filterValue else ""
        )
        database.insert(note)
        openEditor(note.id)
    }

    private fun toggleAppLock() {
        val enable = !AppLock.isEnabled(this)
        if (!AppLock.canAuthenticate(this)) {
            toast(getString(R.string.lock_unavailable))
            return
        }
        AppLock.authenticate(
            this,
            onSuccess = {
                AppLock.setEnabled(this, enable)
                unlocked = true
                toast(
                    getString(
                        if (enable) R.string.lock_enabled else R.string.lock_disabled
                    )
                )
            },
            onFailure = { message ->
                toast(message.ifBlank { getString(R.string.lock_failed) })
            }
        )
    }

    private fun createNote() {
        if (filter == Filter.TRASH) {
            filter = Filter.ALL
            filterValue = ""
        }
        val now = System.currentTimeMillis()
        val note = Note(
            id = UUID.randomUUID().toString(),
            title = "",
            contentJson = "{\"version\":1,\"runs\":[]}",
            plainText = "",
            bgColor = "cream",
            bgPattern = "lines",
            font = "lora",
            pinned = false,
            createdAt = now,
            updatedAt = now,
            folder = if (filter == Filter.FOLDER) filterValue else ""
        )
        database.insert(note)
        openEditor(note.id)
    }

    private fun openEditor(id: String) {
        editorLauncher.launch(
            Intent(this, EditorActivity::class.java)
                .putExtra(EditorActivity.EXTRA_NOTE_ID, id)
        )
    }

    private fun togglePin(note: Note) {
        if (note.deletedAt != null) return
        database.setPinned(note.id, !note.pinned)
        loadNotes()
    }

    private fun setSelectMode(enabled: Boolean) {
        selectMode = enabled
        selectedIds.clear()
        adapter.selectMode = enabled
        adapter.selectedIds = emptySet()
        binding.btnSelect.setText(if (enabled) R.string.cancel else R.string.select)
        binding.selectBar.isVisible = enabled
        updateSelectionUi()
    }

    private fun toggleSelection(id: String) {
        if (!selectMode) setSelectMode(true)
        if (!selectedIds.add(id)) selectedIds.remove(id)
        adapter.selectedIds = selectedIds.toSet()
        updateSelectionUi()
    }

    private fun toggleSelectAll() {
        if (visibleNotes.isEmpty()) return
        val allSelected = visibleNotes.all { selectedIds.contains(it.id) }
        if (allSelected) {
            visibleNotes.forEach { selectedIds.remove(it.id) }
        } else {
            visibleNotes.forEach { selectedIds.add(it.id) }
        }
        adapter.selectedIds = selectedIds.toSet()
        updateSelectionUi()
    }

    private fun updateSelectionUi() {
        binding.selectBar.isVisible = selectMode
        binding.selectCount.text = getString(R.string.select_count, selectedIds.size)
        val trash = filter == Filter.TRASH
        binding.btnEditSelected.isEnabled =
            if (trash) selectedIds.isNotEmpty() else selectedIds.size == 1
        binding.btnDeleteSelected.isEnabled = selectedIds.isNotEmpty()
        binding.btnEditSelected.alpha = if (binding.btnEditSelected.isEnabled) 1f else 0.38f
        binding.btnDeleteSelected.alpha = if (selectedIds.isNotEmpty()) 1f else 0.38f
        binding.btnEditSelected.setText(if (trash) R.string.restore else R.string.edit)
        binding.btnDeleteSelected.setText(
            if (trash) R.string.delete_permanently else R.string.delete
        )
        binding.btnSelectAll.isEnabled = visibleNotes.isNotEmpty()
        binding.btnSelectAll.alpha = if (visibleNotes.isNotEmpty()) 1f else 0.38f
        binding.btnSelectAll.setText(
            if (visibleNotes.isNotEmpty() && visibleNotes.all { selectedIds.contains(it.id) }) {
                R.string.clear_selection
            } else {
                R.string.select_all
            }
        )
    }

    private fun confirmTrashSelected() {
        if (selectedIds.isEmpty()) return
        val ids = selectedIds.toList()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.trash_selected_title)
            .setMessage(getString(R.string.trash_selected_message, ids.size))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                database.trashMany(ids)
                setSelectMode(false)
                loadNotes()
                showUndoSnackbar(ids, getString(R.string.moved_to_trash))
            }
            .show()
    }

    private fun confirmPermanentDeleteSelected() {
        if (selectedIds.isEmpty()) return
        val ids = selectedIds.toList()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_permanently_title)
            .setMessage(getString(R.string.delete_permanently_message, ids.size))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_permanently) { _, _ ->
                database.deleteMany(ids)
                setSelectMode(false)
                loadNotes()
            }
            .show()
    }

    private fun restoreSelected() {
        if (selectedIds.isEmpty()) return
        val ids = selectedIds.toList()
        database.restoreMany(ids)
        setSelectMode(false)
        loadNotes()
        toast(getString(R.string.restored))
    }

    private fun showTrashItemDialog(note: Note) {
        val labels = arrayOf(
            getString(R.string.restore),
            getString(R.string.delete_permanently)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(note.title.ifBlank { getString(R.string.untitled) })
            .setMessage(R.string.trash_item_message)
            .setItems(labels) { _, which ->
                if (which == 0) {
                    database.restore(note.id)
                    loadNotes()
                    toast(getString(R.string.restored))
                } else {
                    confirmPermanentDelete(note)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmPermanentDelete(note: Note) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_permanently_title)
            .setMessage(R.string.delete_permanently_single)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_permanently) { _, _ ->
                database.delete(note.id)
                loadNotes()
            }
            .show()
    }

    private fun showUndoSnackbar(ids: List<String>, message: String) {
        Snackbar.make(binding.mainRoot, message, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) {
                database.restoreMany(ids)
                loadNotes()
                toast(getString(R.string.restored))
            }
            .show()
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

    private fun hideKeyboard() {
        val manager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        manager.hideSoftInputFromWindow(binding.searchInput.windowToken, 0)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        if (::database.isInitialized) loadNotes()
        if (unlocked || !AppLock.isEnabled(this)) {
            pendingUpdate?.let { info ->
                if (UpdateManager.canInstall(this)) {
                    pendingUpdate = null
                    startUpdate(info)
                }
            }
            maybeCheckForUpdates(false)
        }
    }

    private fun maybeCheckForUpdates(force: Boolean) {
        if (updateCheckInProgress) return
        if (!force && intentHandled) return
        if (!force && BuildConfig.DEBUG) return
        if (!force && AppLock.isEnabled(this) && !unlocked) return

        val preferences = getSharedPreferences("update_prefs", MODE_PRIVATE)
        val lastCheck = preferences.getLong("last_check", 0L)
        val oneHour = 60L * 60L * 1000L
        if (!force && System.currentTimeMillis() - lastCheck < oneHour) return

        updateCheckInProgress = true
        Thread {
            val result = UpdateManager.fetchLatestResult()
            runOnUiThread {
                updateCheckInProgress = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (result.isFailure) {
                    if (force) toast(getString(R.string.update_check_failed))
                    return@runOnUiThread
                }
                preferences.edit().putLong("last_check", System.currentTimeMillis()).apply()
                val info = result.getOrNull()
                if (info != null && UpdateManager.isNewer(info, BuildConfig.VERSION_CODE)) {
                    showUpdateDialog(info)
                } else if (force) {
                    toast(getString(R.string.no_update))
                }
            }
        }.start()
    }

    private fun showUpdateDialog(info: UpdateInfo) {
        val message = buildString {
            append(getString(R.string.update_available_message, info.versionName))
            if (info.changelog.isNotBlank()) {
                append("\n\n")
                append(info.changelog)
            }
        }
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.update_available_title)
            .setMessage(message)
            .setPositiveButton(R.string.update_now) { _, _ -> startUpdate(info) }
        if (!info.mandatory) {
            builder.setNegativeButton(R.string.later, null)
        }
        builder.setCancelable(!info.mandatory).show()
    }

    private fun startUpdate(info: UpdateInfo) {
        if (!UpdateManager.canInstall(this)) {
            pendingUpdate = info
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.install_permission_title)
                .setMessage(R.string.install_permission_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.open_settings) { _, _ ->
                    UpdateManager.openInstallSettings(this)
                }
                .show()
            return
        }

        val progress = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.downloading_update)
            .setMessage(R.string.downloading_update_message)
            .setCancelable(false)
            .create()
        progress.show()

        Thread {
            try {
                val apk = UpdateManager.download(this, info) { percent ->
                    runOnUiThread {
                        if (progress.isShowing) {
                            progress.setMessage(
                                getString(R.string.downloading_update_progress, percent)
                            )
                        }
                    }
                }
                runOnUiThread {
                    progress.dismiss()
                    if (!isFinishing) {
                        try {
                            UpdateManager.install(this, apk)
                        } catch (error: Exception) {
                            toast(getString(R.string.update_failed))
                        }
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    progress.dismiss()
                    toast(getString(R.string.update_failed))
                }
            }
        }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentHandled = false
        handleIntent(intent)
    }

    override fun onDestroy() {
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NEW_NOTE = "new_note"
    }
}
