package com.altomedia.magicnotes.util

import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.widget.TextView

internal class PaperRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    fun draw(
        canvas: Canvas,
        view: TextView,
        paperColor: Int,
        lineColor: Int,
        pattern: String
    ) {
        if (pattern != "lines" && pattern != "grid") return
        canvas.drawColor(paperColor)

        val layout = view.layout ?: return
        if (layout.lineCount == 0) return

        val density = view.resources.displayMetrics.density
        paint.color = lineColor
        paint.strokeWidth = density.coerceAtLeast(1f)

        val left = 0f
        val right = view.width.toFloat()
        if (right <= left) return

        val top = view.extendedPaddingTop.toFloat()
        val lineOffset = 5f * density
        val step = lineStep(layout, view.paint.textSize, view.lineSpacingExtra)
        if (step <= 0f) return

        val firstY = top + layout.getLineBaseline(0) + lineOffset
        var topY = firstY - step
        while (topY >= 0f) {
            canvas.drawLine(left, topY, right, topY, paint)
            topY -= step
        }

        var lastY = 0f
        for (index in 0 until layout.lineCount) {
            val y = top + layout.getLineBaseline(index) + lineOffset
            if (y in 0f..view.height.toFloat()) {
                canvas.drawLine(left, y, right, y, paint)
            }
            lastY = y
        }

        var trailingY = lastY + step
        while (trailingY <= view.height) {
            canvas.drawLine(left, trailingY, right, trailingY, paint)
            trailingY += step
        }

        if (pattern == "grid") {
            var x = left
            while (x <= right) {
                canvas.drawLine(x, 0f, x, view.height.toFloat(), paint)
                x += step
            }
        }
    }

    private fun lineStep(layout: Layout, textSize: Float, lineSpacingExtra: Float): Float {
        val deltas = (1 until layout.lineCount)
            .map { (layout.getLineBaseline(it) - layout.getLineBaseline(it - 1)).toFloat() }
            .filter { it > 0f }
            .sorted()
        if (deltas.isNotEmpty()) return deltas[deltas.size / 2]

        val height = (layout.getLineBottom(0) - layout.getLineTop(0)).toFloat()
        return if (height > 0f) height else textSize + lineSpacingExtra
    }
}
