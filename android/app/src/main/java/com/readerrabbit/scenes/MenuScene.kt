package com.readerrabbit.scenes

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import com.readerrabbit.anim.ArtLoader
import com.readerrabbit.anim.BackgroundHelper
import com.readerrabbit.anim.RabbitCharacter
import com.readerrabbit.assets.AssetLoader
import com.readerrabbit.assets.SoundManager
import kotlin.math.sin

class MenuScene(
    private val assetLoader: AssetLoader,
    private val soundManager: SoundManager,
    private val art: ArtLoader
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private val labels = listOf("Letter Game", "Word Building", "Math", "🗺️ Workspace Hub", "📗 2nd Grade", "🎬 Intro Video", "🎉 Finale Video", "🎥 Video Library")
    private var buttons: List<Pair<String, Rect>> = emptyList()

    private var elapsedMs = 0L
    private var pressedLabel: String? = null
    private var pressTime = 0L

    private val titlePaint = Paint().apply {
        textSize = 72f; color = Color.WHITE; isAntiAlias = true
        setShadowLayer(6f, 2f, 2f, Color.argb(160, 0, 0, 0))
    }
    private val subtitlePaint = Paint().apply {
        textSize = 30f; color = Color.WHITE; isAntiAlias = true
        setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0))
    }
    private val buttonPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val buttonPressedPaint = Paint().apply { color = Color.rgb(0x2B, 0x6B, 0xCC); isAntiAlias = true }
    private val buttonText = Paint().apply { textSize = 38f; color = Color.WHITE; isAntiAlias = true }
    private val hintPaint = Paint().apply { textSize = 24f; color = Color.WHITE; isAntiAlias = true }

    override fun onShow() {
        rabbit.mood = RabbitCharacter.Mood.HOP
        // Real music loop from the CD (INST_32/AUTOLOOP.WAV), not a
        // short voice clip looping forever.
        soundManager.playMusic("audio/autoloop.wav")
    }

    override fun onHide() {
        soundManager.stopMusic()
    }

    override fun update(dtMs: Long): Boolean {
        elapsedMs += dtMs
        rabbit.update(dtMs)
        if (pressedLabel != null && elapsedMs - pressTime > 180L) pressedLabel = null
        return true
    }

    fun buttonTouchedAt(x: Float, y: Float): String? {
        val hit = buttons.firstOrNull { it.second.contains(x.toInt(), y.toInt()) }
        if (hit != null) {
            pressedLabel = hit.first
            pressTime = elapsedMs
            soundManager.playEffect("audio/ws109p.wav")
        }
        return hit?.first
    }

    override fun render(canvas: Canvas) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        background.draw(canvas)

        // Bouncing title
        val bob = sin(elapsedMs / 420.0).toFloat() * 8f
        canvas.drawText("Reader Rabbit", w / 2f - titlePaint.measureText("Reader Rabbit") / 2f, 130f + bob, titlePaint)
        canvas.drawText("1st Grade", w / 2f - subtitlePaint.measureText("1st Grade") / 2f, 178f + bob, subtitlePaint)

        // Animated rabbit hopping above the buttons
        rabbit.draw(canvas, w / 2f, h * 0.52f, h * 0.30f)

        // Buttons (rebuilt each frame from current size; pulse gently)
        val bw = w * 0.62f
        // Height computed so all labels fit below the rabbit.
        val bh = minOf(84f, (h * 0.44f / labels.size) - 12f)
        val startY = h * 0.52f
        val pulse = 1f + sin(elapsedMs / 500.0).toFloat() * 0.02f
        val list = mutableListOf<Pair<String, Rect>>()
        for ((i, label) in labels.withIndex()) {
            val scale = if (pressedLabel == label) 0.94f else pulse
            val rect = Rect(
                ((w - bw * scale) / 2f).toInt(),
                (startY + i * (bh + 24f)).toInt(),
                ((w + bw * scale) / 2f).toInt(),
                (startY + i * (bh + 24f) + bh * scale).toInt()
            )
            canvas.drawRoundRect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(),
                16f, 16f, if (pressedLabel == label) buttonPressedPaint else buttonPaint)
            val tw = buttonText.measureText(label)
            canvas.drawText(label, rect.centerX() - tw / 2f, rect.centerY() + buttonText.textSize * 0.35f, buttonText)
            list.add(label to rect)
        }
        buttons = list

        canvas.drawText("Tap a game to play!", w / 2f - hintPaint.measureText("Tap a game to play!") / 2f, h - 40f, hintPaint)
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        return buttonTouchedAt(event.x, event.y) != null
    }
}
