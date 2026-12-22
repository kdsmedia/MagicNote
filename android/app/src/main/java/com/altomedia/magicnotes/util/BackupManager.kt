package com.altomedia.magicnotes.util

import android.content.Context
import com.altomedia.magicnotes.data.Note
import com.altomedia.magicnotes.data.NoteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupManager {
    private const val NOTES_ENTRY = "notes.json"
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val IMAGE_PREFIX = "images/"

    fun backup(context: Context, database: NoteDatabase, output: OutputStream) {
        val notes = database.getAllIncludingDeleted()
        val imagesDir = File(context.filesDir, "images")
        val referencedImages = referencedImageNames(notes)
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            writeEntry(
                zip,
                MANIFEST_ENTRY,
                JSONObject()
                    .put("version", 1)
                    .put("exported_at", System.currentTimeMillis())
                    .toString()
            )
            val array = JSONArray()
            notes.forEach { array.put(it.toJson()) }
            writeEntry(zip, NOTES_ENTRY, array.toString())

            imagesDir.listFiles()
                ?.filter { it.isFile && it.name in referencedImages }
                ?.forEach { file ->
                    zip.putNextEntry(ZipEntry("$IMAGE_PREFIX${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
        }
    }

    private fun referencedImageNames(notes: List<Note>): Set<String> {
        val names = mutableSetOf<String>()
        notes.forEach { note ->
            try {
                val runs = JSONObject(note.contentJson).optJSONArray("runs") ?: return@forEach
                for (index in 0 until runs.length()) {
                    val run = runs.optJSONObject(index) ?: continue
                    if (run.optString("type") != "image") continue
                    val path = run.optString("path")
                    if (path.isNotBlank()) names.add(File(path).name)
                }
            } catch (error: Exception) {
                // Ignore malformed content and keep the rest of the backup usable.
            }
        }
        return names
    }

    fun restore(context: Context, database: NoteDatabase, input: InputStream): Int {
        val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
        var notesJson: String? = null

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.isDirectory -> Unit
                    entry.name == NOTES_ENTRY -> {
                        notesJson = zip.readBytes().toString(Charsets.UTF_8)
                    }
                    entry.name.startsWith(IMAGE_PREFIX) -> {
                        val fileName = File(entry.name).name
                        if (fileName.isNotBlank()) {
                            File(imagesDir, fileName).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        val array = JSONArray(notesJson ?: return 0)
        var restored = 0
        for (index in 0 until array.length()) {
            val json = array.optJSONObject(index) ?: continue
            val note = json.toNote(imagesDir) ?: continue
            val restoredNote = if (database.getById(note.id, includeDeleted = true) == null) {
                if (database.hasIdAnyOwner(note.id)) {
                    note.copy(id = UUID.randomUUID().toString())
                } else {
                    note
                }.also(database::insert)
            } else {
                note.also { database.update(it) }
            }
            if (restoredNote.deletedAt == null && restoredNote.reminderAt != null) {
                Reminders.schedule(context, restoredNote)
            }
            restored++
        }
        return restored
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, value: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(value.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun Note.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("content_json", contentJson)
        put("plain_text", plainText)
        put("bg_color", bgColor)
        put("bg_pattern", bgPattern)
        put("font", font)
        put("pinned", pinned)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
        put("folder", folder)
        put("tags", tags)
        put("deleted_at", deletedAt ?: JSONObject.NULL)
        put("reminder_at", reminderAt ?: JSONObject.NULL)
        put("is_private", isPrivate)
    }

    private fun JSONObject.toNote(imagesDir: File): Note? = try {
        Note(
            id = getString("id"),
            title = optString("title"),
            contentJson = rewriteImagePaths(optString("content_json"), imagesDir),
            plainText = optString("plain_text"),
            bgColor = optString("bg_color", "cream"),
            bgPattern = optString("bg_pattern", "lines"),
            font = optString("font", "lora"),
            pinned = optBoolean("pinned", false),
            createdAt = optLong("created_at", System.currentTimeMillis()),
            updatedAt = optLong("updated_at", System.currentTimeMillis()),
            folder = optString("folder"),
            tags = optString("tags"),
            deletedAt = optNullableLong("deleted_at"),
            reminderAt = optNullableLong("reminder_at"),
            isPrivate = optBoolean("is_private", false)
        )
    } catch (error: Exception) {
        null
    }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key)

    private fun rewriteImagePaths(contentJson: String, imagesDir: File): String = try {
        val root = JSONObject(contentJson)
        val runs = root.optJSONArray("runs")
        if (runs != null) {
            for (index in 0 until runs.length()) {
                val run = runs.optJSONObject(index) ?: continue
                if (run.optString("type") != "image") continue
                val oldPath = run.optString("path")
                if (oldPath.isBlank()) continue
                val target = File(imagesDir, File(oldPath).name)
                if (target.exists()) run.put("path", target.absolutePath)
            }
        }
        root.toString()
    } catch (error: Exception) {
        contentJson
    }
}
