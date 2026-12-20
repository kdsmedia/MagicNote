package com.altomedia.magicnotes.util

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.altomedia.magicnotes.data.NoteDatabase

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {
    override fun doWork(): Result {
        val noteId = inputData.getString(KEY_NOTE_ID) ?: return Result.success()
        val database = NoteDatabase(applicationContext)
        val note = database.getById(noteId)
        database.close()
        if (note == null || note.deletedAt != null || note.reminderAt == null) {
            return Result.success()
        }
        Reminders.show(applicationContext, note)
        return Result.success()
    }

    companion object {
        const val KEY_NOTE_ID = "note_id"
    }
}
