package com.readerrabbit.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect

/**
 * Frame-based sprite animation driven by elapsed milliseconds.
 * Frames are Bitmaps (decoded from real game artwork or generated poses);
 * [update] advances the playhead and [draw] renders the current frame.
 */
class AnimatedSprite(
    private val frames: List<Bitmap>,
    private val fps: Float = 8f,
    private var looping: Boolean = true
) {
    private var elapsedMs = 0f
    private var finished = false

    val isFinished: Boolean get() = finished && !looping

    /** Current frame index (0-based). */
    val frameIndex: Int
        get() {
            if (frames.isEmpty()) return 0
            val idx = (elapsedMs * fps / 1000f).toInt()
            return if (looping) idx % frames.size else idx.coerceAtMost(frames.size - 1)
        }

    fun update(dtMs: Long) {
        if (frames.isEmpty() || (finished && !looping)) return
        elapsedMs += dtMs
        if (!looping && elapsedMs * fps / 1000f >= frames.size) finished = true
    }

    fun reset() {
        elapsedMs = 0f
        finished = false
    }

    fun setLooping(loop: Boolean) {
        looping = loop
        if (loop) finished = false
    }

    fun draw(canvas: Canvas, x: Float, y: Float, width: Float, height: Float) {
        if (frames.isEmpty()) return
        val bmp = frames[frameIndex]
        val dst = Rect(x.toInt(), y.toInt(), (x + width).toInt(), (y + height).toInt())
        canvas.drawBitmap(bmp, null, dst, null)
    }
}
