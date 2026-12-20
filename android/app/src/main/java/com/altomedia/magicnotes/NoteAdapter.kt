package com.altomedia.magicnotes

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.databinding.ItemNoteBinding
import com.altomedia.magicnotes.util.Papers
import com.altomedia.magicnotes.util.TagUtils
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class NoteAdapter(
    private val onClick: (Note) -> Unit,
    private val onLongClick: (Note) -> Unit,
    private val onCheck: (Note) -> Unit,
    private val onPin: (Note) -> Unit
) : ListAdapter<Note, NoteAdapter.NoteViewHolder>(Diff) {

    var selectMode: Boolean = false
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    var selectedIds: Set<String> = emptySet()
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    private val dateFormat: DateFormat =
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale("id", "ID"))

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        val binding = ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NoteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class NoteViewHolder(private val binding: ItemNoteBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(note: Note) {
            val context = binding.root.context
            val selected = selectMode && selectedIds.contains(note.id)
            val density = binding.root.resources.displayMetrics.density

            binding.title.text = note.title.ifBlank { context.getString(R.string.untitled) }
            binding.preview.text = note.plainText
                .replace('\n', ' ')
                .trim()
                .ifBlank { context.getString(R.string.empty_note) }
            val folderTag = listOfNotNull(
                note.folder.takeIf { it.isNotBlank() },
                TagUtils.display(note.tags).takeIf { it.isNotBlank() },
                note.reminderAt
                    ?.takeIf { it > System.currentTimeMillis() }
                    ?.let { "⏰ " + dateFormat.format(Date(it)) }
            ).joinToString(" · ")
            val deletedAt = note.deletedAt
            binding.date.text = when {
                deletedAt != null -> context.getString(
                    R.string.trash_date,
                    dateFormat.format(Date(deletedAt))
                )
                folderTag.isBlank() -> dateFormat.format(Date(note.updatedAt))
                else -> "${dateFormat.format(Date(note.updatedAt))} · $folderTag"
            }
            binding.colorStrip.setBackgroundColor(Papers.color(note.bgColor).color)

            binding.btnPin.isVisible = !selectMode && note.deletedAt == null
            binding.checkbox.isVisible = selectMode
            binding.checkbox.isChecked = selectedIds.contains(note.id)
            binding.noteCard.alpha = if (deletedAt != null) 0.82f else 1f

            binding.noteCard.strokeColor = ContextCompat.getColor(
                context,
                if (selected) R.color.magicnote_purple else R.color.magicnote_line
            )
            binding.noteCard.strokeWidth = ((if (selected) 2 else 1) * density).toInt()

            val pinColor = ContextCompat.getColor(
                context,
                if (note.pinned) R.color.magicnote_purple else R.color.magicnote_muted
            )
            binding.btnPin.imageTintList = ColorStateList.valueOf(pinColor)
            binding.btnPin.contentDescription = context.getString(
                if (note.pinned) R.string.unpin_description else R.string.pin_description
            )

            binding.noteCard.setOnClickListener { onClick(note) }
            binding.noteCard.setOnLongClickListener {
                onLongClick(note)
                true
            }
            binding.checkbox.setOnClickListener { onCheck(note) }
            binding.btnPin.setOnClickListener { onPin(note) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Note>() {
        override fun areItemsTheSame(oldItem: Note, newItem: Note): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Note, newItem: Note): Boolean =
            oldItem == newItem
    }
}
