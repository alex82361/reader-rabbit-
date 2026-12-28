package com.readerrabbit.scenes

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import com.readerrabbit.anim.ArtLoader
import com.readerrabbit.anim.BackgroundHelper
import com.readerrabbit.anim.RabbitCharacter
import com.readerrabbit.assets.SoundManager
import com.readerrabbit.assets.SpeechManager
import kotlin.random.Random

/** KY1-KY3 keyboard scene: type the letter shown, using an on-screen keyboard. */
class KeyboardScene(
    private val soundManager: SoundManager,
    private val speechManager: SpeechManager,
    private val art: ArtLoader
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()
    private val letters = ('A'..'Z').toList()
    private var target = 'A'
    private var score = 0
    private var rounds = 0
    private var feedback: String? = null
    private var elapsedMs = 0L
    private var feedbackStartMs = 0L
    private var advancing = false
    private var lastW = 720
    private var lastH = 1280
    private var keys = mutableListOf<Pair<Char, Rect>>()

    private val titlePaint = Paint().apply { textSize = 48f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val targetPaint = Paint().apply { textSize = 120f; color = Color.YELLOW; isAntiAlias = true; setShadowLayer(4f, 2f, 2f, Color.argb(180, 0, 0, 0)) }
    private val infoPaint = Paint().apply { textSize = 32f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val keyPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val keyText = Paint().apply { textSize = 40f; color = Color.WHITE; isAntiAlias = true }
    private val feedbackPaint = Paint().apply { textSize = 40f; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        nextRound()
    }

    override fun onHide() { soundManager.stopMusic(); speechManager.stop() }

    private fun nextRound() {
        target = letters[Random.nextInt(letters.size)]
        feedback = null
        advancing = false
        rabbit.mood = RabbitCharacter.Mood.IDLE
        speechManager.speak("Find the letter $target.")
    }

    override fun update(dtMs: Long): Boolean {
        elapsedMs += dtMs
        rabbit.update(dtMs)
        // Correct answers wait for a tap (see onTouch); only wrong-answer
        // feedback fades out on its own.
        if (feedback != null && !advancing && elapsedMs - feedbackStartMs > 1200L) {
            feedback = null
        }
        return true
    }

    override fun render(canvas: Canvas) {
        lastW = canvas.width.toInt(); lastH = canvas.height.toInt()
        background.draw(canvas)
        drawBackButton(canvas, lastW, lastH)
        val w = lastW.toFloat()
        canvas.drawText("Keyboard", 24f, 120f, titlePaint)
        canvas.drawText("Score: $score / $rounds", w - 340f, 120f, infoPaint)
        val prompt = "Type: $target"
        canvas.drawText(prompt, (w - targetPaint.measureText(target.toString())) / 2f, lastH * 0.34f, targetPaint)
        rabbit.draw(canvas, w * 0.85f, lastH * 0.26f, lastH * 0.13f)

        val cols = 6
        val kw = ((w - 80f) / cols).toInt()
        val kh = (kw * 0.85f).toInt()
        val startY = (lastH * 0.46f).toInt()
        val list = mutableListOf<Pair<Char, Rect>>()
        letters.forEachIndexed { i, ch ->
            val col = i % cols; val row = i / cols
            val r = Rect(40 + col * kw, startY + row * (kh + 10), 40 + col * kw + kw - 6, startY + row * (kh + 10) + kh)
            canvas.drawRoundRect(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat(), 12f, 12f, keyPaint)
            canvas.drawText(ch.toString(), r.centerX() - keyText.measureText(ch.toString()) / 2f, r.centerY() + 13f, keyText)
            list.add(ch to r)
        }
        keys = list
        feedback?.let {
            feedbackPaint.color = if (it.contains("GREAT")) Color.GREEN else Color.rgb(0xFF, 0x6B, 0x6B)
            canvas.drawText(it, (w - feedbackPaint.measureText(it)) / 2f, lastH * 0.92f, feedbackPaint)
        }
        if (advancing) {
            // Child must tap to advance — no auto-advance.
            val hint = "👆 Tap to continue!"
            infoPaint.textSize = 40f
            canvas.drawText(hint, (w - infoPaint.measureText(hint)) / 2f, lastH * 0.92f, infoPaint)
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
        var hitKey = false
        for ((ch, r) in keys) if (r.contains(x, y)) {
            hitKey = true
            if (ch == target) {
                feedback = "GREAT JOB! 🎉"; score++; rounds++
                rabbit.mood = RabbitCharacter.Mood.CELEBRATE
                soundManager.playEffect("audio/tone_correct.wav")
                speechManager.speak("Great")
                feedbackStartMs = elapsedMs
                advancing = true
            } else {
                feedback = "TRY AGAIN"; rabbit.mood = RabbitCharacter.Mood.SAD
                soundManager.playEffect("audio/tone_wrong.wav")
                feedbackStartMs = elapsedMs
            }
            return true
        }
        if (!hitKey) {
            // Tap anywhere else replays the spoken prompt.
            speechManager.speak("Find the letter $target.")
            return true
        }
        return false
    }
}
