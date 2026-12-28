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

/** READER1/2 flashcard scene: show a word and speak it via TTS. The CD's
 * bundled speech clips only cover workspaces 107A/109/203 (no reader words),
 * so words are spoken with the device voice instead of wrong narration. */
class ReaderScene(
    private val soundManager: SoundManager,
    private val speechManager: SpeechManager,
    private val art: ArtLoader
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()
    private var index = 0
    private var lastW = 720
    private var lastH = 1280
    private var prevRect = Rect()
    private var nextRect = Rect()
    private var speakRect = Rect()

    private val titlePaint = Paint().apply { textSize = 48f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val wordPaint = Paint().apply { textSize = 110f; color = Color.YELLOW; isAntiAlias = true; setShadowLayer(4f, 2f, 2f, Color.argb(180, 0, 0, 0)) }
    private val btnPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val btnText = Paint().apply { textSize = 40f; color = Color.WHITE; isAntiAlias = true }
    private val infoPaint = Paint().apply { textSize = 30f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        index = 0; rabbit.mood = RabbitCharacter.Mood.IDLE
        speechManager.speak(WorkspaceData.READER_WORDS[index])
    }

    override fun onHide() { soundManager.stopMusic(); speechManager.stop() }

    override fun update(dtMs: Long): Boolean { rabbit.update(dtMs); return true }

    override fun render(canvas: Canvas) {
        lastW = canvas.width.toInt(); lastH = canvas.height.toInt()
        background.draw(canvas)
        drawBackButton(canvas, lastW, lastH)
        val w = lastW.toFloat()
        canvas.drawText("Reader", 24f, 120f, titlePaint)
        val word = WorkspaceData.READER_WORDS[index]
        canvas.drawText(word, (w - wordPaint.measureText(word)) / 2f, lastH * 0.38f, wordPaint)
        val info = "${index + 1} of ${WorkspaceData.READER_WORDS.size}"
        canvas.drawText(info, (w - infoPaint.measureText(info)) / 2f, lastH * 0.46f, infoPaint)
        rabbit.draw(canvas, w * 0.85f, lastH * 0.28f, lastH * 0.14f)

        speakRect = Rect((w * 0.3f).toInt(), (lastH * 0.55f).toInt(), (w * 0.7f).toInt(), (lastH * 0.65f).toInt())
        canvas.drawRoundRect(speakRect.left.toFloat(), speakRect.top.toFloat(), speakRect.right.toFloat(), speakRect.bottom.toFloat(), 14f, 14f, btnPaint)
        canvas.drawText("🔊 Hear it", speakRect.centerX() - btnText.measureText("🔊 Hear it") / 2f, speakRect.centerY() + 13f, btnText)

        prevRect = Rect((w * 0.08f).toInt(), (lastH * 0.72f).toInt(), (w * 0.42f).toInt(), (lastH * 0.82f).toInt())
        nextRect = Rect((w * 0.58f).toInt(), (lastH * 0.72f).toInt(), (w * 0.92f).toInt(), (lastH * 0.82f).toInt())
        canvas.drawRoundRect(prevRect.left.toFloat(), prevRect.top.toFloat(), prevRect.right.toFloat(), prevRect.bottom.toFloat(), 14f, 14f, btnPaint)
        canvas.drawRoundRect(nextRect.left.toFloat(), nextRect.top.toFloat(), nextRect.right.toFloat(), nextRect.bottom.toFloat(), 14f, 14f, btnPaint)
        canvas.drawText("← Prev", prevRect.centerX() - btnText.measureText("← Prev") / 2f, prevRect.centerY() + 13f, btnText)
        canvas.drawText("Next →", nextRect.centerX() - btnText.measureText("Next →") / 2f, nextRect.centerY() + 13f, btnText)
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        val x = event.x.toInt(); val y = event.y.toInt()
        if (speakRect.contains(x, y)) {
            speechManager.speak(WorkspaceData.READER_WORDS[index])
            return true
        }
        if (prevRect.contains(x, y)) { index = (index - 1 + WorkspaceData.READER_WORDS.size) % WorkspaceData.READER_WORDS.size; speechManager.speak(WorkspaceData.READER_WORDS[index]); return true }
        if (nextRect.contains(x, y)) { index = (index + 1) % WorkspaceData.READER_WORDS.size; speechManager.speak(WorkspaceData.READER_WORDS[index]); return true }
        return false
    }
}
