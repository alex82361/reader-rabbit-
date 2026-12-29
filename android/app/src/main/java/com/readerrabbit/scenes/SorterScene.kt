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
 * Faithful port of SORTER.MPS: each round picks a random not-yet-used box
 * (wordAArray/valArray), keep (value 1) or trash (value 0). Correct keeps
 * go on a shelf (capacity 5); when correctOnShelf reaches 5 the round
 * ends with perfectReward. Word *text* is placeholder until the ANG/GRP
 * resource words (10020-10029 / rrWord 2789...) are decoded.
 */
class SorterScene(
    private val soundManager: SoundManager,
    private val art: ArtLoader,
    private val words: List<String> = WorkspaceData.SORTER_WORDS,
    private val valArray: List<Int> = WorkspaceData.SORTER_VAL_ARRAY
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private var order = mutableListOf<Int>() // box indices, random-unseen
    private var pos = 0
    private var correctOnShelf = 0
    private var correctTotal = 0
    private var shelf = mutableListOf<String>()
    private var finished = false
    private var feedback: String? = null
    private var elapsedMs = 0L
    private var lastW = 720
    private var lastH = 1280
    private var keepRect = Rect()
    private var trashRect = Rect()

    private fun resetRound() {
        order = words.indices.shuffled().toMutableList()
        pos = 0; correctOnShelf = 0; correctTotal = 0
        shelf.clear(); finished = false; feedback = null
    }

    private val currentBox: Int get() = order[pos]

    private val titlePaint = Paint().apply { textSize = 48f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val wordPaint = Paint().apply { textSize = 84f; color = Color.YELLOW; isAntiAlias = true; setShadowLayer(4f, 2f, 2f, Color.argb(180, 0, 0, 0)) }
    private val infoPaint = Paint().apply { textSize = 32f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val keepPaint = Paint().apply { color = Color.rgb(0x2E, 0xC4, 0x4E); isAntiAlias = true }
    private val trashPaint = Paint().apply { color = Color.rgb(0xD8, 0x43, 0x43); isAntiAlias = true }
    private val btnText = Paint().apply { textSize = 40f; color = Color.WHITE; isAntiAlias = true }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        resetRound()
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
        canvas.drawText("Shelf: $correctOnShelf / ${WorkspaceData.SORTER_SHELF_CAPACITY}", w - 340f, 120f, infoPaint)
        rabbit.draw(canvas, w * 0.85f, lastH * 0.28f, lastH * 0.14f)

        if (finished) {
            val msg = if (correctOnShelf >= WorkspaceData.SORTER_SHELF_CAPACITY)
                "PERFECT! You filled the shelf!" else "You scored $correctTotal / ${words.size}. Try again!"
            canvas.drawText(msg, (w - infoPaint.measureText(msg)) / 2f, lastH * 0.4f, infoPaint)
            return
        }
        val word = words[currentBox]
        canvas.drawText(word, (w - wordPaint.measureText(word)) / 2f, lastH * 0.38f, wordPaint)
        canvas.drawText("Item ${pos + 1} of ${words.size}", (w - infoPaint.measureText("Item ${pos + 1} of ${words.size}")) / 2f, lastH * 0.46f, infoPaint)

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
        val expectedKeep = valArray[currentBox] == 1
        if (keep == expectedKeep) {
            correctTotal++
            feedback = "Correct!"
            soundManager.playEffect("audio/tone_correct.wav")
            if (keep && correctOnShelf < WorkspaceData.SORTER_SHELF_CAPACITY) {
                shelf.add(words[currentBox]); correctOnShelf++
            }
        } else {
            feedback = "Oops! Try the next one."
            soundManager.playEffect("audio/tone_wrong.wav")
        }
        pos++
        if (correctOnShelf >= WorkspaceData.SORTER_SHELF_CAPACITY || pos >= words.size) {
            finished = true
            rabbit.mood = if (correctOnShelf >= WorkspaceData.SORTER_SHELF_CAPACITY)
                RabbitCharacter.Mood.CELEBRATE else RabbitCharacter.Mood.IDLE
        }
        return true
    }
}
