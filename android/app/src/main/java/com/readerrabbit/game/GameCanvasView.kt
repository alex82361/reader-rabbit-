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
import com.readerrabbit.assets.SpeechManager
import com.readerrabbit.scenes.Scene
import com.readerrabbit.scenes.SceneManager
import com.readerrabbit.scenes.MenuScene
import com.readerrabbit.scenes.LetterGameScene
import com.readerrabbit.scenes.WordBuildingScene
import com.readerrabbit.scenes.MathScene
import com.readerrabbit.scenes.VideoLibraryScene
import com.readerrabbit.scenes.HubScene
import com.readerrabbit.scenes.PuzzleScene
import com.readerrabbit.scenes.SorterScene
import com.readerrabbit.scenes.MazeScene
import com.readerrabbit.scenes.ReaderScene
import com.readerrabbit.scenes.KeyboardScene
import com.readerrabbit.scenes.WorkspaceData

const val TAG_CANVAS = "GameCanvasView"

class GameCanvasView(context: Context, private val assetLoader: AssetLoader, private val soundManager: SoundManager) : SurfaceView(context) {

    private val sceneManager = SceneManager()
    private val art = ArtLoader(context.assets)
    private val speechManager = SpeechManager(context, soundManager)
    private val menuScene = MenuScene(assetLoader, soundManager, art)
    private val letterScene = LetterGameScene(assetLoader, soundManager, speechManager, art) { path ->
        VideoPlayerActivity.start(context, path)
    }
    private val wordScene = WordBuildingScene(assetLoader, soundManager, speechManager, art)
    private val mathScene = MathScene(assetLoader, soundManager, speechManager, art, onMovie = { path ->
        VideoPlayerActivity.start(context, path)
    })
    private val videoLibraryScene = VideoLibraryScene(soundManager) { path ->
        VideoPlayerActivity.start(context, path)
    }
    private val hubScene = HubScene(soundManager, art) { id -> openWorkspace(id) }
    private val puzzleScene = PuzzleScene(soundManager, art).also {
        it.setOnMovie { path -> VideoPlayerActivity.start(context, path) }
    }
    private val sorterScene = SorterScene(soundManager, art)
    private val mazeScene = MazeScene(soundManager, art) { id -> openWorkspace(id) }
    private val readerScene = ReaderScene(soundManager, speechManager, art)
    private val keyboardScene = KeyboardScene(soundManager, speechManager, art)
    // 2nd-grade (201-219) instances with grade-2 word sets / ranges.
    private val reader2Scene = ReaderScene(soundManager, speechManager, art,
        WorkspaceData.GRADE2_READER_WORDS, "Reader — 2nd Grade")
    private val word2Scene = WordBuildingScene(assetLoader, soundManager, speechManager, art,
        WorkspaceData.GRADE2_WORDS)
    private val math2Scene = MathScene(assetLoader, soundManager, speechManager, art, onMovie = { path ->
        VideoPlayerActivity.start(context, path)
    }, grade2 = true)
    private val sorter2Scene = SorterScene(soundManager, art,
        WorkspaceData.GRADE2_SORTER_WORDS, WorkspaceData.GRADE2_SORTER_VAL_ARRAY)

    /** Route a workspace number to its faithful scene (see WorkspaceData). */
    private fun openWorkspace(id: Int) {
        when (id) {
            107 -> { puzzleScene.load(WorkspaceData.BRIDGE_107A); sceneManager.show(puzzleScene, "PuzzleScene") }
            109 -> { puzzleScene.load(WorkspaceData.JULIUS_109); sceneManager.show(puzzleScene, "PuzzleScene") }
            203 -> { puzzleScene.load(WorkspaceData.GRAPHIC_203); sceneManager.show(puzzleScene, "PuzzleScene") }
            // ---- 2nd grade (201-219); 203 is the only script shipped on the CD ----
            219 -> { puzzleScene.load(WorkspaceData.GARDEN_219); sceneManager.show(puzzleScene, "PuzzleScene") }
            201, 205, 211, 215 -> sceneManager.show(reader2Scene, "ReaderScene")
            202, 206, 212, 216 -> sceneManager.show(word2Scene, "WordBuildingScene")
            204, 209, 213, 217 -> sceneManager.show(math2Scene, "MathScene")
            207, 214 -> sceneManager.show(keyboardScene, "KeyboardScene")
            208 -> sceneManager.show(mazeScene, "MazeScene")
            210, 218 -> sceneManager.show(sorter2Scene, "SorterScene")
            310, 510 -> sceneManager.show(sorterScene, "SorterScene")
            308, 508 -> sceneManager.show(mazeScene, "MazeScene")
            in 301..319 -> sceneManager.show(keyboardScene, "KeyboardScene")
            // Grade 1 (101-119): only 107A and 109 have shipped scripts
            // (DATA107A/DATA109.MPS). The other ws*.mps are not on the ISO
            // (only the LABRNTH1->107A->203->109 preview chain and the
            // READER1->SORTER->READER2 demo chain ship loose). Do NOT map
            // 108->Maze or 110->Sorter: those were guesses, not sourced.
            in 101..119 -> sceneManager.show(readerScene, "ReaderScene")
            else -> sceneManager.show(readerScene, "ReaderScene")
        }
    }

    @Volatile private var running = false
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
                "🎬 Intro Video" -> VideoPlayerActivity.start(context, "video/intro.mp4")
                "🎉 Finale Video" -> VideoPlayerActivity.start(context, "video/finale.mp4")
                "🎥 Video Library" -> sceneManager.show(videoLibraryScene, "VideoLibraryScene")
                "🗺️ Workspace Hub" -> sceneManager.show(hubScene, "HubScene")
                "📗 2nd Grade" -> { hubScene.selectGrade(WorkspaceData.Grade.SECOND); sceneManager.show(hubScene, "HubScene") }
            }
            // buttonTouchedAt() already plays the click sound.
            return
        }
        // Video library rows launch the player directly.
        if (current == videoLibraryScene) {
            videoLibraryScene.videoTouchedAt(event.x, event.y)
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

    @Synchronized
    fun start() {
        if (gameThread?.isAlive == true) return
        running = true
        gameThread = Thread({
            try { loop() } catch (e: Exception) { Log.e(TAG_CANVAS, "Game loop failed", e) }
        }, "ReaderRabbitGameLoop").apply { isDaemon = true; start() }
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
        // Monotonic clock + clamped dt: wall-clock jumps and GC pauses
        // previously made the rabbit teleport / skip frames.
        var lastNs = System.nanoTime()
        while (running) {
            val nowNs = System.nanoTime()
            val dtMs = ((nowNs - lastNs) / 1_000_000L).coerceIn(0L, 50L)
            lastNs = nowNs
            if (dtMs < 16L) {
                try { Thread.sleep(16L - dtMs) } catch (ignored: InterruptedException) {}
            }
            if (!holder.surface.isValid) continue
            val current = sceneManager.currentScene
            current?.update(dtMs)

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
                    if (frameCount == 1) {
                        Log.d(TAG_CANVAS, "First frame rendered (${width}x$height) scene=$current")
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
