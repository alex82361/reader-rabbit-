package com.readerrabbit.anim

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.InputStream

/** Cached bitmap loading straight from asset paths (no manifest dependency). */
class ArtLoader(private val assetManager: AssetManager) {
    private val cache = HashMap<String, Bitmap>()

    @Synchronized
    fun bitmap(path: String): Bitmap? {
        cache[path]?.let { return it }
        var stream: InputStream? = null
        return try {
            stream = assetManager.open(path)
            val bmp = BitmapFactory.decodeStream(stream)
            if (bmp != null) cache[path] = bmp
            bmp
        } catch (e: Exception) {
            Log.w("ArtLoader", "Could not load $path", e)
            null
        } finally {
            try { stream?.close() } catch (ignored: Exception) {}
        }
    }
}
