package com.altomedia.magicnotes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.altomedia.magicnotes.MainActivity
import com.altomedia.magicnotes.R
import com.altomedia.magicnotes.data.NoteDatabase
import com.altomedia.magicnotes.util.AppLock

class MagicNoteWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
    }

    companion object {
        private val NOTE_ROWS = intArrayOf(
            R.id.widget_note_1,
            R.id.widget_note_2,
            R.id.widget_note_3
        )

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(context, MagicNoteWidgetProvider::class.java)
            )
            ids.forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val locked = AppLock.isEnabled(context)
            val database = NoteDatabase(context)
            val notes = if (locked) emptyList() else database.getSummaries(
                "",
                sort = NoteDatabase.SORT_UPDATED_DESC
            ).take(NOTE_ROWS.size)
            database.close()

            val views = RemoteViews(context.packageName, R.layout.widget_magicnote)
            views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_name))
            views.setTextViewText(
                R.id.widget_empty,
                context.getString(if (locked) R.string.widget_locked else R.string.widget_empty)
            )
            views.setViewVisibility(
                R.id.widget_empty,
                if (notes.isEmpty()) View.VISIBLE else View.GONE
            )

            NOTE_ROWS.forEachIndexed { index, rowId ->
                val note = notes.getOrNull(index)
                if (note == null) {
                    views.setViewVisibility(rowId, View.GONE)
                } else {
                    views.setViewVisibility(rowId, View.VISIBLE)
                    views.setTextViewText(
                        rowId,
                        note.title.ifBlank { context.getString(R.string.untitled) }
                    )
                    val intent = Intent(context, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_OPEN_NOTE, note.id)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    views.setOnClickPendingIntent(
                        rowId,
                        PendingIntent.getActivity(
                            context,
                            note.id.hashCode(),
                            intent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
            }

            val newIntent = Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_NEW_NOTE, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            views.setOnClickPendingIntent(
                R.id.widget_new,
                PendingIntent.getActivity(
                    context,
                    991,
                    newIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            manager.updateAppWidget(widgetId, views)
        }
    }
}
