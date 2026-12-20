package com.altomedia.magicnote.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class NoteDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                content_json TEXT NOT NULL,
                plain_text TEXT NOT NULL,
                bg_color TEXT NOT NULL,
                bg_pattern TEXT NOT NULL,
                font TEXT NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_notes_updated ON $TABLE(updated_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE")
        onCreate(db)
    }

    fun getAll(): List<Note> {
        val notes = mutableListOf<Note>()
        readableDatabase.query(
            TABLE,
            COLUMNS,
            null,
            null,
            null,
            null,
            "pinned DESC, updated_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                notes.add(cursor.toNote())
            }
        }
        return notes
    }

    fun getSummaries(query: String): List<Note> {
        val normalized = query.trim()
        val selection = if (normalized.isEmpty()) null else "title LIKE ? OR plain_text LIKE ?"
        val args = if (normalized.isEmpty()) {
            null
        } else {
            arrayOf("%$normalized%", "%$normalized%")
        }
        val notes = mutableListOf<Note>()
        readableDatabase.query(
            TABLE,
            SUMMARY_COLUMNS,
            selection,
            args,
            null,
            null,
            "pinned DESC, updated_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                notes.add(cursor.toNote(summary = true))
            }
        }
        return notes
    }

    fun getById(id: String): Note? {
        readableDatabase.query(
            TABLE,
            COLUMNS,
            "id = ?",
            arrayOf(id),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toNote() else null
        }
    }

    fun insert(note: Note) {
        writableDatabase.insertOrThrow(TABLE, null, note.toValues())
    }

    fun update(note: Note): Boolean {
        return writableDatabase.update(
            TABLE,
            note.toValues(),
            "id = ?",
            arrayOf(note.id)
        ) > 0
    }

    fun delete(id: String) {
        writableDatabase.delete(TABLE, "id = ?", arrayOf(id))
    }

    fun deleteMany(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val placeholders = ids.joinToString(",") { "?" }
        writableDatabase.delete(TABLE, "id IN ($placeholders)", ids.toTypedArray())
    }

    fun setPinned(id: String, pinned: Boolean) {
        val values = ContentValues().apply {
            put("pinned", if (pinned) 1 else 0)
        }
        writableDatabase.update(TABLE, values, "id = ?", arrayOf(id))
    }

    private fun Note.toValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("title", title)
        put("content_json", contentJson)
        put("plain_text", plainText)
        put("bg_color", bgColor)
        put("bg_pattern", bgPattern)
        put("font", font)
        put("pinned", if (pinned) 1 else 0)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
    }

    private fun android.database.Cursor.toNote(summary: Boolean = false): Note = Note(
        id = getString(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        contentJson = if (summary) "" else getString(getColumnIndexOrThrow("content_json")),
        plainText = getString(getColumnIndexOrThrow("plain_text")),
        bgColor = getString(getColumnIndexOrThrow("bg_color")),
        bgPattern = getString(getColumnIndexOrThrow("bg_pattern")),
        font = getString(getColumnIndexOrThrow("font")),
        pinned = getInt(getColumnIndexOrThrow("pinned")) == 1,
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = getLong(getColumnIndexOrThrow("updated_at"))
    )

    companion object {
        private const val DATABASE_NAME = "magicnote.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE = "notes"
        private val COLUMNS = arrayOf(
            "id", "title", "content_json", "plain_text", "bg_color",
            "bg_pattern", "font", "pinned", "created_at", "updated_at"
        )
        private val SUMMARY_COLUMNS = arrayOf(
            "id", "title", "substr(plain_text, 1, 240) AS plain_text", "bg_color",
            "bg_pattern", "font", "pinned", "created_at", "updated_at"
        )
    }
}
