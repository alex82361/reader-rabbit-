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
 * Labyrinth navigation (LABRNTH1.MPS / LABRNTH2.MPS): walk the rabbit on a
 * grid; stepping on a workspace node opens that workspace.
 */
class MazeScene(
    private val soundManager: SoundManager,
    private val art: ArtLoader,
    private val onWorkspace: (Int) -> Unit
) : Scene() {

    private val background = BackgroundHelper(art, "images/auto256.png")
    private val rabbit = RabbitCharacter()

    private val cols = 7
    private val rows = 5
    // 0 = path, 1 = wall, 2 = workspace node
    private val grid = listOf(
        intArrayOf(0, 1, 0, 0, 1, 0, 2),
        intArrayOf(0, 1, 0, 1, 1, 0, 0),
        intArrayOf(2, 0, 0, 0, 2, 0, 0),
        intArrayOf(0, 1, 1, 0, 1, 1, 0),
        intArrayOf(0, 0, 0, 0, 0, 0, 2)
    )
    private val nodeIds = mapOf(6 to 101, 0 to 102, 4 to 103, 6 to 104) // fallback handled below
    private var px = 0
    private var py = 0
    private var lastW = 720
    private var lastH = 1280
    private var padRects = mapOf<String, Rect>()

    private val titlePaint = Paint().apply { textSize = 48f; color = Color.WHITE; isAntiAlias = true; setShadowLayer(4f, 1f, 1f, Color.argb(160, 0, 0, 0)) }
    private val wallPaint = Paint().apply { color = Color.rgb(0x6B, 0x4F, 0x2E); isAntiAlias = true }
    private val pathPaint = Paint().apply { color = Color.rgb(0xC9, 0xA9, 0x6B); isAntiAlias = true }
    private val nodePaint = Paint().apply { color = Color.rgb(0xF2, 0xB8, 0x2D); isAntiAlias = true }
    private val padPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val padText = Paint().apply { textSize = 44f; color = Color.WHITE; isAntiAlias = true }

    override fun onShow() {
        soundManager.playMusic("audio/autoloop.wav")
        px = 0; py = 0; rabbit.mood = RabbitCharacter.Mood.IDLE
    }

    override fun onHide() { soundManager.stopMusic() }

    override fun update(dtMs: Long): Boolean { rabbit.update(dtMs); return true }

    private fun cellRect(w: Int, h: Int, cx: Int, cy: Int): Rect {
        val cell = minOf((w * 0.8f).toInt() / cols, (h * 0.45f).toInt() / rows)
        val ox = (w - cell * cols) / 2
        val oy = (h * 0.22f).toInt()
        return Rect(ox + cx * cell, oy + cy * cell, ox + (cx + 1) * cell, oy + (cy + 1) * cell)
    }

    override fun render(canvas: Canvas) {
        lastW = canvas.width.toInt(); lastH = canvas.height.toInt()
        background.draw(canvas)
        drawBackButton(canvas, lastW, lastH)
        canvas.drawText("Labyrinth", 24f, 120f, titlePaint)
        for (y in 0 until rows) for (x in 0 until cols) {
            val r = cellRect(lastW, lastH, x, y)
            val fill = when (grid[y][x]) { 1 -> wallPaint; 2 -> nodePaint; else -> pathPaint }
            canvas.drawRect(r, fill)
            canvas.drawRect(r, Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE })
        }
        val pr = cellRect(lastW, lastH, px, py)
        rabbit.draw(canvas, pr.centerX().toFloat(), pr.centerY().toFloat(), pr.height() * 0.9f)

        val padW = (lastW * 0.18f).toInt().coerceAtLeast(90)
        val baseY = (lastH * 0.78f).toInt()
        val cx = lastW / 2
        val dirs = mapOf(
            "↑" to Rect(cx - padW / 2, baseY - padW, cx + padW / 2, baseY),
            "←" to Rect(cx - padW * 3 / 2 - 8, baseY, cx - padW / 2 - 8, baseY + padW),
            "↓" to Rect(cx - padW / 2, baseY, cx + padW / 2, baseY + padW),
            "→" to Rect(cx + padW / 2 + 8, baseY, cx + padW * 3 / 2 + 8, baseY + padW)
        )
        padRects = dirs
        for ((label, r) in dirs) {
            canvas.drawRoundRect(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat(), 12f, 12f, padPaint)
            canvas.drawText(label, r.centerX() - padText.measureText(label) / 2f, r.centerY() + 15f, padText)
        }
    }

    private fun move(dx: Int, dy: Int) {
        val nx = px + dx; val ny = py + dy
        if (nx !in 0 until cols || ny !in 0 until rows) return
        if (grid[ny][nx] == 1) { soundManager.playEffect("audio/tone_wrong.wav"); return }
        px = nx; py = ny
        soundManager.playEffect("audio/ws109p.wav")
        if (grid[py][px] == 2) {
            val id = 101 + (py * cols + px) % 19
            onWorkspace(id)
        }
    }

    override fun onTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        val x = event.x.toInt(); val y = event.y.toInt()
        for ((label, r) in padRects) if (r.contains(x, y)) {
            when (label) { "↑" -> move(0, -1); "↓" -> move(0, 1); "←" -> move(-1, 0); "→" -> move(1, 0) }
            return true
        }
        return false
    }
}
