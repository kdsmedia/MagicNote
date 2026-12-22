package com.altomedia.magicnotes.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import androidx.core.graphics.drawable.toBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

object NotePdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2).toInt()
    private const val CONTENT_HEIGHT = (PAGE_HEIGHT - MARGIN * 2).toInt()
    private const val FLAGS = Spannable.SPAN_EXCLUSIVE_EXCLUSIVE

    fun render(
        context: Context,
        title: String,
        meta: String,
        body: CharSequence,
        paperId: String?,
        fontId: String?
    ): ByteArray {
        val paper = Papers.color(paperId)
        val ink = if (paper.dark) Color.parseColor("#F4EFE4") else Color.parseColor("#2F2B26")
        val muted = if (paper.dark) Color.parseColor("#B9B4AA") else Color.parseColor("#7A7368")
        val content = SpannableStringBuilder()

        val titleStart = content.length
        content.append(title.ifBlank { "Catatan tanpa judul" })
        content.setSpan(StyleSpan(Typeface.BOLD), titleStart, content.length, FLAGS)
        content.setSpan(RelativeSizeSpan(1.65f), titleStart, content.length, FLAGS)
        content.append("\n\n")

        if (meta.isNotBlank()) {
            val metaStart = content.length
            content.append(meta)
            content.setSpan(RelativeSizeSpan(0.78f), metaStart, content.length, FLAGS)
            content.setSpan(ForegroundColorSpan(muted), metaStart, content.length, FLAGS)
            content.append("\n\n")
        }

        content.append(fitBody(context, body))

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            color = ink
            typeface = NoteFonts.typeface(context, fontId)
        }
        val layout = StaticLayout.Builder.obtain(
            content,
            0,
            content.length,
            paint,
            CONTENT_WIDTH
        )
            .setLineSpacing(4f, 1f)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

        val document = PdfDocument()
        var top = 0
        var pageNumber = 1
        while (top < layout.height) {
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            val canvas = page.canvas
            canvas.drawColor(paper.color)
            canvas.save()
            canvas.translate(MARGIN, MARGIN)
            canvas.clipRect(0f, 0f, CONTENT_WIDTH.toFloat(), CONTENT_HEIGHT.toFloat())
            canvas.translate(0f, -top.toFloat())
            layout.draw(canvas)
            canvas.restore()
            document.finishPage(page)
            top += CONTENT_HEIGHT
            pageNumber++
        }

        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun fitBody(context: Context, body: CharSequence): SpannableStringBuilder {
        val fitted = SpannableStringBuilder(body)
        fitted.getSpans(0, fitted.length, ImageSpan::class.java).forEach { span ->
            val start = fitted.getSpanStart(span)
            val end = fitted.getSpanEnd(span)
            if (start < 0 || end <= start) return@forEach

            val drawable = span.drawable
            val width = drawable.intrinsicWidth
            val height = drawable.intrinsicHeight
            if (width <= 0 || height <= 0) return@forEach

            val scale = min(
                1f,
                min(CONTENT_WIDTH.toFloat() / width, CONTENT_HEIGHT.toFloat() / height)
            )
            val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
            val bitmap = runCatching { drawable.toBitmap(targetWidth, targetHeight) }.getOrNull()
                ?: return@forEach

            val replacement = ImageSpan(
                BitmapDrawable(context.resources, bitmap),
                span.source ?: "",
                ImageSpan.ALIGN_BOTTOM
            )
            fitted.removeSpan(span)
            fitted.setSpan(replacement, start, end, FLAGS)
        }
        return fitted
    }
}
