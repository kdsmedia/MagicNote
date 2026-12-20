package com.altomedia.magicnotes.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable

data class PaperColor(
    val id: String,
    val name: String,
    val color: Int,
    val lineColor: Int,
    val dark: Boolean
)

data class PaperPattern(val id: String, val name: String)

object Papers {
    val colors = listOf(
        PaperColor("cream", "Krem", 0xFFFBF5E6.toInt(), Color.argb(56, 88, 114, 160), false),
        PaperColor("white", "Putih", 0xFFFFFEFB.toInt(), Color.argb(46, 100, 120, 160), false),
        PaperColor("sage", "Sage", 0xFFEEF3E6.toInt(), Color.argb(56, 84, 116, 92), false),
        PaperColor("sky", "Langit", 0xFFE9F2FA.toInt(), Color.argb(56, 76, 118, 156), false),
        PaperColor("rose", "Mawar", 0xFFFBEEF0.toInt(), Color.argb(51, 160, 92, 108), false),
        PaperColor("sand", "Pasir", 0xFFF7ECD9.toInt(), Color.argb(56, 150, 115, 66), false),
        PaperColor("lilac", "Lilac", 0xFFF0ECFB.toInt(), Color.argb(51, 116, 96, 168), false),
        PaperColor("night", "Malam", 0xFF23252D.toInt(), Color.argb(36, 255, 255, 255), true)
    )

    val patterns = listOf(
        PaperPattern("lines", "Garis"),
        PaperPattern("grid", "Kotak"),
        PaperPattern("dots", "Titik"),
        PaperPattern("plain", "Polos")
    )

    fun color(id: String?): PaperColor = colors.firstOrNull { it.id == id } ?: colors[0]

    fun pattern(id: String?): PaperPattern = patterns.firstOrNull { it.id == id } ?: patterns[0]

    fun solid(colorId: String?): Drawable = ColorDrawable(color(colorId).color)

    fun background(
        context: Context,
        colorId: String?,
        patternId: String?,
        tileScale: Float = context.resources.displayMetrics.density
    ): Drawable {
        val paper = color(colorId)
        val pattern = pattern(patternId)
        if (pattern.id == "plain") return ColorDrawable(paper.color)

        val density = tileScale
        val step = (28f * density).toInt().coerceAtLeast(8)
        val tile = Bitmap.createBitmap(step, step, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        canvas.drawColor(paper.color)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paper.lineColor
            strokeWidth = density.coerceAtLeast(1f)
        }
        when (pattern.id) {
            "lines" -> canvas.drawLine(0f, step - 0.5f, step.toFloat(), step - 0.5f, paint)
            "grid" -> {
                canvas.drawLine(0f, step - 0.5f, step.toFloat(), step - 0.5f, paint)
                canvas.drawLine(step - 0.5f, 0f, step - 0.5f, step.toFloat(), paint)
            }
            "dots" -> canvas.drawCircle(step / 2f, step / 2f, density * 1.2f, paint)
        }

        return BitmapDrawable(context.resources, tile).apply {
            tileModeX = Shader.TileMode.REPEAT
            tileModeY = Shader.TileMode.REPEAT
        }
    }
}
