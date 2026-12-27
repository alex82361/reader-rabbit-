package com.readerrabbit.anim

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader

/** Draws a real artwork bitmap cover-fit over a fallback gradient. */
class BackgroundHelper(private val art: ArtLoader, private val path: String) {
    private val paint = Paint().apply { isFilterBitmap = true }
    private val gradientPaint = Paint()
    private val scrimPaint = Paint()
    private var shaderHeight = -1f

    fun draw(canvas: Canvas) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val bmp = art.bitmap(path)
        if (bmp == null) {
            if (h != shaderHeight) {
                shaderHeight = h
                gradientPaint.shader = LinearGradient(0f, 0f, 0f, h,
                    Color.rgb(0x5B, 0x9B, 0xE8), Color.rgb(0x8F, 0xC8, 0xFF), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, w, h, gradientPaint)
            return
        }
        // cover-fit: scale so the image fills the canvas, centered
        val scale = maxOf(w / bmp.width, h / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val dx = (w - dw) / 2f
        val dy = (h - dh) / 2f
        canvas.drawBitmap(bmp, null, android.graphics.RectF(dx, dy, dx + dw, dy + dh), paint)
        // readability scrim for overlay text
        // Readability scrim for overlay text (rebuilt only on resize).
        if (h != shaderHeight) {
            shaderHeight = h
            scrimPaint.color = 0x33000000
            scrimPaint.shader = LinearGradient(0f, 0f, 0f, h, 0x55000000, 0x00000000, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, scrimPaint)
    }
}
