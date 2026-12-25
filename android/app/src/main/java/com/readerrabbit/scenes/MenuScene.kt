package com.readerrabbit.scenes

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import com.readerrabbit.assets.AssetLoader
import com.readerrabbit.assets.SoundManager

/**
 * Menu scene — renders buttons and reports which button was touched.
 * Callback logic lives entirely in the Java layer to avoid R8 issues
 * with Java anonymous classes referencing Kotlin types.
 */
class MenuScene(
        private val assetLoader: AssetLoader,
        private val soundManager: SoundManager) : Scene() {

    private val titlePaint = Paint().apply { textSize = 40f; color = Color.BLACK; isAntiAlias = true }
    private val buttonPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val buttonText = Paint().apply { textSize = 30f; color = Color.WHITE; isAntiAlias = true }

    private data class Button(
            val label: String,
            val rect: Rect)

    private val buttons = mutableListOf<Button>()

    override fun onShow() {
        assetLoader.playSound(soundManager, "assets/audio/scan_0efe48b4")
    }

    private fun buildButtons(width: Int, height: Int) {
        buttons.clear()
        val bw = width * 0.4f
        val bh = 70f
        val startY = height * 0.35f
        val gap = 20f

        val labels = listOf("Letter Game", "Word Building", "Math")
        var y = startY
        for (label in labels) {
            val cx = width * 0.5f
            val rect = Rect(
                (cx - bw * 0.5f).toInt(),
                y.toInt(),
                (cx + bw * 0.5f).toInt(),
                (y + bh).toInt())
            buttons.add(Button(label, rect))
            y += bh + gap
        }
    }

    override fun render(canvas: Canvas) {
        val width = canvas.width.toInt()
        val height = canvas.height.toInt()
        canvas.drawColor(Color.rgb(0xE8, 0xF4, 0xFF))
        buildButtons(width, height)

        canvas.drawText("READER RABBIT 1st GRADE", width * 0.5f - 150, 60f, titlePaint)
        canvas.drawText("Select a learning mode", width * 0.5f - 90, 110f, titlePaint)

        for (b in buttons) {
            canvas.drawRect(b.rect, buttonPaint)
            canvas.drawText(b.label, b.rect.centerX().toFloat(), b.rect.centerY().toFloat() + 8f, buttonText)
        }
    }

    /** Returns the label of the button touched at (x, y), or null if none. */
    fun buttonTouchedAt(x: Float, y: Float): String? {
        val ix = x.toInt()
        val iy = y.toInt()
        for (b in buttons) {
            if (b.rect.contains(ix, iy)) {
                return b.label
            }
        }
        return null
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        val x = event.x
        val y = event.y
        val label = buttonTouchedAt(x, y)
        if (label != null) {
            assetLoader.playSound(soundManager, "assets/audio/scan_0efe48b4")
            return true
        }
        return false
    }

    /** Get all button labels for Java-side handling. */
    fun getButtonLabels(): List<String> {
        return buttons.map { it.label }
    }
}