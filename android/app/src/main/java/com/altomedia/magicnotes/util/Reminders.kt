package com.altomedia.magicnotes.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.altomedia.magicnotes.MainActivity
import com.altomedia.magicnotes.R
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteOwner
import java.util.concurrent.TimeUnit

object Reminders {
    const val CHANNEL_ID = "magicnote_reminders"
    private const val CHANNEL_NAME = "Pengingat MagicNote"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pengingat catatan MagicNote"
            }
        )
    }

    fun schedule(context: Context, note: Note) {
        cancel(context, note.id)
        val at = note.reminderAt ?: return
        val delay = at - System.currentTimeMillis()
        if (delay <= 0) return
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    ReminderWorker.KEY_NOTE_ID to note.id,
                    ReminderWorker.KEY_OWNER_UID to NoteOwner.current()
                )
            )
            .addTag(tag(note.id))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            tag(note.id),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, noteId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(tag(noteId))
    }

    fun clearNotifications(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancelAll()
    }

    fun show(context: Context, note: Note) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_NOTE, note.id)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        val pending = PendingIntent.getActivity(
            context,
            note.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val privateReminder = AppLock.isEnabled(context)
        val title = if (privateReminder) {
            context.getString(R.string.reminder_private_title)
        } else {
            note.title.ifBlank { context.getString(R.string.untitled) }
        }
        val body = if (privateReminder) {
            context.getString(R.string.reminder_private_body)
        } else {
            note.plainText.replace('\n', ' ').trim()
                .ifBlank { context.getString(R.string.empty_note) }
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sparkles)
            .setContentTitle(title)
            .setContentText(body.take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.take(500)))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(note.id.hashCode(), notification)
    }

    private fun tag(noteId: String): String = "magicnote-reminder-$noteId"
}
