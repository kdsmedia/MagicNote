package com.altomedia.magicnote

import android.content.Intent
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.altomedia.magicnote.data.Note
import com.altomedia.magicnote.data.NoteDatabase
import com.altomedia.magicnote.databinding.ActivityMainBinding
import com.altomedia.magicnote.util.applyEdgeToEdge
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.UUID

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var database: NoteDatabase
    private lateinit var adapter: NoteAdapter

    private val selectedIds = linkedSetOf<String>()
    private var selectMode = false
    private var query = ""
    private var visibleNotes: List<Note> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEdgeToEdge(binding.root)
        binding.mainRoot.isFocusableInTouchMode = true
        binding.mainRoot.requestFocus()

        database = NoteDatabase(this)
        setupBrand()
        setupList()
        setupActions()
        setupSearch()
        setupBackHandling()
        loadNotes()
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
                if (selectMode) toggleSelection(note.id) else openEditor(note.id)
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
        binding.btnEditSelected.setOnClickListener {
            selectedIds.firstOrNull()?.let { openEditor(it) }
        }
        binding.btnDeleteSelected.setOnClickListener { confirmDeleteSelected() }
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
                if (selectMode) {
                    setSelectMode(false)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun loadNotes() {
        visibleNotes = database.getSummaries(query)
        adapter.submitList(visibleNotes)
        binding.emptyState.isVisible = visibleNotes.isEmpty()
        binding.notesList.isVisible = visibleNotes.isNotEmpty()
        binding.emptyTitle.setText(
            if (query.isBlank()) R.string.empty_title else R.string.empty_search_title
        )
        binding.emptyText.setText(
            if (query.isBlank()) R.string.empty_text else R.string.empty_search_text
        )
        binding.btnEmptyNew.isVisible = query.isBlank()
        updateSelectionUi()
    }

    private fun createNote() {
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
            updatedAt = now
        )
        database.insert(note)
        openEditor(note.id)
    }

    private fun openEditor(id: String) {
        startActivity(
            Intent(this, EditorActivity::class.java)
                .putExtra(EditorActivity.EXTRA_NOTE_ID, id)
        )
    }

    private fun togglePin(note: Note) {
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
        binding.btnEditSelected.isEnabled = selectedIds.size == 1
        binding.btnDeleteSelected.isEnabled = selectedIds.isNotEmpty()
        binding.btnEditSelected.alpha = if (selectedIds.size == 1) 1f else 0.38f
        binding.btnDeleteSelected.alpha = if (selectedIds.isNotEmpty()) 1f else 0.38f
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

    private fun confirmDeleteSelected() {
        if (selectedIds.isEmpty()) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_selected_title)
            .setMessage(getString(R.string.delete_selected_message, selectedIds.size))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                database.deleteMany(selectedIds.toList())
                setSelectMode(false)
                loadNotes()
            }
            .show()
    }

    private fun hideKeyboard() {
        val manager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        manager.hideSoftInputFromWindow(binding.searchInput.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        if (::database.isInitialized) loadNotes()
    }

    override fun onDestroy() {
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }
}
