package com.readerrabbit.assets

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.util.Log
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

/**
 * Spoken prompts. The CD's KWAV voice bank (2,751 original clips, decoded from
 * EDATA_CD.DF) is the primary voice: [speak] looks the prompt text up in
 * `audio/voice/index.json` and plays the original recording. Only prompts
 * with no matching clip fall back to the device TextToSpeech engine, so
 * question/gameplay audio uses the real voice instead of synthetic TTS.
 *
 * Voice playback uses a single [MediaPlayer] fed from the asset descriptor
 * (QUEUE_FLUSH semantics: starting a new prompt stops the current one).
 * All calls are safe before init / after release.
 */
class SpeechManager(context: Context, private val soundManager: SoundManager? = null) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false

    private var player: MediaPlayer? = null
    private val voiceIndex = HashMap<String, String>()   // normalized text -> asset path
    private var voiceIndexLoaded = false

    init {
        loadVoiceIndex()
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(0.95f)
                    ready = true
                } else {
                    Log.w(TAG, "TextToSpeech init failed: $status")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech unavailable", e)
        }
    }

    private fun loadVoiceIndex() {
        if (voiceIndexLoaded) return
        voiceIndexLoaded = true
        try {
            appContext.assets.open("audio/voice/index.json").bufferedReader().use { reader ->
                val root = JSONObject(reader.readText())
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    voiceIndex[k] = root.getString(k)
                }
            }
            Log.i(TAG, "voice bank loaded: ${voiceIndex.size} clips")
        } catch (e: IOException) {
            Log.w(TAG, "no voice bank index (TTS fallback only)", e)
        } catch (e: Exception) {
            Log.w(TAG, "voice bank index parse failed", e)
        }
    }

    private fun normalize(text: String): String =
        text.lowercase(Locale.US).replace(Regex("[^a-z0-9 ]"), " ").split(' ')
            .filter { it.isNotEmpty() }.joinToString(" ")

    /** Returns the asset path for [text], or null if the bank has no match. */
    private fun lookup(text: String): String? {
        val n = normalize(text)
        voiceIndex[n]?.let { return it }
        // Single-word/letter prompts: accept a clip whose transcript is that word.
        if (n.split(' ').size == 1) {
            return voiceIndex.entries.firstOrNull { it.key.split(' ').size == 1 && it.key == n }?.value
        }
        return null
    }

    /** Speaks [text] — original KWAV clip if available, TTS otherwise. */
    fun speak(text: String) {
        val path = lookup(text)
        if (path != null) {
            if (playVoiceClip(path)) return
            Log.w(TAG, "voice clip $path failed; falling back to TTS")
        }
        if (!ready) return
        try { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "prompt") } catch (e: Exception) {
            Log.w(TAG, "speak failed", e)
        }
    }

    private fun playVoiceClip(path: String): Boolean {
        return try {
            stopPlayer()
            val afd = appContext.assets.openFd(path)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                setOnErrorListener { _, _, _ -> Log.w(TAG, "voice playback error: $path"); true }
                setOnCompletionListener { stopPlayer() }
                prepare()
            }
            try { afd.close() } catch (ignored: Exception) {}
            player = mp
            mp.start()
            true
        } catch (e: Exception) {
            Log.w(TAG, "playVoiceClip($path) failed", e)
            false
        }
    }

    private fun stopPlayer() {
        try { player?.stop() } catch (ignored: Exception) {}
        try { player?.release() } catch (ignored: Exception) {}
        player = null
    }

    fun stop() {
        stopPlayer()
        try { tts?.stop() } catch (ignored: Exception) {}
    }

    fun release() {
        ready = false
        stopPlayer()
        try { tts?.shutdown() } catch (ignored: Exception) {}
        tts = null
    }

    companion object { const val TAG = "SpeechManager" }
}
