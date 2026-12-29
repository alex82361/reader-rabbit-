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

class WordBuildingScene(
    private val assetLoader: AssetLoader,
    private val soundManager: SoundManager,
    private val speechManager: SpeechManager,
    private val art: ArtLoader,
    private val words: List<String> = listOf("CAT", "DOG", "SUN", "EGG", "BUS", "COW", "PIG", "HEN", "BOX", "TOP", "RED", "BLUE", "FISH", "CAKE")
) : Scene() {

    private data class LetterButton(val letter: Char, val rect: Rect)

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private var currentWord = ""
    private var blanks = IntArray(0)
    private var filled = BooleanArray(0)
    private var letters = mutableListOf<LetterButton>()
    private var lastWidth = 720
    private var lastHeight = 1280

    private var feedbackMsg: String? = null
    private var feedbackColor = Color.GREEN
    private var feedbackStartMs = 0L
    private var elapsedMs = 0L
    private var score = 0
    private var rounds = 0
    private var layoutKey = -1
    private var advancing = false

    private val titlePaint = Paint().apply { textSize = 44f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val slotPaint = Paint().apply { textSize = 64f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val buttonPaint = Paint().apply { color = Color.rgb(0x4C, 0xC4, 0x6F); isAntiAlias = true }
    private val buttonText = Paint().apply { textSize = 34f; color = Color.WHITE; isAntiAlias = true }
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
        currentWord = words[Random.nextInt(words.size)]
        val count = (2..3).random()
        blanks = (0 until currentWord.length).shuffled().take(count.coerceAtMost(currentWord.length)).sorted().toIntArray()
        filled = BooleanArray(currentWord.length)
        advancing = false
        layoutKey = -1
        layoutLetters()
        // Speak the word itself (real clip for most words; TTS only if the
        // word has no clip). "Build the word X." has no matching clip and
        // "word" has no clip, so it always fell back to synthetic TTS.
        speechManager.speak(currentWord)
    }

    private fun layoutLetters() {
        letters.clear()
        val missing = blanks.map { currentWord[it] }.distinct().toMutableList()
        val distractor = ('A'..'Z').filter { c -> !currentWord.contains(c) }.random()
        missing.add(distractor)
        val shuffled = missing.shuffled()
        val w = lastWidth
        val bw = (w * 0.15).toInt().coerceAtLeast(64)
        val bh = 80
        val pad = 16
        val gridW = 4 * bw + 3 * pad
        val startX = (w - gridW) / 2
        for ((i, ch) in shuffled.withIndex()) {
            val col = i % 4
            val row = i / 4
            val x = startX + col * (bw + pad)
            val y = lastHeight * 2 / 3 + row * (bh + pad)
            letters.add(LetterButton(ch, Rect(x, y, x + bw, y + bh)))
        }
    }

    override fun update(dtMs: Long): Boolean {
        elapsedMs += dtMs
        rabbit.update(dtMs)
        // Only a COMPLETED word advances, and only after the child taps
        // (see onTouch) — no auto-advance timer. Partial fills ('GOOD!')
        // and wrong picks keep the current word and their message fades.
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
        canvas.drawText("Build the word!", 24f, 120f, titlePaint)
        canvas.drawText("Score: $score / $rounds", (lastWidth - 260).toFloat(), 120f, infoPaint)

        val bounce = sin(elapsedMs / 450.0).toFloat() * 6f
        var x = 80f
        for ((idx, ch) in currentWord.withIndex()) {
            val show = (idx !in blanks) || filled[idx]
            val label = if (show) ch.toString() else "_"
            canvas.drawText(label, x, 300f + bounce, slotPaint)
            x += 76f
        }
        rabbit.draw(canvas, lastWidth * 0.82f, lastHeight * 0.42f, lastHeight * 0.18f)

        val key = lastWidth * 100000 + lastHeight
        if (key != layoutKey) { layoutKey = key; layoutLetters() }
        for (b in letters) {
            canvas.drawRoundRect(b.rect.left.toFloat(), b.rect.top.toFloat(), b.rect.right.toFloat(), b.rect.bottom.toFloat(), 12f, 12f, buttonPaint)
            canvas.drawText(b.letter.toString(), b.rect.centerX().toFloat() - buttonText.measureText(b.letter.toString()) / 2f,
                b.rect.centerY().toFloat() + buttonText.textSize * 0.35f, buttonText)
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
            // Any tap advances to the next word.
            advancing = false
            nextRound()
            return true
        }
        val x = event.x.toInt(); val y = event.y.toInt()
        val hit = letters.firstOrNull { it.rect.contains(x, y) }
        if (hit == null) {
            // Tap anywhere else replays the spoken word.
            speechManager.speak(currentWord)
            return true
        }
        val blanksLeft = blanks.filterIndexed { i, v -> !filled[v] }
        if (blanksLeft.any { currentWord[it] == hit.letter }) {
            for (idx in blanks) if (currentWord[idx] == hit.letter) filled[idx] = true
            letters.remove(hit)
            if (blanks.all { filled[it] }) {
                feedbackMsg = "GREAT JOB! 🎉"; feedbackColor = Color.GREEN; score++; rounds++; advancing = true
                rabbit.mood = RabbitCharacter.Mood.CELEBRATE
                speechManager.speak("Great")
            } else {
                feedbackMsg = "GOOD!"; feedbackColor = Color.GREEN
            }
            soundManager.playEffect("audio/tone_correct.wav")
        } else {
            feedbackMsg = "TRY AGAIN"; feedbackColor = Color.rgb(0xFF, 0x6B, 0x6B)
            rabbit.mood = RabbitCharacter.Mood.SAD
            soundManager.playEffect("audio/tone_wrong.wav")
        }
        feedbackStartMs = elapsedMs
        return true
    }
}
