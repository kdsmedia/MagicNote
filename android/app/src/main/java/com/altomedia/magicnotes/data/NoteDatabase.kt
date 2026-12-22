package com.altomedia.magicnotes.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class NoteDatabase(
    context: Context,
    private val fixedOwnerUid: String? = null
) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    fun currentOwner(): String = fixedOwnerUid ?: NoteOwner.current()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id TEXT PRIMARY KEY NOT NULL,
                owner_uid TEXT NOT NULL DEFAULT '',
                title TEXT NOT NULL,
                content_json TEXT NOT NULL,
                plain_text TEXT NOT NULL,
                bg_color TEXT NOT NULL,
                bg_pattern TEXT NOT NULL,
                font TEXT NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                folder TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '',
                deleted_at INTEGER,
                reminder_at INTEGER,
                is_private INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_notes_owner ON $TABLE(owner_uid)")
        db.execSQL("CREATE INDEX idx_notes_updated ON $TABLE(updated_at)")
        db.execSQL("CREATE INDEX idx_notes_folder ON $TABLE(folder)")
        db.execSQL("CREATE INDEX idx_notes_deleted ON $TABLE(deleted_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            addColumnIfMissing(db, "folder", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "tags", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "deleted_at", "INTEGER")
            addColumnIfMissing(db, "reminder_at", "INTEGER")
            addColumnIfMissing(db, "is_private", "INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            addColumnIfMissing(db, "owner_uid", "TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                "UPDATE $TABLE SET owner_uid = ? WHERE owner_uid = ''",
                arrayOf(currentOwner())
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_notes_owner ON $TABLE(owner_uid)")
        }
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, name: String, definition: String) {
        val exists = db.rawQuery("PRAGMA table_info($TABLE)", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(cursor.getColumnIndexOrThrow("name")) == name) {
                    found = true
                    break
                }
            }
            found
        }
        if (!exists) db.execSQL("ALTER TABLE $TABLE ADD COLUMN $name $definition")
    }

    fun getAll(): List<Note> = queryNotes(onlyDeleted = false, includeDeleted = false)

    fun getAllIncludingDeleted(): List<Note> = queryNotes(includeDeleted = true)

    fun getAllContentJsonAnyOwner(): List<String> {
        val contents = mutableListOf<String>()
        readableDatabase.query(
            TABLE,
            arrayOf("content_json"),
            null,
            null,
            null,
            null,
            null
        ).use { cursor ->
            while (cursor.moveToNext()) contents.add(cursor.getString(0))
        }
        return contents
    }

    fun getSummaries(
        query: String,
        onlyDeleted: Boolean = false,
        includeDeleted: Boolean = false,
        folder: String? = null,
        tag: String? = null,
        pinnedOnly: Boolean = false,
        sort: String = SORT_UPDATED_DESC
    ): List<Note> {
        val normalized = query.trim()
        val clauses = mutableListOf("owner_uid = ?")
        val args = mutableListOf(currentOwner())

        when {
            onlyDeleted -> clauses += "deleted_at IS NOT NULL"
            includeDeleted -> Unit
            else -> clauses += "deleted_at IS NULL"
        }
        if (pinnedOnly) clauses += "pinned = 1"
        if (!folder.isNullOrBlank()) {
            clauses += "folder = ?"
            args += folder
        }
        if (!tag.isNullOrBlank()) {
            clauses += "(',' || tags || ',') LIKE ? ESCAPE '\\'"
            args += "%,${escapeLike(tag)},%"
        }
        if (normalized.isNotEmpty()) {
            val like = "%${escapeLike(normalized)}%"
            clauses += "(title LIKE ? ESCAPE '\\' OR plain_text LIKE ? ESCAPE '\\' " +
                "OR tags LIKE ? ESCAPE '\\' OR folder LIKE ? ESCAPE '\\')"
            repeat(4) { args += like }
        }

        val notes = mutableListOf<Note>()
        readableDatabase.query(
            TABLE,
            SUMMARY_COLUMNS,
            clauses.takeIf { it.isNotEmpty() }?.joinToString(" AND "),
            args.takeIf { it.isNotEmpty() }?.toTypedArray(),
            null,
            null,
            sortClause(sort)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                notes.add(cursor.toNote(summary = true))
            }
        }
        return notes
    }

    fun getFolders(): List<String> {
        val folders = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT DISTINCT folder FROM $TABLE WHERE owner_uid = ? " +
                "AND deleted_at IS NULL AND folder != '' ORDER BY folder COLLATE NOCASE",
            arrayOf(currentOwner())
        ).use { cursor ->
            while (cursor.moveToNext()) folders.add(cursor.getString(0))
        }
        return folders
    }

    fun getTags(): List<String> {
        val tags = linkedMapOf<String, String>()
        readableDatabase.query(
            TABLE,
            arrayOf("tags"),
            "owner_uid = ? AND deleted_at IS NULL AND tags != ''",
            arrayOf(currentOwner()),
            null,
            null,
            "updated_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                cursor.getString(0).split(',').forEach { raw ->
                    val tag = raw.trim().removePrefix("#").trim()
                    if (tag.isNotBlank() && !tags.containsKey(tag.lowercase())) {
                        tags[tag.lowercase()] = tag
                    }
                }
            }
        }
        return tags.values.sortedBy { it.lowercase() }
    }

    fun getById(id: String, includeDeleted: Boolean = false): Note? {
        val selection = if (includeDeleted) {
            "id = ? AND owner_uid = ?"
        } else {
            "id = ? AND owner_uid = ? AND deleted_at IS NULL"
        }
        readableDatabase.query(
            TABLE,
            COLUMNS,
            selection,
            arrayOf(id, currentOwner()),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toNote() else null
        }
    }

    fun claimLocalNotes(): Int {
        val owner = currentOwner()
        if (owner == NoteOwner.LOCAL) return 0
        val values = ContentValues().apply { put("owner_uid", owner) }
        return writableDatabase.update(
            TABLE,
            values,
            "owner_uid = ?",
            arrayOf(NoteOwner.LOCAL)
        )
    }

    fun insert(note: Note) {
        writableDatabase.insertOrThrow(TABLE, null, note.toValues(currentOwner()))
    }

    fun hasIdAnyOwner(id: String): Boolean = readableDatabase.query(
        TABLE,
        arrayOf("id"),
        "id = ?",
        arrayOf(id),
        null,
        null,
        null,
        "1"
    ).use { it.moveToFirst() }

    fun update(note: Note): Boolean {
        return writableDatabase.update(
            TABLE,
            note.toValues(currentOwner()),
            "id = ? AND owner_uid = ?",
            arrayOf(note.id, currentOwner())
        ) > 0
    }

    fun delete(id: String) {
        writableDatabase.delete(TABLE, "id = ? AND owner_uid = ?", arrayOf(id, currentOwner()))
    }

    fun deleteMany(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val placeholders = ids.joinToString(",") { "?" }
        writableDatabase.delete(
            TABLE,
            "owner_uid = ? AND id IN ($placeholders)",
            (listOf(currentOwner()) + ids).toTypedArray()
        )
    }

    fun trash(id: String, whenTime: Long = System.currentTimeMillis()) {
        val values = ContentValues().apply {
            put("deleted_at", whenTime)
        }
        writableDatabase.update(
            TABLE,
            values,
            "id = ? AND owner_uid = ?",
            arrayOf(id, currentOwner())
        )
    }

    fun trashMany(ids: Collection<String>, whenTime: Long = System.currentTimeMillis()) {
        if (ids.isEmpty()) return
        val values = ContentValues().apply {
            put("deleted_at", whenTime)
        }
        val placeholders = ids.joinToString(",") { "?" }
        writableDatabase.update(
            TABLE,
            values,
            "owner_uid = ? AND id IN ($placeholders)",
            (listOf(currentOwner()) + ids).toTypedArray()
        )
    }

    fun restore(id: String) {
        val values = ContentValues().apply {
            putNull("deleted_at")
        }
        writableDatabase.update(
            TABLE,
            values,
            "id = ? AND owner_uid = ?",
            arrayOf(id, currentOwner())
        )
    }

    fun restoreMany(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val values = ContentValues().apply {
            putNull("deleted_at")
        }
        val placeholders = ids.joinToString(",") { "?" }
        writableDatabase.update(
            TABLE,
            values,
            "owner_uid = ? AND id IN ($placeholders)",
            (listOf(currentOwner()) + ids).toTypedArray()
        )
    }

    fun setPinned(id: String, pinned: Boolean) {
        val values = ContentValues().apply {
            put("pinned", if (pinned) 1 else 0)
        }
        writableDatabase.update(
            TABLE,
            values,
            "id = ? AND owner_uid = ?",
            arrayOf(id, currentOwner())
        )
    }

    fun setReminder(id: String, reminderAt: Long?) {
        val values = ContentValues().apply {
            if (reminderAt == null) putNull("reminder_at") else put("reminder_at", reminderAt)
        }
        writableDatabase.update(
            TABLE,
            values,
            "id = ? AND owner_uid = ?",
            arrayOf(id, currentOwner())
        )
    }

    private fun queryNotes(
        onlyDeleted: Boolean = false,
        includeDeleted: Boolean = false
    ): List<Note> {
        val selection = when {
            onlyDeleted -> "owner_uid = ? AND deleted_at IS NOT NULL"
            includeDeleted -> "owner_uid = ?"
            else -> "owner_uid = ? AND deleted_at IS NULL"
        }
        val notes = mutableListOf<Note>()
        readableDatabase.query(
            TABLE,
            COLUMNS,
            selection,
            arrayOf(currentOwner()),
            null,
            null,
            "pinned DESC, updated_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) notes.add(cursor.toNote())
        }
        return notes
    }

    private fun sortClause(sort: String): String = when (sort) {
        SORT_UPDATED_ASC -> "updated_at ASC"
        SORT_TITLE_ASC -> "title COLLATE NOCASE ASC, updated_at DESC"
        SORT_TITLE_DESC -> "title COLLATE NOCASE DESC, updated_at DESC"
        else -> "pinned DESC, updated_at DESC"
    }

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun Note.toValues(ownerUid: String): ContentValues = ContentValues().apply {
        put("id", id)
        put("owner_uid", ownerUid)
        put("title", title)
        put("content_json", contentJson)
        put("plain_text", plainText)
        put("bg_color", bgColor)
        put("bg_pattern", bgPattern)
        put("font", font)
        put("pinned", if (pinned) 1 else 0)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
        put("folder", folder)
        put("tags", tags)
        if (deletedAt == null) putNull("deleted_at") else put("deleted_at", deletedAt)
        if (reminderAt == null) putNull("reminder_at") else put("reminder_at", reminderAt)
        put("is_private", if (isPrivate) 1 else 0)
    }

    private fun Cursor.toNote(summary: Boolean = false): Note = Note(
        id = getString(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        contentJson = if (summary) "" else getString(getColumnIndexOrThrow("content_json")),
        plainText = getString(getColumnIndexOrThrow("plain_text")),
        bgColor = getString(getColumnIndexOrThrow("bg_color")),
        bgPattern = getString(getColumnIndexOrThrow("bg_pattern")),
        font = getString(getColumnIndexOrThrow("font")),
        pinned = getInt(getColumnIndexOrThrow("pinned")) == 1,
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
        folder = getString(getColumnIndexOrThrow("folder")),
        tags = getString(getColumnIndexOrThrow("tags")),
        deletedAt = getLongOrNull("deleted_at"),
        reminderAt = getLongOrNull("reminder_at"),
        isPrivate = getInt(getColumnIndexOrThrow("is_private")) == 1
    )

    private fun Cursor.getLongOrNull(column: String): Long? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getLong(index)
    }

    companion object {
        const val SORT_UPDATED_DESC = "updated_desc"
        const val SORT_UPDATED_ASC = "updated_asc"
        const val SORT_TITLE_ASC = "title_asc"
        const val SORT_TITLE_DESC = "title_desc"

        private const val DATABASE_NAME = "magicnote.db"
        private const val DATABASE_VERSION = 3
        private const val TABLE = "notes"
        private val COLUMNS = arrayOf(
            "id", "title", "content_json", "plain_text", "bg_color",
            "bg_pattern", "font", "pinned", "created_at", "updated_at",
            "folder", "tags", "deleted_at", "reminder_at", "is_private"
        )
        private val SUMMARY_COLUMNS = arrayOf(
            "id", "title", "substr(plain_text, 1, 240) AS plain_text", "bg_color",
            "bg_pattern", "font", "pinned", "created_at", "updated_at",
            "folder", "tags", "deleted_at", "reminder_at", "is_private"
        )
    }
}
