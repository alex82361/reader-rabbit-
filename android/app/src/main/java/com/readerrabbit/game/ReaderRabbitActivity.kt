package com.readerrabbit.game

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.readerrabbit.assets.AssetLoader
import com.readerrabbit.assets.SoundManager

const val TAG_ACTIVITY = "ReaderRabbitActivity"

class ReaderRabbitActivity : AppCompatActivity() {

    private var gameView: GameCanvasView? = null
    private var assetLoader: AssetLoader? = null
    private var soundManager: SoundManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize asset subsystem from the bundled manifest.json.
        assetLoader = AssetLoader(assets)

        soundManager = SoundManager(this, assets)

        gameView = GameCanvasView(this, assetLoader!!, soundManager!!)
        setContentView(gameView!!)
    }

    override fun onDestroy() {
        super.onDestroy()
        gameView?.stop()
        assetLoader = null
        soundManager?.releaseAll()
    }

    override fun onPause() {
        super.onPause()
        soundManager?.stopMusic()
    }

    override fun onResume() {
        super.onResume()
    }
}