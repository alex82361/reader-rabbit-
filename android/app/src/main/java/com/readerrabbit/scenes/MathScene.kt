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
import com.readerrabbit.assets.SpeechManager
import kotlin.math.sin
import kotlin.random.Random

class MathScene(
    private val assetLoader: AssetLoader,
    private val soundManager: SoundManager,
    private val speechManager: SpeechManager,
    private val art: ArtLoader,
    private val onMovie: ((String) -> Unit)? = null,
    private val grade2: Boolean = false
) : Scene() {

    private data class Answer(val value: Int, val rect: Rect)

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private var a = 1; private var b = 1; private var answer = 0
    private var op = '+'
    private var answers = mutableListOf<Answer>()
    private var lastWidth = 720
    private var lastHeight = 1280

    private var feedbackMsg: String? = null
    private var feedbackColor = Color.GREEN
    private var feedbackStartMs = 0L
    private var elapsedMs = 0L
    private var score = 0
    private var rounds = 0
    private var layoutKey = -1
    // After a correct answer the scene waits for the child to tap to
    // advance (original CD behaviour) instead of auto-advancing.
    private var advancing = false
    private var correctStreak = 0

    private val titlePaint = Paint().apply { textSize = 44f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val promptPaint = Paint().apply { textSize = 64f; color = Color.YELLOW; isAntiAlias = true; setShadowLayer(5f, 2f, 2f, Color.argb(180, 0, 0, 0)) }
    private val buttonPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val buttonText = Paint().apply { textSize = 42f; color = Color.WHITE; isAntiAlias = true }
    private val feedbackPaint = Paint().apply { textSize = 40f; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val infoPaint = Paint().apply { textSize = 30f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        nextRound()
    }

    override fun onHide() { soundManager.stopMusic(); speechManager.stop() }

    private fun nextRound() {
        feedbackMsg = null
        rabbit.mood = RabbitCharacter.Mood.IDLE
        if (grade2) {
            // 2nd grade: addition within 30 and subtraction within 20,
            // mixed. Subtraction keeps a >= b so answers stay >= 0.
            if (Random.nextBoolean()) {
                op = '+'; a = Random.nextInt(5, 21); b = Random.nextInt(1, 11); answer = a + b
            } else {
                op = '-'; a = Random.nextInt(5, 21); b = Random.nextInt(1, a + 1); answer = a - b
            }
        } else {
            op = '+'
            a = Random.nextInt(1, 10); b = Random.nextInt(1, 10)
            answer = a + b
        }
        advancing = false
        layoutKey = -1
        layoutAnswers()
        // "is" and "plus" have no voice clips; "What $a and $b?" composes
        // entirely from real clips (what / number / and / number).
        speechManager.speak(if (op == '-') "What $a minus $b?" else "What $a and $b?")
    }

    private fun layoutAnswers() {
        answers.clear()
        val wrong = mutableSetOf<Int>()
        while (wrong.size < 3) {
            val v = answer + Random.nextInt(-3, 4)
            if (v >= 0 && v != answer) wrong.add(v)
        }
        val opts = (wrong + answer).shuffled()
        val w = lastWidth
        val bw = (w * 0.3).toInt().coerceAtLeast(90)
        val bh = 92
        val pad = 18
        val gridW = 2 * bw + pad
        val startX = (w - gridW) / 2
        for ((i, v) in opts.withIndex()) {
            val col = i % 2; val row = i / 2
            val x = startX + col * (bw + pad)
            val y = lastHeight * 2 / 3 + row * (bh + pad)
            answers.add(Answer(v, Rect(x, y, x + bw, y + bh)))
        }
    }

    override fun update(dtMs: Long): Boolean {
        elapsedMs += dtMs
        rabbit.update(dtMs)
        // Correct answers wait for a tap (see onTouch); only wrong-answer
        // feedback fades out on its own.
        if (feedbackMsg != null && !advancing && elapsedMs - feedbackStartMs > 1200L) {
            feedbackMsg = null
        }
        return true
    }

    override fun render(canvas: Canvas) {
        lastWidth = canvas.width.toInt()
        lastHeight = canvas.height.toInt()
        background.draw(canvas)
        drawBackButton(canvas, lastWidth, lastHeight)
        canvas.drawText(if (grade2) "Math Time! (2nd Grade)" else "Math Time!", 24f, 120f, titlePaint)
        canvas.drawText("Score: $score / $rounds", (lastWidth - 260).toFloat(), 120f, infoPaint)

        val bounce = sin(elapsedMs / 420.0).toFloat() * 8f
        val prompt = "$a $op $b = ?"
        canvas.drawText(prompt, (lastWidth - promptPaint.measureText(prompt)) / 2f, 320f + bounce, promptPaint)
        rabbit.draw(canvas, lastWidth * 0.82f, lastHeight * 0.42f, lastHeight * 0.18f)

        val key = lastWidth * 100000 + lastHeight
        if (key != layoutKey) { layoutKey = key; layoutAnswers() }
        for (ans in answers) {
            canvas.drawRoundRect(ans.rect.left.toFloat(), ans.rect.top.toFloat(), ans.rect.right.toFloat(), ans.rect.bottom.toFloat(), 14f, 14f, buttonPaint)
            val label = ans.value.toString()
            canvas.drawText(label, ans.rect.centerX().toFloat() - buttonText.measureText(label) / 2f,
                ans.rect.centerY().toFloat() + buttonText.textSize * 0.35f, buttonText)
        }
        if (feedbackMsg != null) {
            val t = ((elapsedMs - feedbackStartMs) / 200.0).coerceIn(0.0, 1.0)
            val scale = 0.5f + 0.5f * (1f - (1 - t) * (1 - t)).toFloat()
            feedbackPaint.color = feedbackColor
            feedbackPaint.textSize = 40f * scale
            val tw = feedbackPaint.measureText(feedbackMsg!!)
            canvas.drawText(feedbackMsg!!, (lastWidth - tw) / 2f, lastHeight * 0.5f, feedbackPaint)
        }
        if (advancing) {
            // Child must tap to advance — no auto-advance.
            val hint = "👆 Tap to continue!"
            infoPaint.textSize = 40f
            canvas.drawText(hint, (lastWidth - infoPaint.measureText(hint)) / 2f, lastHeight * 0.92f, infoPaint)
        }
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        if (advancing) {
            // Any tap advances to the next round.
            advancing = false
            nextRound()
            return true
        }
        val x = event.x.toInt(); val y = event.y.toInt()
        val hit = answers.firstOrNull { it.rect.contains(x, y) }
        if (hit == null) {
            // Tap anywhere else replays the spoken prompt.
            speechManager.speak(if (op == '-') "What $a minus $b?" else "What $a and $b?")
            return true
        }
        if (hit.value == answer) {
            feedbackMsg = "GREAT JOB! 🎉"; feedbackColor = Color.GREEN; score++; rounds++; advancing = true
            rabbit.mood = RabbitCharacter.Mood.CELEBRATE
            soundManager.playEffect("audio/tone_correct.wav")
            speechManager.speak("Great")
            correctStreak++
            if (correctStreak % 5 == 0) {
                onMovie?.invoke(if (correctStreak / 5 % 2 == 0) "video/tfmat1.mp4" else "video/tfmat2.mp4")
            }
        } else {
            feedbackMsg = "TRY AGAIN"; feedbackColor = Color.rgb(0xFF, 0x6B, 0x6B)
            rabbit.mood = RabbitCharacter.Mood.SAD
            soundManager.playEffect("audio/tone_wrong.wav")
        }
        feedbackStartMs = elapsedMs
        return true
    }
}
