package com.altomedia.magicnotes

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.databinding.ActivityMainBinding
import com.altomedia.magicnotes.util.AccountDisabledException
import com.altomedia.magicnotes.util.AdsManager
import com.altomedia.magicnotes.util.AdminStore
import com.altomedia.magicnotes.util.AppLock
import com.altomedia.magicnotes.util.AuthManager
import com.altomedia.magicnotes.util.BackupManager
import com.altomedia.magicnotes.util.CloudStore
import com.altomedia.magicnotes.util.NoteImageStore
import com.altomedia.magicnotes.util.NoteTemplates
import com.altomedia.magicnotes.util.Reminders
import com.altomedia.magicnotes.util.RichText
import com.altomedia.magicnotes.util.TextImport
import com.altomedia.magicnotes.util.UpdateInfo
import com.altomedia.magicnotes.util.UpdateManager
import com.altomedia.magicnotes.util.applyEdgeToEdge
import com.altomedia.magicnotes.widget.MagicNoteWidgetProvider
import com.google.android.gms.common.SignInButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    private var lockPromptShowing = false
    private var intentHandled = false
    private var updateCheckInProgress = false
    private var pendingUpdate: UpdateInfo? = null
    private var cloudBusy = false
    private var adminPanelAutoOpened = false
    private var lastOwnerUid = ""

    private val editorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val deletedId = result.data?.getStringExtra(EditorActivity.EXTRA_DELETED_ID)
        if (result.resultCode == RESULT_OK && deletedId != null) {
            showUndoSnackbar(listOf(deletedId), getString(R.string.moved_to_trash))
        }
        loadNotes()
        if (deletedId == null) AdsManager.maybeShowInterstitial(this)
    }

    private val backupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val output = contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membuka file.")
            output.use { BackupManager.backup(this, database, it) }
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
                    val input = contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Tidak dapat membuka file.")
                    val count = input.use { BackupManager.restore(this, database, it) }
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
        AdsManager.initialize(this)
        AdsManager.loadBanner(
            binding.adBanner,
            onLoaded = {
                if (!isFinishing && !isDestroyed) {
                    binding.adBanner.isVisible = !selectMode
                }
            },
            onFailed = {
                if (!isFinishing && !isDestroyed) binding.adBanner.isVisible = false
            }
        )
        binding.mainRoot.isFocusableInTouchMode = true
        binding.mainRoot.requestFocus()

        database = NoteDatabase(this)
        lastOwnerUid = database.currentOwner()
        Reminders.ensureChannel(this)
        setupBrand()
        setupList()
        setupActions()
        setupSearch()
        setupBackHandling()
        updateAccountButton()
        binding.notesList.isVisible = false
        binding.emptyState.isVisible = false
        promptUnlockIfNeeded()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null || intentHandled) return
        when {
            intent.getStringExtra(EXTRA_OPEN_NOTE) != null -> {
                val noteId = intent.getStringExtra(EXTRA_OPEN_NOTE)
                intentHandled = true
                intent.removeExtra(EXTRA_OPEN_NOTE)
                if (noteId != null) openEditor(noteId)
            }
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
            loadAfterUnlock()
            handleIntent(intent)
            return
        }
        if (!AppLock.canAuthenticate(this)) {
            toast(getString(R.string.lock_unavailable))
            unlocked = true
            loadAfterUnlock()
            handleIntent(intent)
            return
        }
        if (lockPromptShowing) return
        lockPromptShowing = true
        AppLock.authenticate(
            this,
            onSuccess = {
                lockPromptShowing = false
                unlocked = true
                loadAfterUnlock()
                handleIntent(intent)
                if (!intentHandled) {
                    maybeCheckForUpdates(false)
                    maybeAutoOpenAdminPanel()
                }
            },
            onFailure = { message ->
                lockPromptShowing = false
                toast(message.ifBlank { getString(R.string.lock_failed) })
                finish()
            }
        )
    }

    private fun setupBrand() {
        val brand = SpannableString(getString(R.string.brand))
        val accentStart = brand.indexOf("Note").takeIf { it >= 0 } ?: 0
        brand.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(this, R.color.magicnote_purple)),
            accentStart,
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
        binding.btnNaskah.setOnClickListener { openNaskah() }
        binding.btnEmptyNew.setOnClickListener { createNote() }
        binding.btnEmptyTutorial.setOnClickListener { openTutorial() }
        binding.btnSelect.setOnClickListener { setSelectMode(!selectMode) }
        binding.btnCancelSelect.setOnClickListener { setSelectMode(false) }
        binding.btnSelectAll.setOnClickListener { toggleSelectAll() }
        binding.btnFilter.setOnClickListener { showFilterDialog() }
        binding.btnSort.setOnClickListener { showSortDialog() }
        binding.btnProfile.setOnClickListener { showAccountEntry() }
        binding.btnMore.setOnClickListener { showMoreDialog() }
        binding.btnEditSelected.setOnClickListener {
            if (filter == Filter.TRASH) {
                restoreSelected()
            } else {
                val id = selectedIds.firstOrNull() ?: return@setOnClickListener
                if (database.getById(id) == null) {
                    loadNotes()
                } else {
                    openEditor(id)
                }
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

    private fun loadAfterUnlock() {
        if (::database.isInitialized && database.currentOwner() != lastOwnerUid) {
            refreshForOwnerChange()
        } else {
            loadNotes()
        }
    }

    private fun loadNotes() {
        if (!unlocked) return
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
        val visibleIds = visibleNotes.mapTo(mutableSetOf()) { it.id }
        if (selectedIds.retainAll(visibleIds)) {
            adapter.selectedIds = selectedIds.toSet()
        }
        adapter.submitList(visibleNotes)
        binding.emptyState.isVisible = visibleNotes.isEmpty()
        binding.notesList.isVisible = visibleNotes.isNotEmpty()
        updateEmptyState()
        updateFilterUi()
        updateSelectionUi()
        MagicNoteWidgetProvider.refresh(this)
    }

    private fun refreshForOwnerChange() {
        lastOwnerUid = database.currentOwner()
        selectedIds.clear()
        setSelectMode(false)
        filter = Filter.ALL
        filterValue = ""
        query = ""
        binding.searchInput.setText("")
        Reminders.clearNotifications(this)
        updateAccountButton()
        loadNotes()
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
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        actions += getString(R.string.tutorial) to { openTutorial() }
        val user = CloudStore.user()
        actions += getString(R.string.account_profile_title) to { showAccountEntry() }
        if (user == null) {
            actions += getString(R.string.sign_in_google) to { showGoogleSignInDialog() }
        } else {
            actions += getString(R.string.cloud_logout) to { confirmCloudLogout() }
            if (AdminStore.isAdmin(user)) {
                actions += getString(R.string.admin_panel) to { openAdminPanel() }
            }
        }
        actions += getString(R.string.naskah_open) to { openNaskah() }
        actions += getString(R.string.backup) to {
            backupLauncher.launch("magicnote-backup-${stamp()}.zip")
        }
        actions += getString(R.string.restore_backup) to {
            restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
        }
        actions += getString(R.string.import_text) to {
            importLauncher.launch(
                arrayOf(
                    "text/plain",
                    "text/markdown",
                    "text/x-markdown",
                    "application/octet-stream"
                )
            )
        }
        actions += getString(R.string.template) to { showTemplateDialog() }
        if (BuildConfig.ENABLE_OTA) {
            actions += getString(R.string.update_check) to { maybeCheckForUpdates(true) }
        }
        actions += getString(
            if (AppLock.isEnabled(this)) R.string.app_lock_off else R.string.app_lock_on
        ) to { toggleAppLock() }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.more)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which ->
                actions[which].second()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun openTutorial() {
        startActivity(Intent(this, TutorialActivity::class.java))
    }

    private fun showAccountEntry() {
        if (CloudStore.user() == null) showGoogleSignInDialog() else showAccountDialog()
    }

    private fun updateAccountButton() {
        val signedIn = CloudStore.user() != null
        binding.btnProfile.setText(if (signedIn) R.string.profile else R.string.sign_in_short)
        binding.btnProfile.contentDescription = getString(
            if (signedIn) R.string.account_profile_description
            else R.string.account_sign_in_description
        )
        binding.btnProfile.setTextColor(
            ContextCompat.getColor(
                this,
                if (signedIn) R.color.magicnote_purple else R.color.magicnote_muted
            )
        )
    }

    private fun showAccountDialog() {
        val user = CloudStore.user() ?: run {
            showGoogleSignInDialog()
            return
        }
        val view = layoutInflater.inflate(R.layout.dialog_account_profile, null)
        val name = user.displayName?.trim().takeUnless { it.isNullOrBlank() }
            ?: getString(R.string.account_profile_name_fallback)
        val avatar = view.findViewById<TextView>(R.id.accountAvatar)
        val photo = view.findViewById<ImageView>(R.id.accountPhoto)
        avatar.text = name.take(1).uppercase(Locale.ROOT)
        view.findViewById<TextView>(R.id.accountName).text = name
        view.findViewById<TextView>(R.id.accountEmail).text =
            user.email ?: getString(R.string.account_profile_email_missing)
        user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let { photoUrl ->
            loadProfilePhoto(photo, avatar, photoUrl)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.account_profile_title)
            .setView(view)
            .setNegativeButton(R.string.close, null)
            .setPositiveButton(R.string.cloud_logout) { _, _ -> confirmCloudLogout() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
                .setTextColor(ContextCompat.getColor(this, R.color.magicnote_danger))
        }
        bindProfileLegalRows(view)
        dialog.show()
    }

    private fun loadProfilePhoto(photo: ImageView, fallback: TextView, photoUrl: String) {
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) { loadBitmap(photoUrl) } ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            photo.setImageBitmap(bitmap)
            photo.visibility = View.VISIBLE
            fallback.visibility = View.GONE
        }
    }

    private fun loadBitmap(photoUrl: String): Bitmap? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(photoUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "MagicNote/${BuildConfig.VERSION_NAME}")
            }
            if (connection.responseCode !in 200..299) return null
            val bitmap = connection.inputStream.use { BitmapFactory.decodeStream(it) } ?: return null
            val side = minOf(bitmap.width, bitmap.height)
            if (side <= 0) return null
            val square = Bitmap.createBitmap(
                bitmap,
                (bitmap.width - side) / 2,
                (bitmap.height - side) / 2,
                side,
                side
            )
            if (square !== bitmap) bitmap.recycle()
            val target = 256
            if (side <= target) {
                square
            } else {
                Bitmap.createScaledBitmap(square, target, target, true).also { square.recycle() }
            }
        } catch (error: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun bindProfileLegalRows(view: View) {
        view.findViewById<TextView>(R.id.profileAboutRow).setOnClickListener {
            showInfoDialog(
                R.string.profile_about,
                getString(
                    R.string.profile_about_body,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE
                )
            )
        }
        view.findViewById<TextView>(R.id.profilePrivacyRow).setOnClickListener {
            showInfoDialog(R.string.profile_privacy, getString(R.string.profile_privacy_body))
        }
        view.findViewById<TextView>(R.id.profileDisclaimerRow).setOnClickListener {
            showInfoDialog(R.string.profile_disclaimer, getString(R.string.profile_disclaimer_body))
        }
        view.findViewById<TextView>(R.id.profileTermsRow).setOnClickListener {
            showInfoDialog(R.string.profile_terms, getString(R.string.profile_terms_body))
        }
    }

    private fun showInfoDialog(titleRes: Int, message: CharSequence) {
        MaterialAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setMessage(message)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun showGoogleSignInDialog() {
        if (CloudStore.user() != null) {
            showAccountDialog()
            return
        }
        val view = layoutInflater.inflate(R.layout.dialog_google_sign_in, null)
        bindProfileLegalRows(view)
        val dialog = MaterialAlertDialogBuilder(this)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .create()
        val button = view.findViewById<SignInButton>(R.id.googleSignInButton)
        button.setSize(SignInButton.SIZE_STANDARD)
        button.setColorScheme(SignInButton.COLOR_LIGHT)
        button.setOnClickListener {
            dialog.dismiss()
            signInGoogle()
        }
        dialog.show()
    }

    private fun signInGoogle() {
        if (cloudBusy) return
        cloudBusy = true
        toast(getString(R.string.cloud_signing_in))
        lifecycleScope.launch {
            var signedIn = false
            try {
                val user = AuthManager.signIn(this@MainActivity)
                val profile = withContext(Dispatchers.IO) {
                    CloudStore.ensureProfile(database)
                    database.claimLocalNotes()
                    CloudStore.ensureProfile(database)
                }
                toast(
                    getString(
                        R.string.cloud_login_success,
                        profile.email ?: user.email ?: ""
                    )
                )
                signedIn = true
                refreshForOwnerChange()
            } catch (error: AccountDisabledException) {
                handleDisabledAccount()
            } catch (error: Exception) {
                toast(AuthManager.message(error))
            } finally {
                cloudBusy = false
            }
            if (signedIn && AdminStore.isAdmin(CloudStore.user())) {
                openAdminPanel()
            }
        }
    }

    private fun confirmCloudLogout() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cloud_logout_confirm_title)
            .setMessage(R.string.cloud_logout_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.cloud_logout) { _, _ ->
                AuthManager.signOut()
                adminPanelAutoOpened = false
                refreshForOwnerChange()
                toast(getString(R.string.cloud_logged_out))
            }
            .show()
    }

    private fun handleDisabledAccount() {
        AuthManager.signOut()
        adminPanelAutoOpened = false
        refreshForOwnerChange()
        toast(getString(R.string.cloud_account_disabled))
    }

    private fun syncAccountInBackground() {
        if (!CloudStore.isSignedIn() || cloudBusy) return
        cloudBusy = true
        lifecycleScope.launch {
            try {
                val claimed = withContext(Dispatchers.IO) {
                    CloudStore.ensureProfile(database)
                    val count = database.claimLocalNotes()
                    if (count > 0) CloudStore.ensureProfile(database)
                    count
                }
                if (claimed > 0) loadNotes()
            } catch (error: AccountDisabledException) {
                handleDisabledAccount()
            } catch (error: Exception) {
                // Retry on the next resume; do not interrupt local editing.
            } finally {
                cloudBusy = false
            }
        }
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

        leaveTrashForNewNote()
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
        leaveTrashForNewNote()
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
        leaveTrashForNewNote()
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
        leaveTrashForNewNote()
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

    private fun leaveTrashForNewNote() {
        if (filter == Filter.TRASH) {
            filter = Filter.ALL
            filterValue = ""
        }
    }

    private fun openNaskah() {
        startActivity(Intent(this, NaskahActivity::class.java))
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
        binding.adBanner.isVisible = !enabled && AdsManager.isBannerLoaded()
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
                cancelReminders(ids)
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
                cancelReminders(ids)
                NoteImageStore.cleanup(this, database)
                setSelectMode(false)
                loadNotes()
            }
            .show()
    }

    private fun restoreSelected() {
        if (selectedIds.isEmpty()) return
        val ids = selectedIds.toList()
        restoreWithReminders(ids)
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
                    restoreWithReminders(listOf(note.id))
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
                Reminders.cancel(this, note.id)
                NoteImageStore.cleanup(this, database)
                loadNotes()
            }
            .show()
    }

    private fun showUndoSnackbar(ids: List<String>, message: String) {
        Snackbar.make(binding.mainRoot, message, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) {
                restoreWithReminders(ids)
                loadNotes()
                toast(getString(R.string.restored))
            }
            .show()
    }

    private fun cancelReminders(ids: Collection<String>) {
        ids.forEach { Reminders.cancel(this, it) }
    }

    private fun restoreWithReminders(ids: Collection<String>) {
        database.restoreMany(ids)
        ids.forEach { id ->
            database.getById(id)?.let { Reminders.schedule(this, it) }
        }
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
        if (!::binding.isInitialized) return
        binding.adBanner.resume()
        if (unlocked && ::database.isInitialized &&
            database.currentOwner() != lastOwnerUid
        ) {
            refreshForOwnerChange()
        } else if (unlocked && ::database.isInitialized) {
            loadNotes()
        }
        updateAccountButton()
        if (unlocked || !AppLock.isEnabled(this)) {
            pendingUpdate?.let { info ->
                if (UpdateManager.canInstall(this)) {
                    pendingUpdate = null
                    startUpdate(info)
                }
            }
            maybeCheckForUpdates(false)
            syncAccountInBackground()
            maybeAutoOpenAdminPanel()
        }
    }

    private fun maybeAutoOpenAdminPanel() {
        if (adminPanelAutoOpened) return
        if (!AdminStore.isAdmin(CloudStore.user())) return
        openAdminPanel()
    }

    private fun openAdminPanel() {
        if (!AdminStore.isAdmin(CloudStore.user())) {
            toast(getString(R.string.admin_admin_only))
            return
        }
        adminPanelAutoOpened = true
        startActivity(Intent(this, AdminActivity::class.java))
    }

    private fun maybeCheckForUpdates(force: Boolean) {
        if (!BuildConfig.ENABLE_OTA) return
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
        if (AppLock.isEnabled(this) && !unlocked) {
            promptUnlockIfNeeded()
            return
        }
        handleIntent(intent)
    }

    override fun onPause() {
        if (::binding.isInitialized) binding.adBanner.pause()
        super.onPause()
    }

    override fun onDestroy() {
        if (::binding.isInitialized) binding.adBanner.destroy()
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NEW_NOTE = "new_note"
        const val EXTRA_OPEN_NOTE = "open_note"
    }
}
