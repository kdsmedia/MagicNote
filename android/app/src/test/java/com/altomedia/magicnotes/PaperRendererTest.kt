package com.altomedia.magicnotes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.TypedValue
import android.view.View
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.util.Papers
import com.altomedia.magicnotes.widget.PaperTextView
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaperRendererTest {
    @Test
    fun drawsNotebookLineBelowFirstTextBaseline() {
        val context = ContextThemeWrapper(
            ApplicationProvider.getApplicationContext(),
            R.style.Theme_MagicNote
        )
        val view = PaperTextView(context).apply {
            setText("Baris satu\nBaris dua")
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setLineSpacing(6f, 1f)
            setPadding(20, 16, 20, 48)
            setPaper(Papers.color("cream"), Papers.pattern("lines"))
        }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, 400, view.measuredHeight)

        val bitmap = Bitmap.createBitmap(400, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))

        val density = context.resources.displayMetrics.density
        val lineY = (
            view.extendedPaddingTop +
                view.layout.getLineBaseline(0) +
                5f * density
            ).roundToInt()

        assertNotEquals(Papers.color("cream").color, bitmap.getPixel(10, lineY))
        bitmap.recycle()
    }
}
