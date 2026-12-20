package com.altomedia.magicnotes.util

import android.content.Context
import android.graphics.Typeface

data class NoteFont(
    val id: String,
    val label: String,
    val asset: String
)

object NoteFonts {
    val all = listOf(
        NoteFont("lora", "Lora", "fonts/lora.ttf"),
        NoteFont("caveat", "Tulisan tangan", "fonts/caveat.ttf"),
        NoteFont("poppins", "Poppins", "fonts/poppins.ttf"),
        NoteFont("nunito", "Nunito", "fonts/nunito.ttf"),
        NoteFont("merriweather", "Merriweather", "fonts/merriweather.ttf"),
        NoteFont("courier", "Mesin tik", "fonts/courier-prime.ttf")
    )

    private val cache = mutableMapOf<String, Typeface>()

    fun get(id: String?): NoteFont = all.firstOrNull { it.id == id } ?: all[0]

    fun typeface(context: Context, id: String?): Typeface {
        val font = get(id)
        return cache.getOrPut(font.id) {
            try {
                Typeface.createFromAsset(context.assets, font.asset)
            } catch (error: Exception) {
                Typeface.SERIF
            }
        }
    }
}
