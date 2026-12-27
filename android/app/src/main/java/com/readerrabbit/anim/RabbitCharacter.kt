package com.readerrabbit.anim

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.sin

/**
 * Reader Rabbit character rendered as vector art and animated with a
 * time-based pose system: IDLE (gentle bob), HOP (squash & stretch),
 * CELEBRATE (arms up, bouncing), SAD (slumped, drooping ears).
 * The pose is a pure function of [elapsedMs], so animation is smooth at
 * any frame rate and scrubs correctly with delta-time updates.
 */
class RabbitCharacter {

    enum class Mood { IDLE, HOP, CELEBRATE, SAD }

    var mood: Mood = Mood.IDLE
    private var elapsedMs = 0.0

    private val fur = Paint().apply { color = Color.rgb(0xE8, 0xE8, 0xE8); isAntiAlias = true }
    private val furShade = Paint().apply { color = Color.rgb(0xC8, 0xC8, 0xD0); isAntiAlias = true }
    private val innerEar = Paint().apply { color = Color.rgb(0xF2, 0x8B, 0xA8); isAntiAlias = true }
    private val red = Paint().apply { color = Color.rgb(0xE0, 0x30, 0x30); isAntiAlias = true }
    private val dark = Paint().apply { color = Color.rgb(0x30, 0x30, 0x30); isAntiAlias = true }
    private val white = Paint().apply { color = Color.WHITE; isAntiAlias = true }
    private val nose = Paint().apply { color = Color.rgb(0xF2, 0x6B, 0x8B); isAntiAlias = true }
    private val whiskerPaint = Paint().apply { color = Color.rgb(0xB0, 0xB0, 0xB0); strokeWidth = 2f; isAntiAlias = true }

    fun update(dtMs: Long) {
        elapsedMs += dtMs
    }

    /** Vertical offset (px) the whole body sits above its anchor, from the pose cycle. */
    private fun lift(): Float = when (mood) {
        // Bob upward only (0..6 px): a raw sine went negative and sank
        // the rabbit below its feet half the cycle.
        Mood.IDLE -> (sin(elapsedMs / 450.0).toFloat() * 0.5f + 0.5f) * 6f
        Mood.HOP -> {
            val t = (elapsedMs % 600.0) / 600.0 // 0..1 hop cycle
            if (t < 0.35) sin(t / 0.35 * PI).toFloat() * 46f else 0f
        }
        Mood.CELEBRATE -> Math.abs(sin(elapsedMs / 160.0)).toFloat() * 22f
        Mood.SAD -> 0f
    }

    /** Squash factor (1 = normal) applied to the body height. */
    private fun squash(): Float = when (mood) {
        Mood.HOP -> {
            val t = (elapsedMs % 600.0) / 600.0
            if (t < 0.15) 0.86f else if (t < 0.35) 1.06f else 1f
        }
        else -> 1f
    }

    /** Draws the rabbit centered on (cx, baseY) (feet on baseY), scaled to [height]. */
    fun draw(canvas: Canvas, cx: Float, baseY: Float, height: Float) {
        val w = height * 0.62f
        val lift = lift()
        val sq = squash()
        val bodyH = height * sq
        val bodyW = w / sq.coerceAtLeast(0.8f) // widen when squashed
        val feetY = baseY - lift
        val bodyTop = feetY - bodyH

        // --- ears (drawn behind head) ---
        val earW = bodyW * 0.16f
        val earH = bodyH * 0.55f
        val earTilt = if (mood == Mood.SAD) 0.5f else 0.18f
        drawEar(canvas, cx - bodyW * 0.18f, bodyTop + bodyH * 0.18f, earW, earH, -earTilt)
        drawEar(canvas, cx + bodyW * 0.18f, bodyTop + bodyH * 0.18f, earW, earH, earTilt)

        // --- feet ---
        val footW = bodyW * 0.30f
        val footH = bodyH * 0.10f
        canvas.drawOval(cx - bodyW * 0.38f - footW * 0.5f, feetY - footH, cx - bodyW * 0.38f + footW * 0.5f, feetY, furShade)
        canvas.drawOval(cx + bodyW * 0.38f - footW * 0.5f, feetY - footH, cx + bodyW * 0.38f + footW * 0.5f, feetY, furShade)

        // --- body ---
        val bodyRect = floatArrayOf(cx - bodyW * 0.5f, bodyTop + bodyH * 0.30f, cx + bodyW * 0.5f, feetY - footH * 0.4f)
        canvas.drawRoundRect(bodyRect[0], bodyRect[1], bodyRect[2], bodyRect[3], bodyW * 0.28f, bodyW * 0.28f, fur)

        // --- belly patch ---
        canvas.drawOval(cx - bodyW * 0.22f, bodyTop + bodyH * 0.52f, cx + bodyW * 0.22f, feetY - footH * 0.5f, white)

        // --- arms ---
        val armLift = if (mood == Mood.CELEBRATE) -bodyH * 0.30f else bodyH * 0.12f
        val armSwing = if (mood == Mood.HOP) sin(elapsedMs / 120.0).toFloat() * 0.25f else 0f
        drawArm(canvas, cx - bodyW * 0.48f, bodyTop + bodyH * 0.42f + armLift, -0.5f + armSwing, bodyH * 0.24f)
        drawArm(canvas, cx + bodyW * 0.48f, bodyTop + bodyH * 0.42f + armLift, 0.5f - armSwing, bodyH * 0.24f)

        // --- head ---
        val headR = bodyW * 0.34f
        val headY = bodyTop + bodyH * 0.16f
        canvas.drawCircle(cx, headY, headR, fur)
        // muzzle
        canvas.drawOval(cx - headR * 0.42f, headY + headR * 0.18f, cx + headR * 0.42f, headY + headR * 0.62f, white)
        // eyes
        val eyeDX = headR * 0.38f
        val eyeY = headY - headR * 0.12f
        canvas.drawCircle(cx - eyeDX, eyeY, headR * 0.13f, dark)
        canvas.drawCircle(cx + eyeDX, eyeY, headR * 0.13f, dark)
        canvas.drawCircle(cx - eyeDX + headR * 0.04f, eyeY - headR * 0.04f, headR * 0.045f, white)
        canvas.drawCircle(cx + eyeDX + headR * 0.04f, eyeY - headR * 0.04f, headR * 0.045f, white)
        // nose + mouth
        canvas.drawCircle(cx, headY + headR * 0.28f, headR * 0.10f, nose)
        val mouth = Path().apply {
            moveTo(cx, headY + headR * 0.38f)
            cubicTo(cx - headR * 0.22f, headY + headR * 0.55f, cx - headR * 0.30f, headY + headR * 0.42f, cx - headR * 0.22f, headY + headR * 0.30f)
            moveTo(cx, headY + headR * 0.38f)
            cubicTo(cx + headR * 0.22f, headY + headR * 0.55f, cx + headR * 0.30f, headY + headR * 0.42f, cx + headR * 0.22f, headY + headR * 0.30f)
        }
        canvas.drawPath(mouth, dark)
        // whiskers
        for (side in listOf(-1f, 1f)) {
            canvas.drawLine(cx + side * headR * 0.3f, headY + headR * 0.25f, cx + side * headR * 0.75f, headY + headR * 0.20f, whiskerPaint)
            canvas.drawLine(cx + side * headR * 0.3f, headY + headR * 0.35f, cx + side * headR * 0.75f, headY + headR * 0.38f, whiskerPaint)
        }

        // --- red overalls + shirt collar ---
        val overallTop = bodyTop + bodyH * 0.34f
        canvas.drawRoundRect(cx - bodyW * 0.36f, overallTop, cx + bodyW * 0.36f, feetY - footH * 0.4f, bodyW * 0.12f, bodyW * 0.12f, red)
        canvas.drawRect(cx - bodyW * 0.20f, overallTop - bodyH * 0.04f, cx - bodyW * 0.10f, overallTop + bodyH * 0.16f, red)
        canvas.drawRect(cx + bodyW * 0.10f, overallTop - bodyH * 0.04f, cx + bodyW * 0.20f, overallTop + bodyH * 0.16f, red)
        // collar
        canvas.drawOval(cx - headR * 0.55f, headY + headR * 0.42f, cx + headR * 0.55f, headY + headR * 0.85f, red)
    }

    private fun drawEar(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, tilt: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(tilt * 57.3f)
        canvas.drawRoundRect(-w * 0.5f, -h, w * 0.5f, 0f, w * 0.4f, w * 0.4f, fur)
        canvas.drawRoundRect(-w * 0.28f, -h * 0.85f, w * 0.28f, -h * 0.12f, w * 0.25f, w * 0.25f, innerEar)
        canvas.restore()
    }

    private fun drawArm(canvas: Canvas, x: Float, y: Float, angle: Float, len: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle * 57.3f)
        canvas.drawRoundRect(-len * 0.16f, 0f, len * 0.16f, len, len * 0.14f, len * 0.14f, furShade)
        canvas.drawCircle(0f, len, len * 0.18f, fur)
        canvas.restore()
    }
}
