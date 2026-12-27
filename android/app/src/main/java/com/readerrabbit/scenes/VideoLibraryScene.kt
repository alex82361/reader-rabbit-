package com.readerrabbit.scenes

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.readerrabbit.assets.SoundManager

/**
 * Library of every movie from the original CD (37 Smacker .SMK files,
 * converted to H.264 MP4 in assets/video/). Tapping a row launches the
 * VideoPlayerActivity for that clip.
 */
class VideoLibraryScene(
    private val soundManager: SoundManager,
    private val onSelectVideo: (String) -> Unit
) : Scene() {

    data class Video(val title: String, val path: String)

    val videos = listOf(
        // Opening
        Video("🎬 Intro Video (OPENERS)", "video/intro.mp4"),
        Video("Opening (Full) - OPENERF", "video/opening_full.mp4"),
        Video("Comet", "video/comet.mp4"),
        Video("The Learning Company Intro", "video/tlcin.mp4"),
        Video("241110", "video/241110.mp4"),
        Video("MV107A", "video/mv107a.mp4"),
        // Clock hours
        Video("Clock: 1 o'clock", "video/clock_01.mp4"),
        Video("Clock: 2 o'clock", "video/clock_02.mp4"),
        Video("Clock: 3 o'clock", "video/clock_03.mp4"),
        Video("Clock: 4 o'clock", "video/clock_04.mp4"),
        Video("Clock: 5 o'clock", "video/clock_05.mp4"),
        Video("Clock: 6 o'clock", "video/clock_06.mp4"),
        Video("Clock: 7 o'clock", "video/clock_07.mp4"),
        Video("Clock: 8 o'clock", "video/clock_08.mp4"),
        Video("Clock: 9 o'clock", "video/clock_09.mp4"),
        Video("Clock: 10 o'clock", "video/clock_10.mp4"),
        Video("Clock: 11 o'clock", "video/clock_11.mp4"),
        Video("Clock: 12 o'clock", "video/clock_12.mp4"),
        // Finale
        Video("🎉 Finale (TFINALE)", "video/finale.mp4"),
        Video("Finale: FOJ2", "video/foj2.mp4"),
        Video("Finale: FOJ6", "video/foj6.mp4"),
        Video("Finale: TFB1", "video/tfb1.mp4"),
        Video("Finale: TFB2", "video/tfb2.mp4"),
        Video("Finale: TFB3", "video/tfb3.mp4"),
        Video("Finale: TFMAT1", "video/tfmat1.mp4"),
        Video("Finale: TFMAT2", "video/tfmat2.mp4"),
        Video("Finale: TOJ3", "video/toj3.mp4"),
        // Transit / run-in / run-out
        Video("Transit: BTRUNIN", "video/btrunin.mp4"),
        Video("Transit: BTRUNOUT", "video/btrunout.mp4"),
        Video("Transit: OTRUNIN", "video/otrunin.mp4"),
        Video("Transit: OTRUNOUT", "video/otrunout.mp4"),
        Video("Transit: PTRUNIN", "video/ptrunin.mp4"),
        Video("Transit: PTRUNOUT", "video/ptrunout.mp4"),
        Video("Transit: RTRUNINA", "video/rtrunina.mp4"),
        Video("Transit: RTRUNINB", "video/rtruninb.mp4"),
        Video("Transit: RTRUNOTC", "video/rtrunotc.mp4"),
        Video("Transit: RTRUNOUT", "video/rtrunout.mp4")
    )

    private var rows: List<Pair<Video, Rect>> = emptyList()

    private val titlePaint = Paint().apply {
        textSize = 44f; color = Color.WHITE; isAntiAlias = true
        setShadowLayer(5f, 2f, 2f, Color.argb(160, 0, 0, 0))
    }
    private val rowPaint = Paint().apply { color = Color.rgb(0x3C, 0x8A, 0xFF); isAntiAlias = true }
    private val rowText = Paint().apply { textSize = 30f; color = Color.WHITE; isAntiAlias = true }

    fun videoTouchedAt(x: Float, y: Float): String? {
        val hit = rows.firstOrNull { it.second.contains(x.toInt(), y.toInt()) }
        if (hit != null) {
            soundManager.playEffect("audio/ws109p.wav")
            onSelectVideo(hit.first.path)
            return hit.first.path
        }
        return null
    }

    override fun render(canvas: Canvas) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        canvas.drawColor(Color.rgb(0x1B, 0x4B, 0x9E))
        canvas.drawText("🎥 Video Library", w / 2f - titlePaint.measureText("🎥 Video Library") / 2f, 170f, titlePaint)
        drawBackButton(canvas, canvas.width, canvas.height)

        val rowH = 56f
        val startY = 200f
        val list = mutableListOf<Pair<Video, Rect>>()
        for ((i, video) in videos.withIndex()) {
            val top = startY + i * rowH
            if (top > h - 20f) break
            val rect = Rect(40, top.toInt(), (w - 40f).toInt(), (top + rowH - 6f).toInt())
            canvas.drawRoundRect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(), 12f, 12f, rowPaint)
            canvas.drawText(video.title, rect.left + 16f, rect.centerY().toFloat() + 10f, rowText)
            list.add(video to rect)
        }
        rows = list
    }
}
