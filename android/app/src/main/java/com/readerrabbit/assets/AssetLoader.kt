package com.readerrabbit.assets

import android.content.res.AssetManager
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Locates bundled assets and materialises them to a cache file when a
 * component (MediaPlayer) needs a real filesystem path. Asset paths in
 * this app are relative, e.g. "audio/wscommon.wav" / "images/auto256.png".
 *
 * Previously this class did not exist at all: every scene imported it,
 * so the committed source tree could not compile.
 */
class AssetLoader(private val assetManager: AssetManager) {

    /** True when [path] exists in the APK assets. */
    fun exists(path: String): Boolean = try {
        assetManager.open(path).use { true }
    } catch (e: Exception) {
        Log.w(TAG, "asset missing: $path", e)
        false
    }

    /** Streams an asset, or null when it is missing. Caller must close it. */
    fun open(path: String): InputStream? = try {
        assetManager.open(path)
    } catch (e: Exception) {
        Log.w(TAG, "could not open asset: $path", e)
        null
    }

    /**
     * Copies [path] into [cacheDir] (stable name, only rewritten when the
     * destination is absent) and returns the File. MediaPlayer cannot play
     * `assets://` URIs directly on all devices, so music goes through here.
     */
    fun extractToFile(path: String, cacheDir: File): File? {
        val dest = File(cacheDir, path.replace('/', '_'))
        if (dest.isFile && dest.length() > 0) return dest
        return try {
            cacheDir.mkdirs()
            open(path)?.use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
            if (dest.isFile && dest.length() > 0) dest else null
        } catch (e: Exception) {
            Log.w(TAG, "could not extract $path to $dest", e)
            null
        }
    }

    companion object {
        private const val TAG = "AssetLoader"
    }
}
