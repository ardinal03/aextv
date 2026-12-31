package com.aex.tv.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.view.View

/**
 * Hardware-friendly pre-rendered image backdrop (res/drawable-nodpi/bg_aexdeck.webp).
 * Decoded once in ARGB_8888 (dithered lossless WebP — zero banding on older TV panels)
 * and shared statically across all launcher screens to keep 1 GB STB RAM footprint minimal.
 */
class AexDeckBackdropView(ctx: Context) : View(ctx) {
    companion object {
        @Volatile
        private var sharedBitmap: Bitmap? = null

        private fun obtainBitmap(ctx: Context): Bitmap? {
            sharedBitmap?.let { if (!it.isRecycled) return it }
            synchronized(this) {
                sharedBitmap?.let { if (!it.isRecycled) return it }
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inScaled = false
                }
                val decoded = BitmapFactory.decodeResource(ctx.applicationContext.resources, R.drawable.bg_aexdeck, opts)
                sharedBitmap = decoded
                return decoded
            }
        }
    }

    private val drawMatrix = Matrix()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private var bitmap: Bitmap? = null
    private var matrixConfigured = false

    init {
        bitmap = obtainBitmap(ctx)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        matrixConfigured = false
        updateMatrix(w, h)
    }

    private fun updateMatrix(vw: Int, vh: Int) {
        val bmp = bitmap ?: return
        if (vw <= 0 || vh <= 0 || bmp.width <= 0 || bmp.height <= 0) return
        val scale = Math.max(vw.toFloat() / bmp.width.toFloat(), vh.toFloat() / bmp.height.toFloat())
        val dx = (vw - bmp.width * scale) * 0.5f
        val dy = (vh - bmp.height * scale) * 0.5f
        drawMatrix.reset()
        drawMatrix.setScale(scale, scale)
        drawMatrix.postTranslate(dx, dy)
        matrixConfigured = true
    }

    override fun onDraw(canvas: Canvas) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            if (!matrixConfigured && width > 0 && height > 0) {
                updateMatrix(width, height)
            }
            canvas.drawBitmap(bmp, drawMatrix, paint)
        } else {
            canvas.drawColor(AexTheme.SURFACE)
        }
    }
}
