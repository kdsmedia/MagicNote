package com.altomedia.magicnotes.util

object TagUtils {
    fun parse(raw: String?): List<String> =
        raw.orEmpty()
            .split(',')
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

    fun join(raw: String?): String = parse(raw).joinToString(",")

    fun display(raw: String?): String =
        parse(raw).joinToString(" ") { "#$it" }
}
