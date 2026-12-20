package com.altomedia.magicnotes.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import com.altomedia.magicnotes.util.PaperColor
import com.altomedia.magicnotes.util.PaperPattern
import com.altomedia.magicnotes.util.PaperRenderer

open class PaperTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {
    private val paperRenderer = PaperRenderer()
    private var paperColor = Color.TRANSPARENT
    private var lineColor = Color.TRANSPARENT
    private var paperPattern = "plain"

    fun setPaper(paper: PaperColor, pattern: PaperPattern) {
        paperColor = paper.color
        lineColor = paper.lineColor
        paperPattern = pattern.id
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        paperRenderer.draw(canvas, this, paperColor, lineColor, paperPattern)
        super.onDraw(canvas)
    }
}
