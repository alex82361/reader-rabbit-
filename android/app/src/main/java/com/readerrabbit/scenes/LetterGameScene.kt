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

class LetterGameScene(
    private val assetLoader: AssetLoader,
    private val soundManager: SoundManager,
    private val speechManager: SpeechManager,
    private val art: ArtLoader,
    private val onMovie: ((String) -> Unit)? = null
) : Scene() {

    private data class LetterButton(val letter: Char, val rect: Rect)

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private val letters = listOf('A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M',
        'N', 'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z')

    private var target = 'A'
    private var buttons = mutableListOf<LetterButton>()
    private var lastWidth = 720
    private var lastHeight = 1280

    private var feedbackMsg: String? = null
    private var feedbackColor = Color.GREEN
    private var feedbackStartMs = 0L
    private var elapsedMs = 0L
    private var score = 0
    private var rounds = 0
    // Layout is generated ONCE per round (and on resize only). Previously
    // layoutButtons() ran inside render(), so the grid re-shuffled every
    // frame and touches hit the previous frame's rects.
    private var layoutKey = -1
    // True once the correct answer is tapped: input is locked until the
    // next round starts, so a fast second tap cannot score twice. The child
    // must tap to advance (original CD behaviour) — no auto-advance timer.
    private var advancing = false
    private var correctStreak = 0

    private val titlePaint = Paint().apply { textSize = 44f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val promptPaint = Paint().apply { textSize = 48f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val targetPaint = Paint().apply { textSize = 96f; color = Color.YELLOW; isAntiAlias = true; setShadowLayer(6f, 2f, 2f, Color.argb(180, 0, 0, 0)) }
    private val buttonPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val buttonText = Paint().apply { textSize = 44f; color = Color.WHITE; isAntiAlias = true }
    private val feedbackPaint = Paint().apply { textSize = 44f; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val infoPaint = Paint().apply { textSize = 30f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        nextRound()
    }

    override fun onHide() { soundManager.stopMusic(); speechManager.stop() }

    private fun nextRound() {
        feedbackMsg = null
        rabbit.mood = RabbitCharacter.Mood.IDLE
        target = letters[Random.nextInt(letters.size)]
        advancing = false
        layoutKey = -1 // force re-layout at the real canvas size
        layoutButtons()
        speechManager.speak("Find the letter $target.")
    }

    private fun layoutButtons() {
        buttons.clear()
        val w = lastWidth
        val bw = (w * 0.16).toInt().coerceAtLeast(70)
        val bh = 84
        val pad = 14
        val cols = 4
        val gridW = cols * bw + (cols - 1) * pad
        val startX = (w - gridW) / 2
        val startY = (lastHeight * 0.55).toInt()
        val choices = (letters.shuffled().take(7) + target).distinct().shuffled()
        for ((i, ch) in choices.withIndex()) {
            val col = i % cols
            val row = i / cols
            val x = startX + col * (bw + pad)
            val y = startY + row * (bh + pad)
            buttons.add(LetterButton(ch, Rect(x, y, x + bw, y + bh)))
        }
    }

    override fun update(dtMs: Long): Boolean {
        elapsedMs += dtMs
        rabbit.update(dtMs)
        // Only a CORRECT answer advances, and only after the child taps
        // (see onTouch). Wrong answers stay on the same round (kid can
        // retry) and their message fades out.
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

        canvas.drawText("Find the letter!", 24f, 120f, titlePaint)
        canvas.drawText("Score: $score / $rounds", (lastWidth - 260).toFloat(), 120f, infoPaint)

        // Bouncing target letter
        val bounce = sin(elapsedMs / 380.0).toFloat() * 10f
        val label = "Find: $target"
        canvas.drawText(label, (lastWidth - promptPaint.measureText(label)) / 2f, 240f + bounce, promptPaint)
        canvas.drawText(target.toString(), (lastWidth - targetPaint.measureText(target.toString())) / 2f, 380f + bounce, targetPaint)

        rabbit.draw(canvas, lastWidth * 0.82f, lastHeight * 0.42f, lastHeight * 0.18f)

        val key = lastWidth * 100000 + lastHeight
        if (key != layoutKey) { layoutKey = key; layoutButtons() }
        for (b in buttons) {
            canvas.drawRoundRect(b.rect.left.toFloat(), b.rect.top.toFloat(), b.rect.right.toFloat(), b.rect.bottom.toFloat(), 14f, 14f, buttonPaint)
            canvas.drawText(b.letter.toString(), b.rect.centerX().toFloat() - buttonText.measureText(b.letter.toString()) / 2f,
                b.rect.centerY().toFloat() + buttonText.textSize * 0.35f, buttonText)
        }

        if (feedbackMsg != null) {
            // Pop-in scale animation for feedback
            val t = ((elapsedMs - feedbackStartMs) / 200.0).coerceIn(0.0, 1.0)
            val scale = 0.5f + (1f - 0.5f) * (1f - (1 - t) * (1 - t)).toFloat()
            feedbackPaint.color = feedbackColor
            feedbackPaint.textSize = 44f * scale
            val tw = feedbackPaint.measureText(feedbackMsg!!)
            canvas.drawText(feedbackMsg!!, (lastWidth - tw) / 2f, lastHeight * 0.48f, feedbackPaint)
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
        for (b in buttons) {
            if (b.rect.contains(x, y)) {
                if (b.letter == target) {
                    feedbackMsg = "GREAT JOB! 🎉"; feedbackColor = Color.GREEN; score++; rounds++; advancing = true
                    rabbit.mood = RabbitCharacter.Mood.CELEBRATE
                    soundManager.playEffect("audio/tone_correct.wav")
                    speechManager.speak("Great")
                    correctStreak++
                    if (correctStreak % 5 == 0) onMovie?.invoke("video/comet.mp4")
                } else {
                    feedbackMsg = "TRY AGAIN"; feedbackColor = Color.rgb(0xFF, 0x6B, 0x6B)
                    rabbit.mood = RabbitCharacter.Mood.SAD
                    soundManager.playEffect("audio/tone_wrong.wav")
                }
                feedbackStartMs = elapsedMs
                return true
            }
        }
        // Tap anywhere else replays the spoken prompt.
        speechManager.speak("Find the letter $target.")
        return true
    }
}
