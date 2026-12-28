package com.readerrabbit.assets

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/**
 * Spoken prompts via the device TextToSpeech engine. The CD's bundled
 * speech clips only cover the 107A/109/203 workspaces, so letter/word/math
 * prompts are spoken by TTS instead of playing unrelated narration.
 * All calls are no-ops until init completes or if no voice data is present.
 */
class SpeechManager(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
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

    /** Speaks [text], interrupting anything already queued. */
    fun speak(text: String) {
        if (!ready) return
        try { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "prompt") } catch (e: Exception) {
            Log.w(TAG, "speak failed", e)
        }
    }

    fun stop() {
        try { tts?.stop() } catch (ignored: Exception) {}
    }

    fun release() {
        ready = false
        try { tts?.shutdown() } catch (ignored: Exception) {}
        tts = null
    }

    companion object { const val TAG = "SpeechManager" }
}
