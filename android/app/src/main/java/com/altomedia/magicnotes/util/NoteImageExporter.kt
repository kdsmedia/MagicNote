package com.altomedia.magicnotes.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ImageSpan
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.altomedia.magicnotes.widget.PaperTextView
import java.io.ByteArrayOutputStream

object NoteImageExporter {
    const val WIDTH = 1080
    private const val MAX_HEIGHT = 12_000
    private const val SCALE = 3f
    private const val PADDING = 24f * SCALE
    private const val CONTENT_WIDTH = WIDTH - (2 * PADDING).toInt()

    fun render(
        context: Context,
        title: String,
        meta: String,
        body: CharSequence,
        paperId: String?,
        patternId: String?,
        fontId: String?
    ): ByteArray {
        val paper = Papers.color(paperId)
        val pattern = Papers.pattern(patternId)
        val ink = if (paper.dark) Color.parseColor("#F4EFE4") else Color.parseColor("#2F2B26")
        val muted = if (paper.dark) Color.parseColor("#B9B4AA") else Color.parseColor("#7A7368")

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(PADDING.toInt(), PADDING.toInt(), PADDING.toInt(), PADDING.toInt())
            background = when (pattern.id) {
                "lines", "grid" -> Papers.solid(paperId)
                else -> Papers.background(context, paperId, patternId, SCALE)
            }
        }

        container.addView(
            textView(context, title.ifBlank { "Catatan tanpa judul" }, 26f, ink).apply {
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        container.addView(
            textView(context, meta, 12f, muted).apply {
                setPadding(0, (8 * SCALE).toInt(), 0, (18 * SCALE).toInt())
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        container.addView(View(context).apply {
            setBackgroundColor(if (paper.dark) Color.argb(60, 255, 255, 255) else Color.argb(50, 47, 43, 38))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
        })

        val exportBody = SpannableStringBuilder(body).also { fitImages(context, it) }
        val bodyView = PaperTextView(context).apply {
            setText(exportBody, TextView.BufferType.SPANNABLE)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, 17f * SCALE)
            typeface = NoteFonts.typeface(context, fontId)
            setTextColor(ink)
            setLineSpacing(6f * SCALE, 1f)
            includeFontPadding = false
            setPadding(0, (18 * SCALE).toInt(), 0, (18 * SCALE).toInt())
            setPaper(paper, pattern)
        }
        container.addView(
            bodyView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        container.addView(
            textView(context, "Dibuat dengan MagicNote", 10f, muted).apply {
                setPadding(0, (8 * SCALE).toInt(), 0, 0)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val widthSpec = View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        container.measure(widthSpec, heightSpec)
        val height = container.measuredHeight
        require(height in 1..MAX_HEIGHT) { "Catatan terlalu panjang untuk diekspor sebagai gambar." }

        container.layout(0, 0, WIDTH, height)
        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        container.draw(Canvas(bitmap))
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        bitmap.recycle()
        return output.toByteArray()
    }

    private fun fitImages(context: Context, body: SpannableStringBuilder) {
        body.getSpans(0, body.length, ImageSpan::class.java).forEach { span ->
            val drawable = span.drawable
            val width = drawable.intrinsicWidth
            val height = drawable.intrinsicHeight
            if (width <= CONTENT_WIDTH || width <= 0 || height <= 0) return@forEach
            val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return@forEach
            val scaledHeight = (height * (CONTENT_WIDTH.toFloat() / width)).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bitmap, CONTENT_WIDTH, scaledHeight, true)
            val start = body.getSpanStart(span)
            val end = body.getSpanEnd(span)
            body.removeSpan(span)
            body.setSpan(
                ImageSpan(BitmapDrawable(context.resources, scaled), span.source.orEmpty()),
                start,
                end,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun textView(context: Context, text: String, sizeSp: Float, color: Int): TextView =
        TextView(context).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sizeSp * SCALE)
            setTextColor(color)
            includeFontPadding = false
        }
}
