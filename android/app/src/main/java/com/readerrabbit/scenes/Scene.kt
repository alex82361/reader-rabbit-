package com.readerrabbit.scenes

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent

abstract class Scene {

    open fun onShow() {}
    open fun onHide() {}

    /** Called once per frame with the elapsed time since the previous frame (ms). */
    open fun update(dtMs: Long): Boolean = true
    abstract fun render(canvas: Canvas)
    open fun onTouch(event: MotionEvent): Boolean = false

    companion object {
        /** Top-left "← Back" area shared by every game scene. */
        fun backRect(width: Int, height: Int): Rect {
            val w = (width * 0.18f).toInt().coerceIn(96, 200)
            // Below the status bar (~84px on this density): at y=16 the
            // button was drawn under the system bar and untappable.
            return Rect(16, 96, 16 + w, 96 + 64)
        }

        private val backFill = Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = true }
        private val backBorder = Paint().apply { color = android.graphics.Color.BLACK; style = Paint.Style.STROKE }
        private val backText = Paint().apply { color = android.graphics.Color.BLACK; textSize = 28f; isAntiAlias = true }

        fun drawBackButton(canvas: Canvas, width: Int, height: Int) {
            val r = backRect(width, height)
            canvas.drawRect(r, backFill)
            canvas.drawRect(r, backBorder)
            canvas.drawText("← Back", r.centerX().toFloat() - 50, r.centerY().toFloat() + 9f, backText)
        }
    }
}
