package com.altomedia.magicnotes.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.text.Editable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.text.style.TypefaceSpan
import android.text.style.URLSpan
import android.widget.EditText
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

object RichText {
    private const val IMAGE_CHAR = "\uFFFC"
    private val LINK_COLOR = 0xFF4F46E5.toInt()
    private const val FLAGS = Spannable.SPAN_EXCLUSIVE_EXCLUSIVE

    private data class StyleSnapshot(
        val bold: Boolean,
        val italic: Boolean,
        val underline: Boolean,
        val strike: Boolean,
        val code: Boolean,
        val color: Int?,
        val link: String?
    )

    fun encode(editable: Editable): String {
        val runs = JSONArray()
        var index = 0
        while (index < editable.length) {
            val image = editable.getSpans(index, index + 1, ImageSpan::class.java).firstOrNull()
            if (image != null) {
                runs.put(
                    JSONObject()
                        .put("type", "image")
                        .put("path", image.source ?: "")
                )
                index = maxOf(index + 1, editable.getSpanEnd(image))
                continue
            }

            val start = index
            var next = editable.nextSpanTransition(index, editable.length, Any::class.java)
            if (next <= index) next = index + 1
            val style = styleAt(editable, index)
            val text = editable.subSequence(start, next).toString()
            index = next
            if (text.isEmpty()) continue

            val run = JSONObject().put("type", "text").put("text", text)
            if (style.bold) run.put("bold", true)
            if (style.italic) run.put("italic", true)
            if (style.underline) run.put("underline", true)
            if (style.strike) run.put("strike", true)
            if (style.code) run.put("code", true)
            if (style.color != null) run.put("color", style.color)
            if (!style.link.isNullOrBlank()) run.put("link", style.link)
            runs.put(run)
        }

        return JSONObject()
            .put("version", 1)
            .put("runs", runs)
            .toString()
    }

    fun decode(context: Context, json: String?): SpannableStringBuilder {
        val builder = SpannableStringBuilder()
        if (json.isNullOrBlank()) return builder

        val runs = try {
            JSONObject(json).optJSONArray("runs") ?: return builder
        } catch (error: Exception) {
            return builder
        }

        for (index in 0 until runs.length()) {
            val run = runs.optJSONObject(index) ?: continue
            if (run.optString("type") == "image") {
                val path = run.optString("path")
                val start = builder.length
                builder.append(IMAGE_CHAR)
                builder.setSpan(
                    ImageSpan(imageDrawable(context, path), path, ImageSpan.ALIGN_BOTTOM),
                    start,
                    start + 1,
                    FLAGS
                )
                continue
            }

            val text = run.optString("text")
            if (text.isEmpty()) continue
            val start = builder.length
            builder.append(text)
            val end = builder.length

            if (run.optBoolean("bold")) {
                builder.setSpan(StyleSpan(Typeface.BOLD), start, end, FLAGS)
            }
            if (run.optBoolean("italic")) {
                builder.setSpan(StyleSpan(Typeface.ITALIC), start, end, FLAGS)
            }
            if (run.optBoolean("underline")) {
                builder.setSpan(UnderlineSpan(), start, end, FLAGS)
            }
            if (run.optBoolean("strike")) {
                builder.setSpan(StrikethroughSpan(), start, end, FLAGS)
            }
            if (run.optBoolean("code")) {
                builder.setSpan(TypefaceSpan("monospace"), start, end, FLAGS)
                builder.setSpan(BackgroundColorSpan(0xFFEFEAFF.toInt()), start, end, FLAGS)
            }
            if (run.has("color")) {
                builder.setSpan(ForegroundColorSpan(run.optInt("color")), start, end, FLAGS)
            }

            val link = safeLink(run.optString("link", ""))
            if (link != null) {
                builder.setSpan(URLSpan(link), start, end, FLAGS)
                if (!run.has("color")) {
                    builder.setSpan(ForegroundColorSpan(LINK_COLOR), start, end, FLAGS)
                }
                if (!run.optBoolean("underline")) {
                    builder.setSpan(UnderlineSpan(), start, end, FLAGS)
                }
            }
        }

        return builder
    }

    fun imagePaths(contentJson: String?): List<String> {
        if (contentJson.isNullOrBlank()) return emptyList()
        return try {
            val runs = JSONObject(contentJson).optJSONArray("runs") ?: return emptyList()
            (0 until runs.length()).mapNotNull { index ->
                val run = runs.optJSONObject(index) ?: return@mapNotNull null
                if (run.optString("type") != "image") return@mapNotNull null
                run.optString("path").takeIf { it.isNotBlank() }
            }
        } catch (error: Exception) {
            emptyList()
        }
    }

    fun plainText(editable: Editable): String =
        editable.toString().replace(IMAGE_CHAR, "[Gambar]").trim()

    fun plainTextWithLinks(editable: Editable): String {
        val length = editable.length
        val links = editable.getSpans(0, length, URLSpan::class.java)
            .mapNotNull { span ->
                val start = editable.getSpanStart(span)
                val end = editable.getSpanEnd(span)
                if (start < 0 || end <= start) null else Triple(start, end, span.url)
            }
            .sortedBy { it.first }
        val output = StringBuilder()
        var cursor = 0
        links.forEach { (start, end, url) ->
            if (start < cursor) return@forEach
            output.append(editable.subSequence(cursor, start))
            val label = editable.subSequence(start, end).toString()
            output.append(label)
            if (url.isNotBlank() && !label.contains(url)) {
                output.append(" (").append(url).append(')')
            }
            cursor = end
        }
        output.append(editable.subSequence(cursor, length))
        return output.toString().replace(IMAGE_CHAR, "[Gambar]").trim()
    }

    fun toggleStyle(editText: EditText, style: Int): Boolean {
        val range = targetRange(editText) ?: return false
        val editable = editText.text
        val spans = editable.getSpans(range.first, range.second, StyleSpan::class.java)
        val hasStyle = spans.any { (it.style and style) != 0 }

        spans.forEach { span ->
            if ((span.style and style) == 0) return@forEach
            val spanStart = editable.getSpanStart(span)
            val spanEnd = editable.getSpanEnd(span)
            if (spanStart < 0 || spanEnd <= spanStart) return@forEach
            editable.removeSpan(span)
            if (spanStart < range.first) {
                editable.setSpan(StyleSpan(span.style), spanStart, range.first, FLAGS)
            }
            if (spanEnd > range.second) {
                editable.setSpan(StyleSpan(span.style), range.second, spanEnd, FLAGS)
            }
            val remaining = span.style and style.inv()
            val overlapStart = maxOf(spanStart, range.first)
            val overlapEnd = minOf(spanEnd, range.second)
            if (remaining != 0 && overlapStart < overlapEnd) {
                editable.setSpan(StyleSpan(remaining), overlapStart, overlapEnd, FLAGS)
            }
        }

        if (!hasStyle) {
            editable.setSpan(StyleSpan(style), range.first, range.second, FLAGS)
        }
        editText.invalidate()
        return true
    }

    fun toggleUnderline(editText: EditText): Boolean {
        val range = targetRange(editText) ?: return false
        val editable = editText.text
        val spans = editable.getSpans(range.first, range.second, UnderlineSpan::class.java)
        if (spans.isNotEmpty()) {
            clearSpanRange(editable, range.first, range.second, UnderlineSpan::class.java)
        } else {
            editable.setSpan(UnderlineSpan(), range.first, range.second, FLAGS)
        }
        editText.invalidate()
        return true
    }

    fun toggleStrike(editText: EditText): Boolean {
        val range = targetRange(editText) ?: return false
        val editable = editText.text
        val spans = editable.getSpans(range.first, range.second, StrikethroughSpan::class.java)
        if (spans.isNotEmpty()) {
            clearSpanRange(editable, range.first, range.second, StrikethroughSpan::class.java)
        } else {
            editable.setSpan(StrikethroughSpan(), range.first, range.second, FLAGS)
        }
        editText.invalidate()
        return true
    }

    fun toggleCode(editText: EditText): Boolean {
        val range = targetRange(editText) ?: return false
        val editable = editText.text
        val codeSpans = editable.getSpans(range.first, range.second, TypefaceSpan::class.java)
            .filter { it.family == "monospace" }
        if (codeSpans.isNotEmpty()) {
            clearSpanRange(editable, range.first, range.second, TypefaceSpan::class.java) {
                it.family == "monospace"
            }
            clearSpanRange(editable, range.first, range.second, BackgroundColorSpan::class.java)
        } else {
            editable.setSpan(TypefaceSpan("monospace"), range.first, range.second, FLAGS)
            editable.setSpan(
                BackgroundColorSpan(0xFFEFEAFF.toInt()),
                range.first,
                range.second,
                FLAGS
            )
        }
        editText.invalidate()
        return true
    }

    fun applyColor(editText: EditText, color: Int): Boolean {
        val range = targetRange(editText) ?: return false
        val editable = editText.text
        clearSpanRange(editable, range.first, range.second, ForegroundColorSpan::class.java)
        editable.setSpan(ForegroundColorSpan(color), range.first, range.second, FLAGS)
        editText.invalidate()
        return true
    }

    fun insertLink(editText: EditText, displayText: String, url: String) {
        val editable = editText.text
        val start = minOf(editText.selectionStart, editText.selectionEnd)
            .coerceIn(0, editable.length)
        val end = maxOf(editText.selectionStart, editText.selectionEnd)
            .coerceIn(0, editable.length)
        val label = displayText.ifBlank { url }
        editable.replace(start, end, label)
        val linkEnd = start + label.length

        clearSpanRange(editable, start, linkEnd, URLSpan::class.java)
        clearSpanRange(editable, start, linkEnd, ForegroundColorSpan::class.java)
        clearSpanRange(editable, start, linkEnd, UnderlineSpan::class.java)

        editable.setSpan(URLSpan(url), start, linkEnd, FLAGS)
        editable.setSpan(ForegroundColorSpan(LINK_COLOR), start, linkEnd, FLAGS)
        editable.setSpan(UnderlineSpan(), start, linkEnd, FLAGS)
        editText.setSelection(linkEnd)
        editText.invalidate()
    }

    fun insertText(editText: EditText, text: String) {
        val editable = editText.text
        val start = minOf(editText.selectionStart, editText.selectionEnd)
            .coerceIn(0, editable.length)
        val end = maxOf(editText.selectionStart, editText.selectionEnd)
            .coerceIn(0, editable.length)
        editable.replace(start, end, text)
        editText.setSelection(start + text.length)
    }

    fun insertImage(
        context: Context,
        editText: EditText,
        uri: Uri,
        start: Int = minOf(editText.selectionStart, editText.selectionEnd),
        end: Int = maxOf(editText.selectionStart, editText.selectionEnd)
    ): Boolean {
        val bitmap = decodeSampled(context, uri, 1024) ?: return false
        val scaled = scaleDown(bitmap, 1024)
        val directory = File(context.filesDir, "images").apply { mkdirs() }
        val file = File(directory, "img_${UUID.randomUUID()}.jpg")
        val saved = FileOutputStream(file).use { output ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, output)
        }
        if (!saved || !file.exists() || file.length() == 0L) return false

        val editable = editText.text
        val position = start.coerceIn(0, editable.length)
        val rangeEnd = end.coerceIn(position, editable.length)
        editable.replace(position, rangeEnd, "$IMAGE_CHAR\n")
        editable.setSpan(
            ImageSpan(imageDrawable(context, file.absolutePath), file.absolutePath,
                ImageSpan.ALIGN_BOTTOM),
            position,
            position + 1,
            FLAGS
        )
        editText.setSelection(position + 2)
        editText.invalidate()
        return true
    }

    private fun <T : Any> clearSpanRange(
        editable: Editable,
        start: Int,
        end: Int,
        type: Class<T>,
        predicate: (T) -> Boolean = { true }
    ) {
        editable.getSpans(start, end, type)
            .filter(predicate)
            .forEach { span ->
                val spanStart = editable.getSpanStart(span)
                val spanEnd = editable.getSpanEnd(span)
                if (spanStart < 0 || spanEnd <= spanStart) return@forEach
                editable.removeSpan(span)
                if (spanStart < start) {
                    copySpan(span)?.let { editable.setSpan(it, spanStart, start, FLAGS) }
                }
                if (spanEnd > end) {
                    copySpan(span)?.let { editable.setSpan(it, end, spanEnd, FLAGS) }
                }
            }
    }

    private fun copySpan(span: Any): Any? = when (span) {
        is StyleSpan -> StyleSpan(span.style)
        is UnderlineSpan -> UnderlineSpan()
        is StrikethroughSpan -> StrikethroughSpan()
        is ForegroundColorSpan -> ForegroundColorSpan(span.foregroundColor)
        is BackgroundColorSpan -> BackgroundColorSpan(span.backgroundColor)
        is TypefaceSpan -> TypefaceSpan(span.family)
        is URLSpan -> URLSpan(span.url)
        else -> null
    }

    private fun targetRange(editText: EditText): Pair<Int, Int>? {
        val editable = editText.text
        val start = minOf(editText.selectionStart, editText.selectionEnd)
            .coerceIn(0, editable.length)
        val end = maxOf(editText.selectionStart, editText.selectionEnd)
            .coerceIn(0, editable.length)
        if (start < end) return start to end

        var wordStart = start
        var wordEnd = start
        while (wordStart > 0 && !editable[wordStart - 1].isWhitespace()) wordStart--
        while (wordEnd < editable.length && !editable[wordEnd].isWhitespace()) wordEnd++
        return if (wordStart < wordEnd) wordStart to wordEnd else null
    }

    private fun styleAt(editable: Editable, index: Int): StyleSnapshot {
        val styles = editable.getSpans(index, index + 1, StyleSpan::class.java)
        val bold = styles.any { (it.style and Typeface.BOLD) != 0 }
        val italic = styles.any { (it.style and Typeface.ITALIC) != 0 }
        val underline = editable.getSpans(index, index + 1, UnderlineSpan::class.java).isNotEmpty()
        val strike = editable.getSpans(index, index + 1, StrikethroughSpan::class.java).isNotEmpty()
        val code = editable.getSpans(index, index + 1, TypefaceSpan::class.java)
            .any { it.family == "monospace" }
        val color = editable.getSpans(index, index + 1, ForegroundColorSpan::class.java)
            .lastOrNull()?.foregroundColor
        val link = editable.getSpans(index, index + 1, URLSpan::class.java)
            .lastOrNull()?.url
        return StyleSnapshot(bold, italic, underline, strike, code, color, link)
    }

    private fun decodeSampled(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxDimension * 2 ||
            bounds.outHeight / sample > maxDimension * 2
        ) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun safeLink(raw: String): String? {
        if (raw.isBlank()) return null
        val uri = try {
            Uri.parse(raw)
        } catch (error: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme !in setOf("http", "https", "mailto", "tel")) return null
        if ((scheme == "http" || scheme == "https") && uri.host.isNullOrBlank()) return null
        return raw
    }

    private fun imageDrawable(context: Context, path: String): Drawable {
        val file = try {
            File(path).canonicalFile
        } catch (error: Exception) {
            return placeholder(context)
        }
        val imageRoot = File(context.filesDir, "images").canonicalFile
        if (!file.path.startsWith(imageRoot.path + File.separator)) {
            return placeholder(context)
        }
        if (!file.exists() || file.length() == 0L) return placeholder(context)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return placeholder(context)

        val maxWidth = maxImageWidth(context)
        var sample = 1
        while (bounds.outWidth / sample > maxWidth * 2 ||
            bounds.outHeight / sample > maxWidth * 2
        ) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeFile(path, options) ?: return placeholder(context)
        val targetWidth = minOf(bitmap.width, maxWidth)
        val targetHeight = (bitmap.height * (targetWidth.toFloat() / bitmap.width))
            .toInt().coerceAtLeast(1)
        val scaled = if (targetWidth == bitmap.width) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        }
        return BitmapDrawable(context.resources, scaled)
    }

    private fun maxImageWidth(context: Context): Int {
        val screenWidth = context.resources.displayMetrics.widthPixels
        val maxByScreen = (screenWidth * 0.82f).toInt()
        val maxByDp = (360 * context.resources.displayMetrics.density).toInt()
        return minOf(maxByScreen, maxByDp).coerceAtLeast(120)
    }

    private fun placeholder(context: Context): Drawable {
        val bitmap = Bitmap.createBitmap(320, 120, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFFE6DFD2.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7A7368.toInt()
            textSize = 16f
        }
        canvas.drawText("Gambar tidak ditemukan", 20f, 65f, paint)
        return BitmapDrawable(context.resources, bitmap)
    }
}
