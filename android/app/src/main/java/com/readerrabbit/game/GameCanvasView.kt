package com.readerrabbit.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.SurfaceHolder
import com.readerrabbit.anim.ArtLoader
import com.readerrabbit.assets.AssetLoader
import com.readerrabbit.assets.SoundManager
import com.readerrabbit.scenes.Scene
import com.readerrabbit.scenes.SceneManager
import com.readerrabbit.scenes.MenuScene
import com.readerrabbit.scenes.LetterGameScene
import com.readerrabbit.scenes.WordBuildingScene
import com.readerrabbit.scenes.MathScene

const val TAG_CANVAS = "GameCanvasView"

class GameCanvasView(context: Context, private val assetLoader: AssetLoader, private val soundManager: SoundManager) : SurfaceView(context) {

    private val sceneManager = SceneManager()
    private val art = ArtLoader(context.assets)
    private val menuScene = MenuScene(assetLoader, soundManager, art)
    private val letterScene = LetterGameScene(assetLoader, soundManager, art)
    private val wordScene = WordBuildingScene(assetLoader, soundManager, art)
    private val mathScene = MathScene(assetLoader, soundManager, art)

    private var running = false
    private var gameThread: Thread? = null

    private var width = 0
    private var height = 0
    private var frameCount = 0

    init {
        sceneManager.show(menuScene, "MenuScene")

        holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                Log.d(TAG_CANVAS, "Surface created")
                start()
            }
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {}
            override fun surfaceDestroyed(holder: SurfaceHolder) {
                Log.d(TAG_CANVAS, "Surface destroyed")
                stop()
            }
        })

        setOnTouchListener { v, event ->
            handleTouch(event)
            true
        }
    }

    private fun handleTouch(event: MotionEvent) {
        if (event.action != MotionEvent.ACTION_DOWN) return
        val current = sceneManager.currentScene
        if (current == null) return

        if (current == menuScene) {
            val label = menuScene.buttonTouchedAt(event.x, event.y)
            when (label) {
                "Letter Game" -> sceneManager.show(letterScene, "LetterGameScene")
                "Word Building" -> sceneManager.show(wordScene, "WordBuildingScene")
                "Math" -> sceneManager.show(mathScene, "MathScene")
            }
            if (label != null) soundManager.playEffect("audio/ws109p.wav")
            return
        }
        // Back button in top-left corner returns to the menu.
        if (Scene.backRect(width, height).contains(event.x.toInt(), event.y.toInt())) {
            sceneManager.show(menuScene, "MenuScene")
            soundManager.playEffect("audio/ws109p.wav")
            return
        }
        current.onTouch(event)
    }

    fun start() {
        if (gameThread != null) return
        running = true
        gameThread = Thread {
            try {
                loop()
            } catch (e: Exception) {
                Log.e(TAG_CANVAS, "Game loop failed", e)
            }
        }
        gameThread!!.isDaemon = true
        gameThread!!.start()
    }

    fun stop() {
        running = false
        val t = gameThread
        gameThread = null
        if (t != null) {
            t.interrupt()
            try {
                t.join(1000)
            } catch (ignored: InterruptedException) {}
        }
    }

    private fun loop() {
        var lastTime = System.currentTimeMillis()
        while (running) {
            val now = System.currentTimeMillis()
            val dt = now - lastTime
            lastTime = now
            if (dt < 16) {
                try {
                    Thread.sleep(16 - dt)
                } catch (ignored: InterruptedException) {}
            }

            if (!holder.surface.isValid) continue

            val current = sceneManager.currentScene
            if (current != null) {
                current.update(dt.coerceIn(0L, 100L))
            }

            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas(null)
                if (canvas != null) {
                    canvas.drawColor(Color.WHITE)
                    width = canvas.width
                    height = canvas.height
                    if (current != null) {
                        current.render(canvas)
                    }
                    frameCount++
                    if (frameCount == 1 || frameCount % 60 == 0) {
                        Log.d(TAG_CANVAS, "Frame $frameCount rendered (${width}x$height) scene=$current")
                    }
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
        }
    }

    constructor(context: Context, attr: AttributeSet) : this(context, AssetLoader(context.assets), SoundManager(context, context.assets))
}
