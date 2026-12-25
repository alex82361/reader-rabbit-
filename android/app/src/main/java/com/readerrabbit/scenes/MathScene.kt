package com.readerrabbit.scenes

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import com.readerrabbit.assets.AssetLoader
import com.readerrabbit.assets.SoundManager
import kotlin.random.Random

class MathScene(
        private val assetLoader: AssetLoader,
        private val soundManager: SoundManager) : Scene() {

    private data class AnswerButton(val value: Int, val rect: Rect)

    private var a = 0; private var b = 0; private var op = '+'
    private var answers = mutableListOf<AnswerButton>()
    private var lastWidth = 720
    private var lastHeight = 1280

    private var feedbackMsg: String? = null
    private var feedbackColor = Color.GREEN
    private var lastFeedbackTime = 0L
    private var score = 0; private var rounds = 0

    private val titlePaint = Paint().apply { textSize = 44f; color = Color.BLACK; isAntiAlias = true }
    private val problemPaint = Paint().apply { textSize = 64f; color = Color.BLACK; isAntiAlias = true }
    private val buttonPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val buttonText = Paint().apply { textSize = 36f; color = Color.WHITE; isAntiAlias = true }
    private val feedbackPaint = Paint().apply { textSize = 34f; isAntiAlias = true }
    private val infoPaint = Paint().apply { textSize = 30f; color = Color.DKGRAY; isAntiAlias = true }

    override fun onShow() { nextRound(); }

    private fun nextRound() {
        feedbackMsg = null
        op = if (Random.nextBoolean()) '+' else '-'
        if (op == '+') { a = Random.nextInt(1, 11); b = Random.nextInt(1, 11) }
        else { a = Random.nextInt(2, 11); b = Random.nextInt(1, a) }
        rounds++
        layoutAnswers()
    }

    private fun answer(): Int = if (op == '+') a + b else a - b

    private fun layoutAnswers() {
        answers.clear()
        val correct = answer()
        val values = mutableSetOf(correct)
        while (values.size < 4) {
            values.add(correct + Random.nextInt(-3, 4))
        }
        val order = values.filter { it >= 0 }.sorted()
        val bw = (lastWidth * 0.16).toInt(); val bh = 70; val pad = 16
        for ((i, v) in order.withIndex()) {
            val x = pad + i * (bw + pad)
            answers.add(AnswerButton(v, Rect(x, lastHeight / 2, x + bw, lastHeight / 2 + bh)))
        }
    }

    override fun update(): Boolean {
        if (feedbackMsg != null && System.currentTimeMillis() - lastFeedbackTime > 1000L) {
            nextRound()
        }
        return true
    }

    override fun render(canvas: Canvas) {
        lastWidth = canvas.width.toInt(); lastHeight = canvas.height.toInt()
        canvas.drawColor(Color.WHITE)
        drawBackButton(canvas, lastWidth, lastHeight)
        canvas.drawText("Math Time!", 24f, 120f, titlePaint)
        canvas.drawText("Score: $score / $rounds", (lastWidth - 260).toFloat(), 120f, infoPaint)
        canvas.drawText("$a $op $b = ?", lastWidth * 0.5f - 120, 320f, problemPaint)
        layoutAnswers()
        for (b in answers) {
            canvas.drawRect(b.rect, buttonPaint)
            canvas.drawText(b.value.toString(), b.rect.centerX().toFloat() - 18, b.rect.centerY().toFloat() + 12, buttonText)
        }
        if (feedbackMsg != null) {
            feedbackPaint.color = feedbackColor
            canvas.drawText(feedbackMsg!!, 40f, lastHeight * 0.7f, feedbackPaint)
        }
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        val x = event.x.toInt(); val y = event.y.toInt()
        for (b in answers) {
            if (b.rect.contains(x, y)) {
                if (b.value == answer()) {
                    feedbackMsg = "CORRECT! 🎉"; feedbackColor = Color.GREEN; score++
                    soundManager.playEffect("audio/tone_correct.wav")
                } else {
                    feedbackMsg = "TRY AGAIN"; feedbackColor = Color.RED
                    soundManager.playEffect("audio/tone_wrong.wav")
                }
                lastFeedbackTime = System.currentTimeMillis()
                return true
            }
        }
        return false
    }
}
