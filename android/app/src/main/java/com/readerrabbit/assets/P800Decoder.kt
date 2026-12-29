package com.readerrabbit.assets

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Decoder for Reader Rabbit DF / ANG "P800" grayscale images.
 *
 * Container (verified against all 1,980 P800s in the CD extract):
 *   tag 'P800', w/h u16le, field u16le == 513, u16le 0, data_len u32le,
 *   then h x u32le row offsets; row i starts at offs[i] + 12 and the last
 *   row ends at 12 + data_len.
 *
 * Row pixel encoding is PackBits-style RLE:
 *   header byte h <  0x80 : copy the next h bytes literally
 *   header byte h >= 0x80 : repeat the next byte (h - 0x80) times
 * Each row decodes to exactly w grayscale bytes (0-255).
 */
object P800Decoder {

    /** Decodes one P800 blob to a grayscale ARGB bitmap. */
    fun decodeBitmap(data: ByteArray): Bitmap {
        val (w, h, rows) = parse(data)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        for (y in rows.indices) {
            val row = rows[y]
            for (x in row.indices) {
                val v = row[x].toInt() and 0xFF
                pixels[y * w + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }

    /** Parses the container and decodes every row. */
    fun parse(data: ByteArray): Triple<Int, Int, List<ByteArray>> {
        require(data.size >= 16 && String(data.copyOfRange(0, 4)) == "P800") { "not a P800 blob" }
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        bb.position(4)
        val w = bb.short.toInt() and 0xFFFF
        val h = bb.short.toInt() and 0xFFFF
        require(bb.short.toInt() and 0xFFFF == 513) { "bad P800 field" }
        bb.short // reserved 0
        val dataLen = bb.int
        val offs = IntArray(h) { bb.int }
        val starts = IntArray(h + 1) { if (it < h) offs[it] + 12 else 12 + dataLen }
        val rows = ArrayList<ByteArray>(h)
        for (i in 0 until h) {
            rows.add(decodeRow(data.copyOfRange(starts[i], starts[i + 1]), w))
        }
        return Triple(w, h, rows)
    }

    /** Decodes a single encoded row to exactly [w] grayscale bytes. */
    fun decodeRow(row: ByteArray, w: Int): ByteArray {
        val out = ByteArrayOutputStream(w)
        var i = 0
        while (i < row.size) {
            val hdr = row[i].toInt() and 0xFF
            i++
            if (hdr < 0x80) {
                require(i + hdr <= row.size) { "literal run overruns row" }
                out.write(row, i, hdr)
                i += hdr
            } else {
                require(i < row.size) { "run overruns row" }
                val b = row[i].toInt() and 0xFF
                i++
                repeat(hdr - 0x80) { out.write(b) }
            }
        }
        require(out.size() == w) { "row decoded to ${out.size()} != $w" }
        return out.toByteArray()
    }
}
