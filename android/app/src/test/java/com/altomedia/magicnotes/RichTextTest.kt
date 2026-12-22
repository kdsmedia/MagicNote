package com.altomedia.magicnotes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.text.style.URLSpan
import androidx.test.core.app.ApplicationProvider
import com.altomedia.magicnotes.util.RichText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RichTextTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun roundTripsStylesLinksAndColors() {
        val text = SpannableStringBuilder("Halo dunia")
        text.setSpan(StyleSpan(Typeface.BOLD), 0, 4, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(ForegroundColorSpan(Color.RED), 5, 10, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(UnderlineSpan(), 5, 10, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(URLSpan("https://example.com"), 5, 10, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

        val decoded = RichText.decode(context, RichText.encode(text))

        assertEquals("Halo dunia", decoded.toString())
        assertTrue(
            decoded.getSpans(0, 4, StyleSpan::class.java)
                .any { it.style == Typeface.BOLD }
        )
        assertTrue(
            decoded.getSpans(5, 10, ForegroundColorSpan::class.java)
                .any { it.foregroundColor == Color.RED }
        )
        assertTrue(
            decoded.getSpans(5, 10, URLSpan::class.java)
                .any { it.url == "https://example.com" }
        )
    }

    @Test
    fun roundTripsCodeStyle() {
        val text = SpannableStringBuilder("val x = 1")
        text.setSpan(
            TypefaceSpan("monospace"),
            0,
            text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        val json = RichText.encode(text)
        val decoded = RichText.decode(context, json)

        assertTrue(json.contains("\"code\":true"))
        assertTrue(
            decoded.getSpans(0, decoded.length, TypefaceSpan::class.java)
                .any { it.family == "monospace" }
        )
    }

    @Test
    fun roundTripsImages() {
        val bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        val images = File(context.filesDir, "images").apply { mkdirs() }
        val file = File(images, "rich-text-image.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }

        val text = SpannableStringBuilder("\uFFFC")
        text.setSpan(
            ImageSpan(BitmapDrawable(context.resources, bitmap), file.absolutePath,
                ImageSpan.ALIGN_BOTTOM),
            0,
            1,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        val decoded = RichText.decode(context, RichText.encode(text))

        assertEquals("\uFFFC", decoded.toString())
        assertTrue(decoded.getSpans(0, 1, ImageSpan::class.java).isNotEmpty())
    }

    @Test
    fun dropsUnsafeLinksAndExternalImagePaths() {
        val decoded = RichText.decode(
            context,
            """{"version":1,"runs":[{"type":"text","text":"Klik","link":"javascript:alert(1)"},{"type":"image","path":"/etc/passwd"}]}"""
        )
        assertTrue(decoded.getSpans(0, decoded.length, URLSpan::class.java).isEmpty())
        assertTrue(decoded.getSpans(0, decoded.length, ImageSpan::class.java).isNotEmpty())
    }

    @Test
    fun plainTextExportKeepsLinkTargets() {
        val text = SpannableStringBuilder("Klik di sini")
        text.setSpan(
            URLSpan("https://example.com"),
            0,
            4,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        assertEquals("Klik (https://example.com) di sini", RichText.plainTextWithLinks(text))
    }

    @Test
    fun handlesUnlimitedLengthContent() {
        val longText = "a".repeat(200_000)
        val decoded = RichText.decode(context, RichText.encode(SpannableStringBuilder(longText)))

        assertEquals(longText.length, decoded.length)
        assertEquals(longText, decoded.toString())
    }

    @Test
    fun togglesFormattingAndInsertsLinks() {
        val editor = android.widget.EditText(context)
        editor.setText("Halo dunia")
        editor.setSelection(0, 4)

        assertTrue(RichText.toggleStyle(editor, Typeface.BOLD))
        assertTrue(
            editor.text.getSpans(0, 4, StyleSpan::class.java)
                .any { it.style == Typeface.BOLD }
        )
        assertTrue(RichText.toggleStyle(editor, Typeface.BOLD))
        assertTrue(
            editor.text.getSpans(0, 4, StyleSpan::class.java)
                .none { it.style == Typeface.BOLD }
        )

        editor.setSelection(5, 10)
        assertTrue(RichText.applyColor(editor, Color.BLUE))
        assertTrue(
            editor.text.getSpans(5, 10, ForegroundColorSpan::class.java)
                .any { it.foregroundColor == Color.BLUE }
        )

        editor.setSelection(editor.text.length)
        RichText.insertLink(editor, "Situs", "https://example.com")
        assertTrue(editor.text.toString().contains("Situs"))
        assertTrue(
            editor.text.getSpans(0, editor.text.length, URLSpan::class.java)
                .any { it.url == "https://example.com" }
        )
    }

    @Test
    fun formattingOnlyChangesTheSelectedRange() {
        val editor = android.widget.EditText(context)
        editor.setText("Halo dunia")
        editor.text.setSpan(
            StyleSpan(Typeface.BOLD),
            0,
            editor.text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        editor.text.setSpan(
            UnderlineSpan(),
            0,
            editor.text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        editor.text.setSpan(
            ForegroundColorSpan(Color.RED),
            0,
            editor.text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        editor.text.setSpan(
            TypefaceSpan("monospace"),
            0,
            editor.text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        editor.text.setSpan(
            BackgroundColorSpan(Color.YELLOW),
            0,
            editor.text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        editor.setSelection(2, 5)
        assertTrue(RichText.toggleStyle(editor, Typeface.BOLD))
        assertTrue(RichText.toggleUnderline(editor))
        assertTrue(RichText.toggleCode(editor))
        assertTrue(RichText.applyColor(editor, Color.BLUE))

        assertTrue(
            editor.text.getSpans(0, 2, StyleSpan::class.java)
                .any { it.style == Typeface.BOLD }
        )
        assertTrue(
            editor.text.getSpans(5, editor.text.length, StyleSpan::class.java)
                .any { it.style == Typeface.BOLD }
        )
        assertTrue(editor.text.getSpans(2, 5, StyleSpan::class.java).isEmpty())
        assertTrue(editor.text.getSpans(0, 2, UnderlineSpan::class.java).isNotEmpty())
        assertTrue(editor.text.getSpans(5, editor.text.length, UnderlineSpan::class.java).isNotEmpty())
        assertTrue(editor.text.getSpans(2, 5, UnderlineSpan::class.java).isEmpty())
        assertTrue(editor.text.getSpans(0, 2, ForegroundColorSpan::class.java).any { it.foregroundColor == Color.RED })
        assertTrue(editor.text.getSpans(2, 5, ForegroundColorSpan::class.java).any { it.foregroundColor == Color.BLUE })
        assertTrue(editor.text.getSpans(5, editor.text.length, ForegroundColorSpan::class.java).any { it.foregroundColor == Color.RED })
        assertTrue(editor.text.getSpans(0, 2, TypefaceSpan::class.java).any { it.family == "monospace" })
        assertTrue(editor.text.getSpans(5, editor.text.length, TypefaceSpan::class.java).any { it.family == "monospace" })
        assertTrue(editor.text.getSpans(2, 5, TypefaceSpan::class.java).isEmpty())
        assertTrue(editor.text.getSpans(0, 2, BackgroundColorSpan::class.java).isNotEmpty())
        assertTrue(editor.text.getSpans(2, 5, BackgroundColorSpan::class.java).isEmpty())
    }

    @Test
    fun insertingALinkInsideAnotherLinkKeepsTheOuterLinkAroundIt() {
        val editor = android.widget.EditText(context)
        editor.setText("Klik di sini")
        editor.text.setSpan(
            URLSpan("https://old.example"),
            0,
            editor.text.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        editor.setSelection(4)
        RichText.insertLink(editor, "Baru", "https://new.example")

        assertEquals("KlikBaru di sini", editor.text.toString())
        assertTrue(
            editor.text.getSpans(0, 4, URLSpan::class.java)
                .any { it.url == "https://old.example" }
        )
        assertTrue(
            editor.text.getSpans(4, 8, URLSpan::class.java)
                .any { it.url == "https://new.example" }
        )
        assertTrue(
            editor.text.getSpans(8, editor.text.length, URLSpan::class.java)
                .any { it.url == "https://old.example" }
        )
    }

    @Test
    fun insertsImagesOverTheSelectedText() {
        val bitmap = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888)
        val file = File(context.cacheDir, "replace-image.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }

        val editor = android.widget.EditText(context)
        editor.setText("Halo dunia")
        editor.setSelection(0, 4)

        assertTrue(RichText.insertImage(context, editor, android.net.Uri.fromFile(file), 0, 4))
        assertEquals("\uFFFC\n dunia", editor.text.toString())
    }

    @Test
    fun insertsImagesFromUri() {
        val bitmap = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888)
        val file = File(context.cacheDir, "insert-image.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }

        val editor = android.widget.EditText(context)
        editor.setText("Foto: ")
        editor.setSelection(editor.text.length)

        assertTrue(RichText.insertImage(context, editor, android.net.Uri.fromFile(file)))
        assertTrue(editor.text.toString().contains("\uFFFC"))
        assertTrue(editor.text.getSpans(0, editor.text.length, ImageSpan::class.java).isNotEmpty())
    }
}
