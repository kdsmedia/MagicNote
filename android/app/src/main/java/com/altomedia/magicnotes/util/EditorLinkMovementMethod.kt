package com.altomedia.magicnotes.util

import android.text.Spannable
import android.text.method.ArrowKeyMovementMethod
import android.text.style.URLSpan
import android.view.MotionEvent
import android.widget.TextView

/**
 * Keeps normal cursor/selection behavior in the editor while making inserted
 * URL spans tappable. LinkMovementMethod would take over all touch handling.
 */
class EditorLinkMovementMethod : ArrowKeyMovementMethod() {
    override fun onTouchEvent(
        widget: TextView,
        buffer: Spannable,
        event: MotionEvent
    ): Boolean {
        if (event.action == MotionEvent.ACTION_UP &&
            widget.selectionStart == widget.selectionEnd
        ) {
            val layout = widget.layout
            if (layout != null) {
                val x = event.x.toInt() + widget.scrollX - widget.totalPaddingLeft
                val y = event.y.toInt() + widget.scrollY - widget.totalPaddingTop
                val line = layout.getLineForVertical(y)
                val insideLine = y >= layout.getLineTop(line) && y <= layout.getLineBottom(line)
                if (insideLine && x >= layout.getLineLeft(line) && x <= layout.getLineRight(line)) {
                    val offset = layout.getOffsetForHorizontal(line, x.toFloat())
                    val link = buffer.getSpans(offset, offset, URLSpan::class.java).firstOrNull()
                    if (link != null) {
                        try {
                            link.onClick(widget)
                        } catch (error: Exception) {
                            // No activity can handle this scheme; keep editing.
                        }
                        return true
                    }
                }
            }
        }
        return super.onTouchEvent(widget, buffer, event)
    }
}
