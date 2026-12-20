package com.altomedia.magicnotes.util

object TextImport {
    const val MAX_CHARS = 1_000_000

    fun body(text: String): String = text.removePrefix("\uFEFF").trimEnd()

    fun title(fileName: String?, text: String): String {
        val heading = text.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("# ") }
            ?.removePrefix("# ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        if (heading != null) return heading.take(80)

        val fromFileName = fileName
            ?.substringBeforeLast('.', fileName)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        if (fromFileName != null) return fromFileName.take(80)

        return text.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            ?.take(80)
            .orEmpty()
    }
}
