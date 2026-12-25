package com.soundmixer.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Lightweight zero-dependency dominant brand color extractor for app icons.
 * Samples a tiny 16x16 bitmap (1 KB transient allocation), picks the strongest vibrant hue bin,
 * normalizes saturation & brightness for crisp slider legibility, and recycles the bitmap at once.
 */
object AppColorExtractor {

    private const val SAMPLE_SIZE = 16
    private const val HUE_BINS = 24

    fun extractDominantAccent(drawable: Drawable): Int? {
        val bitmap = runCatching {
            Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null

        return try {
            val canvas = Canvas(bitmap)
            val prevBounds = drawable.copyBounds()
            drawable.setBounds(0, 0, SAMPLE_SIZE, SAMPLE_SIZE)
            drawable.draw(canvas)
            drawable.bounds = prevBounds

            val pixels = IntArray(SAMPLE_SIZE * SAMPLE_SIZE)
            bitmap.getPixels(pixels, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE)
            selectVibrantColor(pixels)
        } catch (_: Throwable) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    internal fun selectVibrantColor(pixels: IntArray): Int? {
        val binWeight = FloatArray(HUE_BINS)
        val binHueSin = FloatArray(HUE_BINS)
        val binHueCos = FloatArray(HUE_BINS)
        val binSatSum = FloatArray(HUE_BINS)
        val binValSum = FloatArray(HUE_BINS)
        val hsv = FloatArray(3)

        for (px in pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 140) continue

            rgbToHsv(px, hsv)
            val h = hsv[0]
            val s = hsv[1]
            val v = hsv[2]

            // Ignore whites, grays, and near-black background pixels
            if (s < 0.24f || v < 0.18f) continue
            if (v > 0.96f && s < 0.30f) continue

            val bin = ((h / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
            val weight = s * s * (1f - abs(v - 0.65f) * 0.55f)
            val rad = Math.toRadians(h.toDouble())
            binWeight[bin] += weight
            binHueSin[bin] += (sin(rad) * weight).toFloat()
            binHueCos[bin] += (cos(rad) * weight).toFloat()
            binSatSum[bin] += s * weight
            binValSum[bin] += v * weight
        }

        var bestBin = -1
        var bestWeight = 0f
        for (i in 0 until HUE_BINS) {
            if (binWeight[i] > bestWeight) {
                bestWeight = binWeight[i]
                bestBin = i
            }
        }
        if (bestBin < 0 || bestWeight < 0.4f) return null

        val avgHueRad = atan2(
            binHueSin[bestBin].toDouble(),
            binHueCos[bestBin].toDouble(),
        )
        var avgHue = Math.toDegrees(avgHueRad).toFloat()
        if (avgHue < 0f) avgHue += 360f

        val avgSat = (binSatSum[bestBin] / bestWeight).coerceIn(0.48f, 0.86f)
        val avgVal = (binValSum[bestBin] / bestWeight).coerceIn(0.62f, 0.92f)
        return hsvToArgb(avgHue, avgSat, avgVal)
    }

    private fun rgbToHsv(argb: Int, out: FloatArray) {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val cMax = max(r, max(g, b))
        val cMin = min(r, min(g, b))
        val delta = cMax - cMin

        val h = when {
            delta < 1e-5f -> 0f
            cMax == r -> 60f * (((g - b) / delta) % 6f)
            cMax == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val s = if (cMax < 1e-5f) 0f else delta / cMax
        out[0] = h
        out[1] = s
        out[2] = cMax
    }

    private fun hsvToArgb(h: Float, s: Float, v: Float): Int {
        val c = v * s
        val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
