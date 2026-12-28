package com.readerrabbit.assets

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import java.io.File

/**
 * All audio for the game. Effects use [SoundPool] (low latency, works from
 * the asset stream); background music uses a looping [MediaPlayer] fed from
 * a file extracted from assets (MediaPlayer cannot reliably open
 * `assets://` URIs, and the original 8-bit WAVs were converted to 16-bit
 * PCM so MediaPlayer/SoundPool decode them).
 *
 * Every entry point is safe to call before load / after release and when
 * the named asset is missing — a missing sound must never crash the game.
 */
class SoundManager(context: Context, private val assetManager: android.content.res.AssetManager) {

    private val appContext = context.applicationContext
    private val loader = AssetLoader(assetManager)
    private val cacheDir = File(appContext.cacheDir, "readerrabbit-audio")

    private var soundPool: SoundPool? = null
    private val soundIds = HashMap<String, Int>()
    /** Paths whose sample has finished loading (SoundPool.play before this is a silent no-op). */
    private val readyPaths = mutableSetOf<String>()
    /** sampleId -> asset path, for samples still decoding. */
    private val pendingLoads = HashMap<Int, String>()
    private var musicPlayer: MediaPlayer? = null
    private var currentMusic: String? = null
    private var released = false

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()
        // SoundPool.load is asynchronous; mark a path ready only when its
        // sample actually finishes decoding.
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) { // SoundPool load success (no SUCCESS constant in SDK stub)
                pendingLoads.remove(sampleId)?.let { readyPaths.add(it) }
            }
        }
        soundPool = pool
        // Pre-warm every effect/speech clip in the background so the first
        // tap in a scene is never swallowed by a not-yet-loaded sample.
        // (Kept in a local so the listener above can record readiness.)
        Thread {
            val core = listOf(
                "audio/tone_correct.wav", "audio/tone_wrong.wav",
                "audio/ws107a.wav", "audio/ws107ap.wav", "audio/ws109.wav",
                "audio/ws109p.wav", "audio/ws203.wav", "audio/wscommon.wav"
            )
            core.forEach { loadEffect(it, pool) }
            (1..20).forEach { loadEffect("audio/speech/ws107a_%03d.wav".format(it), pool) }
            (1..25).forEach { loadEffect("audio/speech/ws109_%03d.wav".format(it), pool) }
            (1..41).forEach { loadEffect("audio/speech/ws203_%03d.wav".format(it), pool) }
            loadEffect("audio/speech/wscommon_001.wav", pool)
        }.start()
    }

    /** Loads (once) and caches the SoundPool id for [path]. */
    @Synchronized
    private fun loadEffect(path: String, pool: SoundPool): Int {
        soundIds[path]?.let { return it }
        val afd = try {
            assetManager.openFd(path)
        } catch (e: Exception) {
            Log.w(TAG, "effect asset missing: $path"); return 0.also { soundIds[path] = it }
        }
        val id = try {
            pool.load(afd, 1)
        } catch (e: Exception) {
            Log.w(TAG, "SoundPool.load($path) failed", e); 0
        } finally {
            try { afd.close() } catch (ignored: Exception) {}
        }
        if (id == 0) Log.w(TAG, "SoundPool rejected $path")
        else pendingLoads[id] = path
        soundIds[path] = id
        return id
    }

    /** Plays a short effect (WAV). Only fires once the sample has finished
     * loading; a not-yet-ready clip is (re)loaded instead of silently dropped,
     * and the pre-warm in init makes that the rare case. */
    @Synchronized
    fun playEffect(path: String) {
        if (released) return
        val pool = soundPool ?: return
        try {
            if (!readyPaths.contains(path)) {
                // Not decoded yet — load it now; the next play will fire.
                if (!soundIds.containsKey(path)) {
                    val afd = try { assetManager.openFd(path) } catch (e: Exception) {
                        Log.w(TAG, "effect asset missing: $path"); return
                    }
                    val id = try { pool.load(afd, 1) } catch (e: Exception) { 0 }
                        finally { try { afd.close() } catch (ignored: Exception) {} }
                    if (id != 0) pendingLoads[id] = path
                    soundIds[path] = id
                }
                return
            }
            val id = soundIds[path] ?: return
            if (id != 0) pool.play(id, 1f, 1f, 1, 0, 1f)
        } catch (e: Exception) {
            Log.w(TAG, "playEffect($path) failed", e)
        }
    }

    /** Starts (or keeps) looping music. Restarting the same track is a no-op. */
    @Synchronized
    fun playMusic(path: String) {
        if (released) return
        if (currentMusic == path && musicPlayer?.isPlaying == true) return
        stopMusicInternal()
        val file = loader.extractToFile(path, cacheDir) ?: run {
            Log.w(TAG, "music asset missing, continuing silent: $path"); return
        }
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                isLooping = true
                setVolume(0.7f, 0.7f)
                setOnCompletionListener { /* looping: never fires */ }
                setOnErrorListener { _, _, _ -> Log.w(TAG, "music playback error: $path"); true }
                // start() before prepare() throws "start called in
                // state 2" / error -38 on API 36+; prepare first.
                prepare()
            }
            musicPlayer = mp
            currentMusic = path
            mp.start()
        } catch (e: Exception) {
            Log.w(TAG, "playMusic($path) failed", e)
            musicPlayer = null
            currentMusic = null
        }
    }

    @Synchronized
    fun stopMusic() {
        stopMusicInternal()
    }

    private fun stopMusicInternal() {
        try { musicPlayer?.stop() } catch (ignored: Exception) {}
        try { musicPlayer?.release() } catch (ignored: Exception) {}
        musicPlayer = null
        currentMusic = null
    }

    @Synchronized
    fun releaseAll() {
        released = true
        stopMusicInternal()
        soundPool?.release()
        soundPool = null
        soundIds.clear()
    }

    companion object {
        private const val TAG = "SoundManager"
    }
}
