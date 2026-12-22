package com.altomedia.magicnotes.util

import android.content.Context
import com.altomedia.magicnotes.data.NoteDatabase
import java.io.File

object NoteImageStore {
    fun cleanup(context: Context, database: NoteDatabase) {
        val referenced = database.getAllContentJsonAnyOwner()
            .flatMap { RichText.imagePaths(it) }
            .mapNotNull { path ->
                try {
                    File(path).canonicalFile.name
                } catch (error: Exception) {
                    null
                }
            }
            .toSet()
        File(context.filesDir, "images").listFiles()
            ?.filter { it.isFile && it.name !in referenced }
            ?.forEach { it.delete() }
    }
}
