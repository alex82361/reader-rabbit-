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
import kotlin.math.sin

/**
 * Workspace hub (the LABRNTH / hub navigation of the original CD):
 * pick a grade, then a workspace number. Mirrors the original
 * 101-119 / 201-219 / 301-319 / 501-519 workspace numbering.
 */
class HubScene(
    private val soundManager: SoundManager,
    private val art: ArtLoader,
    private val onWorkspace: (Int) -> Unit
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private var grade: WorkspaceData.Grade? = null
    private var gradeButtons: List<Pair<WorkspaceData.Grade, Rect>> = emptyList()
    private var wsButtons: List<Pair<Int, Rect>> = emptyList()
    private var elapsedMs = 0L
    private var lastW = 720
    private var lastH = 1280

    private val titlePaint = Paint().apply { textSize = 56f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val btnPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val selPaint = Paint().apply { color = Color.rgb(0xF2, 0xB8, 0x2D); isAntiAlias = true }
    private val btnText = Paint().apply { textSize = 36f; color = Color.WHITE; isAntiAlias = true }
    private val infoPaint = Paint().apply { textSize = 28f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(3f, 1f, 1f, Color.argb(160, 0, 0, 0)) }

    /** Pre-select a grade (used by the Menu's "2nd Grade" entry). */
    fun selectGrade(g: WorkspaceData.Grade) { grade = g }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        rabbit.mood = RabbitCharacter.Mood.HOP
    }

    override fun onHide() { soundManager.stopMusic() }

    override fun update(dtMs: Long): Boolean {
        elapsedMs += dtMs
        rabbit.update(dtMs)
        return true
    }

    override fun render(canvas: Canvas) {
        lastW = canvas.width.toInt(); lastH = canvas.height.toInt()
        background.draw(canvas)
        drawBackButton(canvas, lastW, lastH)
        val w = lastW.toFloat(); val h = lastH.toFloat()
        val bob = sin(elapsedMs / 420.0).toFloat() * 6f
        canvas.drawText("Workspace Hub", w / 2f - titlePaint.measureText("Workspace Hub") / 2f, 150f + bob, titlePaint)
        rabbit.draw(canvas, w / 2f, h * 0.30f, h * 0.16f)

        val list = mutableListOf<Pair<WorkspaceData.Grade, Rect>>()
        val bw = w * 0.62f; val bh = 76f
        WorkspaceData.Grade.entries.forEachIndexed { i, g ->
            val rect = Rect(((w - bw) / 2f).toInt(), (h * 0.38f + i * (bh + 16f)).toInt(),
                ((w + bw) / 2f).toInt(), (h * 0.38f + i * (bh + 16f) + bh).toInt())
            canvas.drawRoundRect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(),
                14f, 14f, if (grade == g) selPaint else btnPaint)
            val tw = btnText.measureText(g.label); canvas.drawText(g.label, rect.centerX() - tw / 2f, rect.centerY() + 12f, btnText)
            list.add(g to rect)
        }
        gradeButtons = list

        val g = grade
        if (g != null) {
            val ids = (g.first..g.last).toList()
            val cols = 5
            val bw2 = ((w - 80f) / cols).toInt()
            val ws = mutableListOf<Pair<Int, Rect>>()
            ids.forEachIndexed { i, id ->
                val col = i % cols; val row = i / cols
                val rect = Rect(40 + col * bw2, (h * 0.38f + 4 * (76f + 16f) + 24f + row * (bw2 * 0.8f + 12f)).toInt(),
                    40 + col * bw2 + bw2 - 8, (h * 0.38f + 4 * (76f + 16f) + 24f + row * (bw2 * 0.8f + 12f) + bw2 * 0.8f).toInt())
                canvas.drawRoundRect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(),
                    12f, 12f, btnPaint)
                val tw = btnText.measureText(id.toString())
                canvas.drawText(id.toString(), rect.centerX() - tw / 2f, rect.centerY() + 12f, btnText)
                ws.add(id to rect)
            }
            wsButtons = ws
            val hint = "Tap a workspace to visit it!"
            canvas.drawText(hint, w / 2f - infoPaint.measureText(hint) / 2f, h - 40f, infoPaint)
        }
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        val x = event.x.toInt(); val y = event.y.toInt()
        for ((g, rect) in gradeButtons) if (rect.contains(x, y)) {
            grade = g; soundManager.playEffect("audio/ws109p.wav"); return true
        }
        for ((id, rect) in wsButtons) if (rect.contains(x, y)) {
            soundManager.playEffect("audio/ws109p.wav")
            onWorkspace(id)
            return true
        }
        return false
    }
}
