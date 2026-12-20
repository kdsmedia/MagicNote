package com.altomedia.magicnotes.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NoteTemplate(
    val id: String,
    val name: String,
    val title: String,
    val body: String
)

object NoteTemplates {
    fun all(): List<NoteTemplate> {
        val today = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID")).format(Date())
        return listOf(
            NoteTemplate(
                "journal",
                "Jurnal harian",
                "Jurnal $today",
                "Yang saya syukuri:\n\n\nYang saya pelajari:\n\n\nRencana besok:\n\n"
            ),
            NoteTemplate(
                "meeting",
                "Catatan rapat",
                "Rapat " + today,
                "Peserta:\n\nAgenda:\n\nKeputusan:\n\nTindak lanjut:\n- \n"
            ),
            NoteTemplate(
                "shopping",
                "Daftar belanja",
                "Daftar belanja",
                "☐ \n☐ \n☐ \n☐ \n"
            ),
            NoteTemplate(
                "ideas",
                "Ide konten",
                "Ide konten",
                "Ide:\n\nAudiens:\n\nPoin utama:\n- \n\nCall to action:\n"
            ),
            NoteTemplate(
                "study",
                "Catatan belajar",
                "Catatan belajar",
                "Topik:\n\nHal penting:\n- \n\nPertanyaan:\n\nRingkasan:\n"
            )
        )
    }
}
