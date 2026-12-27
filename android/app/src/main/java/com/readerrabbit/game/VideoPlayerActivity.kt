package com.readerrabbit.game

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Plays a bundled MP4 extracted from the original CD's Smacker (.SMK)
 * movies (converted with ffmpeg to H.264/AAC, since Android's MediaPlayer
 * cannot decode Smacker). Extracted to a cache file first, because
 * MediaPlayer cannot open `assets://` URIs on all devices.
 *
 * Tapping the video, or its natural end, finishes the activity and
 * returns to the game menu.
 */
class VideoPlayerActivity : Activity(), SurfaceHolder.Callback {

    private var player: MediaPlayer? = null
    private var surfaceView: SurfaceView? = null
    private var surfaceReady = false
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = FrameLayout(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        surfaceView = SurfaceView(this).apply {
            holder.addCallback(this@VideoPlayerActivity)
            setOnClickListener { finish() } // tap to return to menu
        }
        layout.addView(surfaceView)
        layout.addView(TextView(this).apply {
            text = "▶ Playing… tap to return to menu"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 16f
            setPadding(16, 16, 16, 16)
        })
        setContentView(layout)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        startPlayback()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopPlayback()
    }

    private fun startPlayback() {
        if (!surfaceReady || started) return
        val assetPath = intent.getStringExtra(EXTRA_ASSET) ?: "video/intro.mp4"
        val file = try {
            val dest = java.io.File(cacheDir, assetPath.replace('/', '_'))
            if (!dest.isFile || dest.length() == 0L) {
                assets.open(assetPath).use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                }
            }
            dest
        } catch (e: Exception) {
            android.util.Log.w(TAG, "video asset missing: $assetPath", e)
            finish(); return
        }
        try {
            player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setDisplay(surfaceView?.holder)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { finish() }
                setOnErrorListener { _, _, _ -> finish(); true }
                isLooping = false
                prepareAsync()
            }
            started = true
        } catch (e: Exception) {
            android.util.Log.w(TAG, "could not play $assetPath", e)
            finish()
        }
    }

    private fun stopPlayback() {
        try { player?.stop() } catch (ignored: Exception) {}
        try { player?.release() } catch (ignored: Exception) {}
        player = null
    }

    override fun onPause() {
        super.onPause()
        try { player?.pause() } catch (ignored: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        if (started) try { player?.start() } catch (ignored: Exception) {}
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "VideoPlayer"
        const val EXTRA_ASSET = "asset_path"
        fun start(context: Context, assetPath: String) {
            context.startActivity(Intent(context, VideoPlayerActivity::class.java)
                .putExtra(EXTRA_ASSET, assetPath))
        }
    }
}
