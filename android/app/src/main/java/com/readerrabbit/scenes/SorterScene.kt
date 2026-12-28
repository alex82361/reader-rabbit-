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

/**
 * Faithful port of SORTER.MPS: 10 items arrive in order; each is either
 * kept (value 1) or trashed (value 0). Kept items go on a shelf with
 * capacity 5. Perfect score (10/10) earns the reward.
 */
class SorterScene(
    private val soundManager: SoundManager,
    private val art: ArtLoader
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private var index = 0
    private var score = 0
    private var shelf = mutableListOf<String>()
    private var finished = false
    private var feedback: String? = null
    private var elapsedMs = 0L
    private var lastW = 720
    private var lastH = 1280
    private var keepRect = Rect()
    private var trashRect = Rect()

    private val titlePaint = Paint().apply { textSize = 48f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val wordPaint = Paint().apply { textSize = 84f; color = Color.YELLOW; isAntiAlias = true; setShadowLayer(4f, 2f, 2f, Color.argb(180, 0, 0, 0)) }
    private val infoPaint = Paint().apply { textSize = 32f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val keepPaint = Paint().apply { color = Color.rgb(0x2E, 0xC4, 0x4E); isAntiAlias = true }
    private val trashPaint = Paint().apply { color = Color.rgb(0xD8, 0x43, 0x43); isAntiAlias = true }
    private val btnText = Paint().apply { textSize = 40f; color = Color.WHITE; isAntiAlias = true }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        index = 0; score = 0; shelf.clear(); finished = false; feedback = null
        rabbit.mood = RabbitCharacter.Mood.IDLE
    }

    override fun onHide() { soundManager.stopMusic() }

    override fun update(dtMs: Long): Boolean { elapsedMs += dtMs; rabbit.update(dtMs); return true }

    override fun render(canvas: Canvas) {
        lastW = canvas.width.toInt(); lastH = canvas.height.toInt()
        background.draw(canvas)
        drawBackButton(canvas, lastW, lastH)
        val w = lastW.toFloat()
        canvas.drawText("Sorter", 24f, 120f, titlePaint)
        canvas.drawText("Score: $score / ${WorkspaceData.SORTER_WORDS.size}", w - 340f, 120f, infoPaint)
        rabbit.draw(canvas, w * 0.85f, lastH * 0.28f, lastH * 0.14f)

        if (finished) {
            val msg = if (score == WorkspaceData.SORTER_WORDS.size) "PERFECT! You sorted everything!" else "You scored $score / ${WorkspaceData.SORTER_WORDS.size}. Try again!"
            canvas.drawText(msg, (w - infoPaint.measureText(msg)) / 2f, lastH * 0.4f, infoPaint)
            return
        }
        val word = WorkspaceData.SORTER_WORDS[index]
        canvas.drawText(word, (w - wordPaint.measureText(word)) / 2f, lastH * 0.38f, wordPaint)
        canvas.drawText("Item ${index + 1} of ${WorkspaceData.SORTER_WORDS.size}", (w - infoPaint.measureText("Item ${index + 1} of ${WorkspaceData.SORTER_WORDS.size}")) / 2f, lastH * 0.46f, infoPaint)

        // Shelf (kept items), capacity 5
        val shelfText = "Shelf (${shelf.size}/${WorkspaceData.SORTER_SHELF_CAPACITY}): " + shelf.joinToString(", ")
        canvas.drawText(shelfText, 24f, lastH * 0.54f, infoPaint)

        keepRect = Rect((w * 0.08f).toInt(), (lastH * 0.62f).toInt(), (w * 0.46f).toInt(), (lastH * 0.74f).toInt())
        trashRect = Rect((w * 0.54f).toInt(), (lastH * 0.62f).toInt(), (w * 0.92f).toInt(), (lastH * 0.74f).toInt())
        canvas.drawRoundRect(keepRect.left.toFloat(), keepRect.top.toFloat(), keepRect.right.toFloat(), keepRect.bottom.toFloat(), 14f, 14f, keepPaint)
        canvas.drawRoundRect(trashRect.left.toFloat(), trashRect.top.toFloat(), trashRect.right.toFloat(), trashRect.bottom.toFloat(), 14f, 14f, trashPaint)
        canvas.drawText("KEEP", keepRect.centerX() - btnText.measureText("KEEP") / 2f, keepRect.centerY() + 13f, btnText)
        canvas.drawText("TRASH", trashRect.centerX() - btnText.measureText("TRASH") / 2f, trashRect.centerY() + 13f, btnText)
        feedback?.let { canvas.drawText(it, (w - infoPaint.measureText(it)) / 2f, lastH * 0.86f, infoPaint) }
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN || finished) return false
        val x = event.x.toInt(); val y = event.y.toInt()
        val keep = keepRect.contains(x, y)
        val trash = trashRect.contains(x, y)
        if (!keep && !trash) return false
        val expectedKeep = WorkspaceData.SORTER_VAL_ARRAY[index] == 1
        if (keep == expectedKeep) {
            score++
            feedback = "Correct!"
            soundManager.playEffect("audio/tone_correct.wav")
            if (keep && shelf.size < WorkspaceData.SORTER_SHELF_CAPACITY) shelf.add(WorkspaceData.SORTER_WORDS[index])
        } else {
            feedback = "Oops! Try the next one."
            soundManager.playEffect("audio/tone_wrong.wav")
        }
        index++
        if (index >= WorkspaceData.SORTER_WORDS.size) {
            finished = true
            rabbit.mood = if (score == WorkspaceData.SORTER_WORDS.size) RabbitCharacter.Mood.CELEBRATE else RabbitCharacter.Mood.IDLE
        }
        return true
    }
}
