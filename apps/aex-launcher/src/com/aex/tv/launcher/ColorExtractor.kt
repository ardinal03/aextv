package com.aex.tv.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable

/** Lightweight hue extractor for subtle dark-tinted synthetic banners (Int.MIN_VALUE safe). */
object ColorExtractor {
    data class AppColors(val cardStart: Int, val cardEnd: Int, val accent: Int)

    private val FALLBACK_HUES = floatArrayOf(145f, 205f, 175f, 225f, 35f, 260f, 340f)

    fun extract(icon: Drawable?, packageName: String): AppColors {
        val fallbackIdx = (packageName.hashCode() and 0x7fffffff) % FALLBACK_HUES.size
        val hue = sampleHue(icon) ?: FALLBACK_HUES[fallbackIdx]
        val start = Color.HSVToColor(floatArrayOf(hue, 0.36f, 0.17f))
        val end = Color.HSVToColor(floatArrayOf((hue + 16f) % 360f, 0.28f, 0.08f))
        val accent = Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.72f))
        return AppColors(start, end, accent)
    }

    private fun sampleHue(icon: Drawable?): Float? {
        if (icon == null) return null
        return try {
            val sz = 24
            val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            icon.setBounds(0, 0, sz, sz)
            icon.draw(c)

            var bestScore = -1f
            var bestHue = -1f
            val hsv = FloatArray(3)
            for (y in 0 until sz step 2) {
                for (x in 0 until sz step 2) {
                    val px = bmp.getPixel(x, y)
                    if (Color.alpha(px) < 160) continue
                    Color.colorToHSV(px, hsv)
                    if (hsv[1] < 0.25f || hsv[2] < 0.20f) continue
                    val score = hsv[1] * hsv[2]
                    if (score > bestScore) {
                        bestScore = score
                        bestHue = hsv[0]
                    }
                }
            }
            bmp.recycle()
            if (bestHue >= 0f) bestHue else null
        } catch (_: Throwable) {
            null
        }
    }
}
