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

/** Data-driven puzzle scene (DATA107A / DATA109 / DATA203 definitions). */
class PuzzleScene(
    private val soundManager: SoundManager,
    private val art: ArtLoader
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()
    // Optional movie callback: on solving 107A, play its original movie
    // (video/mv107a.mp4) like the CD did.
    private var onMovie: ((String) -> Unit)? = null
    fun setOnMovie(cb: ((String) -> Unit)?) { onMovie = cb }

    private var puzzle: WorkspaceData.Puzzle = WorkspaceData.BRIDGE_107A
    private var buttons = mutableListOf<Pair<String, Rect>>()
    private var feedback: String? = null
    private var feedbackGood = false
    private var elapsedMs = 0L
    private var feedbackStartMs = 0L
    private var solved = false
    private var lastW = 720
    private var lastH = 1280
    // Original voice-acted narration for this workspace (transcribed from the
    // CD GRP packs): intro on show, success/wrong on answer.
    private var introClip: String? = null
    private var successClip: String? = null
    private var wrongClip: String? = null

    private val titlePaint = Paint().apply { textSize = 48f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val promptPaint = Paint().apply { textSize = 36f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val btnPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val goodPaint = Paint().apply { color = Color.rgb(0x2E, 0xC4, 0x4E); isAntiAlias = true }
    private val badPaint = Paint().apply { color = Color.rgb(0xFF, 0x6B, 0x6B); isAntiAlias = true }
    private val btnText = Paint().apply { textSize = 38f; color = Color.WHITE; isAntiAlias = true }
    private val feedbackPaint = Paint().apply { textSize = 40f; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }

    fun load(p: WorkspaceData.Puzzle) {
        puzzle = p; feedback = null; solved = false; buttons.clear()
        when (p.id) {
            "107A" -> { // "Pears of stones..." / "The tree limb is level. We can cross."
                introClip = "audio/speech/ws107a_009.wav"
                successClip = "audio/speech/ws107a_013.wav"
                wrongClip = "audio/speech/ws107a_015.wav"
            }
            "109" -> { // "Could you put the right number plate back up for me?" / "Wow, are you smart?"
                introClip = "audio/speech/ws109_012.wav"
                successClip = "audio/speech/ws109_017.wav"
                wrongClip = "audio/speech/ws109_015.wav"
            }
            "203" -> { // "Oh hello there, dearies!" / "Here's a beetle bag for you, trouble."
                introClip = "audio/speech/ws203_017.wav"
                successClip = "audio/speech/ws203_032.wav"
                wrongClip = "audio/speech/ws203_029.wav"
            }
            else -> { introClip = null; successClip = null; wrongClip = null }
        }
    }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        rabbit.mood = RabbitCharacter.Mood.IDLE
        introClip?.let { soundManager.playEffect(it) }
    }

    override fun onHide() { soundManager.stopMusic() }

    override fun update(dtMs: Long): Boolean {
        elapsedMs += dtMs
        rabbit.update(dtMs)
        if (feedback != null && !feedbackGood && elapsedMs - feedbackStartMs > 1400L) feedback = null
        return true
    }

    override fun render(canvas: Canvas) {
        lastW = canvas.width.toInt(); lastH = canvas.height.toInt()
        background.draw(canvas)
        drawBackButton(canvas, lastW, lastH)
        val w = lastW.toFloat()
        canvas.drawText("Workspace ${puzzle.workspace}", 24f, 120f, titlePaint)
        var y = 190f
        for (line in puzzle.promptLines) {
            canvas.drawText(line, (w - promptPaint.measureText(line)) / 2f, y, promptPaint)
            y += 48f
        }
        rabbit.draw(canvas, w * 0.85f, lastH * 0.30f, lastH * 0.14f)

        val bw = w * 0.72f; val bh = 80f
        val list = mutableListOf<Pair<String, Rect>>()
        puzzle.choices.forEachIndexed { i, choice ->
            val rect = Rect(((w - bw) / 2f).toInt(), (y + 20f + i * (bh + 16f)).toInt(),
                ((w + bw) / 2f).toInt(), (y + 20f + i * (bh + 16f) + bh).toInt())
            canvas.drawRoundRect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(),
                14f, 14f, if (solved && i == puzzle.correctIndex) goodPaint else btnPaint)
            val tw = btnText.measureText(choice)
            canvas.drawText(choice, rect.centerX() - tw / 2f, rect.centerY() + 12f, btnText)
            list.add(choice to rect)
        }
        buttons = list
        feedback?.let {
            feedbackPaint.color = if (feedbackGood) Color.GREEN else Color.rgb(0xFF, 0x6B, 0x6B)
            canvas.drawText(it, (w - feedbackPaint.measureText(it)) / 2f, lastH * 0.92f, feedbackPaint)
        }
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN || solved) return false
        val x = event.x.toInt(); val y = event.y.toInt()
        buttons.forEachIndexed { i, (_, rect) ->
            if (rect.contains(x, y)) {
                if (i == puzzle.correctIndex) {
                    solved = true; feedback = puzzle.rewardText; feedbackGood = true
                    rabbit.mood = RabbitCharacter.Mood.CELEBRATE
                    successClip?.let { soundManager.playEffect(it) }
                        ?: soundManager.playEffect("audio/tone_correct.wav")
                    if (puzzle.id == "107A") onMovie?.invoke("video/mv107a.mp4")
                } else {
                    feedback = "Try again!"; feedbackGood = false
                    rabbit.mood = RabbitCharacter.Mood.SAD
                    wrongClip?.let { soundManager.playEffect(it) }
                        ?: soundManager.playEffect("audio/tone_wrong.wav")
                }
                feedbackStartMs = elapsedMs
                return true
            }
        }
        return false
    }
}
