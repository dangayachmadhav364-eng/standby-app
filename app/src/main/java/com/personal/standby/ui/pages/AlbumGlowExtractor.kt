package com.personal.standby.ui.pages

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

/**
 * Zero-dependency album artwork color extractor that picks a muted, OLED-safe
 * ambient glow color suitable for a bedside background gradient.
 */
object AlbumGlowExtractor {

    /**
     * Pure JVM-testable core operating on ARGB pixel ints.
     * Prefers saturated mid-tone pixels over near-black or near-white pixels,
     * then clamps brightness so OLED backgrounds stay calm and never wash out text.
     */
    fun extractMutedGlowArgb(pixels: IntArray): Long {
        if (pixels.isEmpty()) return 0xFF000000L

        var bestR = 0.0
        var bestG = 0.0
        var bestB = 0.0
        var totalWeight = 0.0

        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 128) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val luma = (0.299 * r + 0.587 * g + 0.114 * b)
            // Skip crushed blacks and blown whites
            if (luma < 18.0 || luma > 240.0) continue

            val sat = if (maxC == 0) 0.0 else (maxC - minC).toDouble() / maxC.toDouble()
            val weight = 0.25 + sat * sat * 2.5
            bestR += r * weight
            bestG += g * weight
            bestB += b * weight
            totalWeight += weight
        }

        if (totalWeight <= 0.0) return 0xFF000000L

        var avgR = bestR / totalWeight
        var avgG = bestG / totalWeight
        var avgB = bestB / totalWeight

        // Scale down into a restrained bedside glow (max channel <= 88 out of 255)
        val peak = max(avgR, max(avgG, avgB)).coerceAtLeast(1.0)
        val scale = min(1.0, 88.0 / peak)
        avgR *= scale
        avgG *= scale
        avgB *= scale

        val ir = avgR.toInt().coerceIn(0, 255)
        val ig = avgG.toInt().coerceIn(0, 255)
        val ib = avgB.toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (ir.toLong() shl 16) or (ig.toLong() shl 8) or ib.toLong()
    }

    fun extractFromBitmap(bitmap: Bitmap?): Long {
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return 0xFF000000L
        }
        var scaled: Bitmap? = null
        var readable: Bitmap? = null
        return try {
            val sampleW = 16
            val sampleH = 16
            scaled = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, true)
            readable = if (scaled.config == Bitmap.Config.HARDWARE) {
                scaled.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                scaled
            }
            if (readable == null || readable.isRecycled) {
                0xFF000000L
            } else {
                val pixels = IntArray(sampleW * sampleH)
                readable.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
                extractMutedGlowArgb(pixels)
            }
        } catch (_: Exception) {
            0xFF000000L
        } catch (_: OutOfMemoryError) {
            0xFF000000L
        } finally {
            if (readable != null && readable !== scaled && readable !== bitmap && !readable.isRecycled) {
                readable.recycle()
            }
            if (scaled != null && scaled !== bitmap && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }
}
