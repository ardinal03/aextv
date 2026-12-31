package com.aex.tv.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Future

/**
 * 3-Tier Low-RAM App Banner Pipeline (320x180 RGB_565 = 115.2 KB RAM per banner):
 * 1. Priority 1 — Native TV Banner (resolveActivityInfo / applicationInfo.loadBanner) downsampled to 320x180 RGB_565
 * 2. Priority 2 — Optional Custom Local Override map (packageName -> drawable resId)
 * 3. Priority 3 — Synthetic 16:9 Banner (dominant icon hue dark obsidian gradient + proportional icon tile + label)
 *
 * Caching:
 * - Memory: LruCache capped at 2.5 MB (~22 banners)
 * - Disk: cacheDir/banners/<pkg>_<versionCode>.webp (~6-12 KB each), auto-prunes stale versions
 */
object BannerManager {
    private const val BANNER_W = 320
    private const val BANNER_H = 180
    private const val MEM_CACHE_KB = 2560 // 2.5 MB hard ceiling

    /** Priority 2: optional bundled custom banner overrides per package name. */
    private val CUSTOM_OVERRIDES: Map<String, Int> = emptyMap()

    private val memCache = object : LruCache<String, Bitmap>(MEM_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            Math.max(1, value.byteCount / 1024)
    }

    fun getCached(key: String): Bitmap? = memCache.get(key)?.takeIf { !it.isRecycled }

    fun trimMemory() {
        memCache.evictAll()
    }

    /**
     * Loads or generates the 320x180 RGB_565 banner off the main thread.
     * Returns null if satisfied immediately from LruCache; otherwise returns the cancellable Future.
     */
    fun loadAsync(ctx: Context, entry: AppEntry, onReady: (Bitmap?) -> Unit): Future<*>? {
        val key = entry.bannerCacheKey
        getCached(key)?.let { hit ->
            onReady(hit)
            return null
        }
        val appCtx = ctx.applicationContext
        return AexExecutors.submit(Runnable {
            if (Thread.currentThread().isInterrupted) return@Runnable
            val bmp = resolveBanner(appCtx, entry)
            if (bmp != null) {
                memCache.put(key, bmp)
            }
            if (!Thread.currentThread().isInterrupted) {
                AexExecutors.main.post { onReady(bmp) }
            }
        })
    }

    private fun resolveBanner(ctx: Context, entry: AppEntry): Bitmap? {
        val cacheDir = File(ctx.cacheDir, "banners").apply { if (!exists()) mkdirs() }
        val safeName = entry.packageName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val diskFile = File(cacheDir, "${safeName}_${entry.versionCode}.webp")

        // 0. Disk cache hit (RGB_565 decode)
        if (diskFile.exists() && diskFile.length() > 128L) {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
                inScaled = false
            }
            val decoded = try { BitmapFactory.decodeFile(diskFile.absolutePath, opts) } catch (_: Throwable) { null }
            if (decoded != null && !decoded.isRecycled) {
                return decoded
            }
        }

        val pm = ctx.packageManager

        // Priority 1: Native Android TV Banner (downsampled to 320x180 RGB_565)
        val nativeDrawable = loadNativeBanner(pm, entry)
        val result: Bitmap = if (nativeDrawable != null) {
            renderDrawableCenterCrop(nativeDrawable)
        } else {
            // Priority 2: Custom local drawable override
            val overrideRes = CUSTOM_OVERRIDES[entry.packageName]
            if (overrideRes != null) {
                decodeOverride(ctx, overrideRes) ?: generateSyntheticBanner(pm, entry)
            } else {
                // Priority 3: Synthetic 320x180 RGB_565 Banner
                generateSyntheticBanner(pm, entry)
            }
        }

        // Persist to disk cache as compact WebP and prune old version files for this package
        saveToDisk(cacheDir, diskFile, "${safeName}_", result)
        return result
    }

    private fun loadNativeBanner(pm: PackageManager, entry: AppEntry): Drawable? {
        return try {
            val actInfo = pm.getActivityInfo(ComponentName(entry.packageName, entry.activityName), 0)
            actInfo.loadBanner(pm) ?: actInfo.applicationInfo.loadBanner(pm)
        } catch (_: Throwable) {
            try {
                pm.getApplicationBanner(entry.packageName)
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun loadAppIcon(pm: PackageManager, entry: AppEntry): Drawable {
        return try {
            pm.getActivityIcon(ComponentName(entry.packageName, entry.activityName))
        } catch (_: Throwable) {
            try {
                pm.getApplicationIcon(entry.packageName)
            } catch (_: Throwable) {
                pm.defaultActivityIcon
            }
        }
    }

    private fun decodeOverride(ctx: Context, resId: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
                inScaled = false
            }
            val raw = BitmapFactory.decodeResource(ctx.resources, resId, opts) ?: return null
            if (raw.width == BANNER_W && raw.height == BANNER_H) return raw
            val scaled = Bitmap.createBitmap(BANNER_W, BANNER_H, Bitmap.Config.RGB_565)
            val c = Canvas(scaled)
            val scale = Math.max(BANNER_W.toFloat() / raw.width, BANNER_H.toFloat() / raw.height)
            val dw = raw.width * scale
            val dh = raw.height * scale
            val left = (BANNER_W - dw) * 0.5f
            val top = (BANNER_H - dh) * 0.5f
            c.drawBitmap(raw, null, RectF(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
            raw.recycle()
            scaled
        } catch (_: Throwable) {
            null
        }
    }

    private fun renderDrawableCenterCrop(drawable: Drawable): Bitmap {
        val bmp = Bitmap.createBitmap(BANNER_W, BANNER_H, Bitmap.Config.RGB_565)
        val c = Canvas(bmp)
        c.drawColor(AexTheme.SURFACE_CONTAINER_LOW)

        val iw = drawable.intrinsicWidth
        val ih = drawable.intrinsicHeight
        if (iw > 0 && ih > 0) {
            val scale = Math.max(BANNER_W.toFloat() / iw, BANNER_H.toFloat() / ih)
            val dw = Math.round(iw * scale)
            val dh = Math.round(ih * scale)
            val left = (BANNER_W - dw) / 2
            val top = (BANNER_H - dh) / 2
            drawable.setBounds(left, top, left + dw, top + dh)
        } else {
            drawable.setBounds(0, 0, BANNER_W, BANNER_H)
        }
        drawable.draw(c)
        return bmp
    }

    /**
     * Generates a clean, TV-legible 320x180 RGB_565 synthetic banner:
     * - Dark obsidian gradient tinted by dominant hue from app icon
     * - Subtle top-left accent bloom + edge vignette
     * - Aspect-locked icon on left inside soft rounded tile (24% vertical safe padding -> 86px tile)
     * - Single-line ellipsized bold app name + compact subtitle on right
     */
    private fun generateSyntheticBanner(pm: PackageManager, entry: AppEntry): Bitmap {
        val icon = loadAppIcon(pm, entry)
        val colors = ColorExtractor.extract(icon, entry.packageName)

        val bmp = Bitmap.createBitmap(BANNER_W, BANNER_H, Bitmap.Config.RGB_565)
        val c = Canvas(bmp)

        // 1. Dark tinted diagonal gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, BANNER_W.toFloat(), BANNER_H.toFloat(),
                colors.cardStart, colors.cardEnd, Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, BANNER_W.toFloat(), BANNER_H.toFloat(), bgPaint)

        // 2. Soft accent radial highlight behind icon zone
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            val accentSoft = (0x2E shl 24) or (colors.accent and 0x00FFFFFF)
            shader = RadialGradient(
                74f, BANNER_H * 0.5f, 150f,
                intArrayOf(accentSoft, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, BANNER_W.toFloat(), BANNER_H.toFloat(), glowPaint)

        // 3. Soft rounded icon tile (height 86px -> ~26% top/bottom safe padding on 180px)
        val tileSz = 84f
        val tileLeft = 26f
        val tileTop = (BANNER_H - tileSz) * 0.5f
        val tileRect = RectF(tileLeft, tileTop, tileLeft + tileSz, tileTop + tileSz)
        val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x18FFFFFF
            style = Paint.Style.FILL
        }
        val tileBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x24FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        c.drawRoundRect(tileRect, 14f, 14f, tileBg)
        c.drawRoundRect(tileRect, 14f, 14f, tileBorder)

        // Draw icon strictly aspect-ratio locked inside 60x60 inner box
        val innerMax = 60
        val iw = icon.intrinsicWidth
        val ih = icon.intrinsicHeight
        val drawW: Int
        val drawH: Int
        if (iw > 0 && ih > 0) {
            val s = Math.min(innerMax.toFloat() / iw, innerMax.toFloat() / ih)
            drawW = Math.max(1, Math.round(iw * s))
            drawH = Math.max(1, Math.round(ih * s))
        } else {
            drawW = innerMax
            drawH = innerMax
        }
        val icLeft = Math.round(tileRect.centerX() - drawW * 0.5f)
        val icTop = Math.round(tileRect.centerY() - drawH * 0.5f)
        icon.setBounds(icLeft, icTop, icLeft + drawW, icTop + drawH)
        icon.draw(c)

        // 4. Crisp 1-line ellipsized label + subtle category subtitle
        val textLeft = tileRect.right + 18f
        val maxTextW = (BANNER_W - textLeft - 20f).coerceAtLeast(60f)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AexTheme.ON_SURFACE
            textSize = 21f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val titleEllipsized = TextUtils.ellipsize(entry.label, titlePaint, maxTextW, TextUtils.TruncateAt.END).toString()

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AexTheme.ON_SURFACE_VARIANT
            textSize = 12.5f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val subEllipsized = TextUtils.ellipsize(entry.categoryLabel, subPaint, maxTextW, TextUtils.TruncateAt.END).toString()

        val titleBounds = Rect()
        titlePaint.getTextBounds("Ag", 0, 2, titleBounds)
        val baseY = BANNER_H * 0.5f - 2f
        c.drawText(titleEllipsized, textLeft, baseY, titlePaint)
        c.drawText(subEllipsized, textLeft, baseY + 22f, subPaint)

        return bmp
    }

    @Suppress("DEPRECATION")
    private fun saveToDisk(dir: File, target: File, prefix: String, bmp: Bitmap) {
        try {
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith(prefix) && f.name != target.name) {
                    f.delete()
                }
            }
            val tmp = File(dir, target.name + ".tmp")
            FileOutputStream(tmp).use { out ->
                bmp.compress(Bitmap.CompressFormat.WEBP, 88, out)
            }
            tmp.renameTo(target)
        } catch (_: Throwable) {}
    }
}
