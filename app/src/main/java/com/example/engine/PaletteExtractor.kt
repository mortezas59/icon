package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * 100% offline dominant palette extractor for any reference icon pack image.
 * Skips pure white/light-gray studio backdrops and near-black shadows so extracted swatches
 * accurately reflect the actual tactile tile colors.
 */
object PaletteExtractor {

    suspend fun extractPaletteHexes(bitmap: Bitmap, maxColors: Int = 8): List<String> =
        withContext(Dispatchers.Default) {
            val scaled = if (bitmap.width > 160 || bitmap.height > 160) {
                Bitmap.createScaledBitmap(bitmap, 160, 160, true)
            } else {
                bitmap
            }
            val w = scaled.width
            val h = scaled.height
            val pixels = IntArray(w * h)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)

            // Detect outer corner backdrop color to skip studio background
            val corners = intArrayOf(
                pixels[0],
                pixels[w - 1],
                pixels[(h - 1) * w],
                pixels[(h - 1) * w + (w - 1)]
            )
            val bgR = corners.map { Color.red(it) }.average().toInt()
            val bgG = corners.map { Color.green(it) }.average().toInt()
            val bgB = corners.map { Color.blue(it) }.average().toInt()

            val buckets = mutableMapOf<Int, LongArray>() // quantized key -> [count, rSum, gSum, bSum]
            for (c in pixels) {
                if (Color.alpha(c) < 180) continue
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)

                // Skip flat studio backdrop pixels near corners
                val distToBg = (abs(r - bgR) + abs(g - bgG) + abs(b - bgB)) / 3
                if (distToBg < 24) continue

                val hsv = FloatArray(3)
                Color.colorToHSV(c, hsv)
                val sat = hsv[1]
                val valB = hsv[2]

                // Quantize into perceptual bins (16-step RGB -> rich distinct colors)
                val qR = (r / 28) * 28
                val qG = (g / 28) * 28
                val qB = (b / 28) * 28
                val key = (qR shl 16) or (qG shl 8) or qB

                // Slightly weight saturated colors higher so vibrant leather tiles surface cleanly
                val weight = if (sat > 0.25f && valB > 0.14f) 3L else 1L
                val acc = buckets.getOrPut(key) { LongArray(4) }
                acc[0] += weight
                acc[1] += r.toLong() * weight
                acc[2] += g.toLong() * weight
                acc[3] += b.toLong() * weight
            }

            val sorted = buckets.entries
                .sortedByDescending { it.value[0] }
                .map { entry ->
                    val count = entry.value[0].coerceAtLeast(1)
                    val avgR = (entry.value[1] / count).toInt().coerceIn(0, 255)
                    val avgG = (entry.value[2] / count).toInt().coerceIn(0, 255)
                    val avgB = (entry.value[3] / count).toInt().coerceIn(0, 255)
                    Color.rgb(avgR, avgG, avgB)
                }

            val chosen = mutableListOf<Int>()
            for (color in sorted) {
                if (chosen.size >= maxColors) break
                val tooClose = chosen.any { existing ->
                    val dist = (abs(Color.red(existing) - Color.red(color)) +
                        abs(Color.green(existing) - Color.green(color)) +
                        abs(Color.blue(existing) - Color.blue(color))) / 3
                    dist < 42
                }
                if (!tooClose) chosen.add(color)
            }

            if (scaled != bitmap) scaled.recycle()

            if (chosen.isEmpty()) {
                LeatherPalettePresets.take(6).map { it.primaryHex }
            } else {
                chosen.map { c -> String.format("#%06X", 0xFFFFFF and c) }
            }
        }

    fun darkenHex(hex: String, factor: Float = 0.72f): String {
        val c = runCatching { Color.parseColor(hex) }.getOrElse { return "#181715" }
        val r = (Color.red(c) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(c) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(c) * factor).toInt().coerceIn(0, 255)
        return String.format("#%06X", (r shl 16) or (g shl 8) or b)
    }
}
