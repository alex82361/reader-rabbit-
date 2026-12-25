package com.readerrabbit.scenes

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import com.readerrabbit.assets.AssetLoader
import com.readerrabbit.assets.SoundManager
import kotlin.random.Random

class LetterGameScene(
        private val assetLoader: AssetLoader,
        private val soundManager: SoundManager) : Scene() {

    data class Button(val letter: Char, val rect: Rect)

    private val letters = ('A'..'Z').toList()
    private var targetLetter: Char = 'A'
    private val buttons = mutableListOf<Button>()
    private var lastWidth = 720
    private var lastHeight = 1280

    private var feedbackMsg: String? = null
    private var feedbackColor = Color.GREEN
    private var lastFeedbackTime = 0L
    private var score = 0
    private var rounds = 0

    private val titlePaint = Paint().apply { textSize = 44f; color = Color.BLACK; isAntiAlias = true }
    private val letterPaint = Paint().apply { textSize = 64f; color = Color.BLACK; isAntiAlias = true }
    private val buttonPaint = Paint().apply { color = Color.rgb(0x4C, 0xC4, 0x6F); isAntiAlias = true }
    private val buttonText = Paint().apply { textSize = 32f; color = Color.WHITE; isAntiAlias = true }
    private val feedbackPaint = Paint().apply { textSize = 34f; isAntiAlias = true }
    private val infoPaint = Paint().apply { textSize = 30f; color = Color.DKGRAY; isAntiAlias = true }

    override fun onShow() {
        feedbackMsg = null
        nextRound()
    }

    private fun nextRound() {
        val next = letters.random()
        if (letters.size > 1 && next == targetLetter) return nextRound()
        targetLetter = next
        feedbackMsg = null
        rounds++
    }

    private fun layoutButtons() {
        buttons.clear()
        val cols = 6
        val rows = 5
        val bw = (lastWidth * 0.14f).toInt()
        val bh = 55
        val padX = (lastWidth * 0.04f).toInt()
        val padY = (lastWidth * 0.06f).toInt()
        var r = 0; var c = 0
        for (l in letters) {
            val x = padX + c * (bw + padX)
            val y = padY + r * (bh + padY)
            buttons.add(Button(l, Rect(x, y, x + bw, y + bh)))
            c++
            if (c == cols) { c = 0; r++ }
            if (r == rows) break
        }
    }

    override fun update(): Boolean {
        if (feedbackMsg != null && System.currentTimeMillis() - lastFeedbackTime > 1000L) {
            nextRound()
        }
        return true
    }

    override fun render(canvas: Canvas) {
        lastWidth = canvas.width; lastHeight = canvas.height
        canvas.drawColor(Color.WHITE)
        drawBackButton(canvas, lastWidth, lastHeight)
        canvas.drawText("Find the letter:", 40f, 120f, titlePaint)
        canvas.drawText("Score: $score / $rounds", (lastWidth - 260).toFloat(), 120f, infoPaint)
        canvas.drawText(targetLetter.toString(), lastWidth * 0.5f - 30, 200f, letterPaint)
        layoutButtons()
        for (b in buttons) {
            canvas.drawRect(b.rect, buttonPaint)
            canvas.drawText(b.letter.toString(), b.rect.centerX().toFloat() - 12, b.rect.centerY().toFloat() + 11, buttonText)
        }
        if (feedbackMsg != null) {
            feedbackPaint.color = feedbackColor
            canvas.drawText(feedbackMsg!!, 40f, lastHeight * 0.75f, feedbackPaint)
        }
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        val x = event.x.toInt(); val y = event.y.toInt()
        for (b in buttons) {
            if (b.rect.contains(x, y)) {
                if (b.letter == targetLetter) {
                    feedbackMsg = "CORRECT! 🎉"
                    feedbackColor = Color.GREEN
                    score++
                    soundManager.playEffect("audio/tone_correct.wav")
                } else {
                    feedbackMsg = "TRY AGAIN"
                    feedbackColor = Color.RED
                    soundManager.playEffect("audio/tone_wrong.wav")
                }
                lastFeedbackTime = System.currentTimeMillis()
                return true
            }
        }
        return false
    }
}
