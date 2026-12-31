package com.aex.tv.launcher

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** Crisp anti-aliased vector Canvas icons matching Google Stitch Material Symbols (0 KB assets). */
object AexIcons {

    /** Dynamic 4-level Wi-Fi signal icon: active bars in Signal Green, inactive bars dimmed 20% white. */
    fun wifiBars(activeBars: Int, online: Boolean): Drawable = object : VectorIcon(AexTheme.PRIMARY) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            val activeColor = if (online) AexTheme.PRIMARY else 0x55EF4444
            val dimColor = 0x33FFFFFF
            val cx = w * 0.5f
            val cy = h * 0.78f

            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.095f

            val radii = floatArrayOf(w * 0.16f, w * 0.29f, w * 0.42f)
            // level 1 = dot, 2 = inner arc, 3 = middle arc, 4 = outer arc
            for (i in radii.indices) {
                val needed = i + 2
                p.color = if (online && activeBars >= needed) activeColor else dimColor
                val r = radii[i]
                c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 225f, 90f, false, p)
            }
            p.style = Paint.Style.FILL
            p.color = if (online && activeBars >= 1) activeColor else dimColor
            c.drawCircle(cx, cy, w * 0.075f, p)
        }
    }

    fun ethernet(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.09f
            c.drawRoundRect(RectF(w * 0.18f, h * 0.22f, w * 0.82f, h * 0.72f), w * 0.08f, w * 0.08f, p)
            p.style = Paint.Style.FILL
            c.drawRect(w * 0.44f, h * 0.72f, w * 0.56f, h * 0.88f, p)
            c.drawRect(w * 0.28f, h * 0.84f, w * 0.72f, h * 0.92f, p)
            val pinW = w * 0.07f
            for (t in floatArrayOf(0.32f, 0.50f, 0.68f)) {
                c.drawRect(w * t - pinW / 2f, h * 0.24f, w * t + pinW / 2f, h * 0.42f, p)
            }
        }
    }

    fun memory(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.085f
            val pad = w * 0.24f
            c.drawRoundRect(RectF(pad, pad, w - pad, h - pad), w * 0.06f, w * 0.06f, p)
            p.style = Paint.Style.FILL
            val inner = w * 0.38f
            c.drawRect(inner, inner, w - inner, h - inner, p)
            val pinW = w * 0.07f
            val pinL = w * 0.12f
            for (t in floatArrayOf(0.36f, 0.50f, 0.64f)) {
                c.drawRect(w * t - pinW / 2f, pad - pinL, w * t + pinW / 2f, pad, p)
                c.drawRect(w * t - pinW / 2f, h - pad, w * t + pinW / 2f, h - pad + pinL, p)
                c.drawRect(pad - pinL, h * t - pinW / 2f, pad, h * t + pinW / 2f, p)
                c.drawRect(w - pad, h * t - pinW / 2f, w - pad + pinL, h * t + pinW / 2f, p)
            }
        }
    }

    fun settings(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            val cx = w * 0.5f
            val cy = h * 0.5f
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.095f
            c.drawCircle(cx, cy, w * 0.24f, p)
            p.style = Paint.Style.FILL
            val tw = w * 0.11f
            val th = w * 0.12f
            for (i in 0 until 8) {
                c.save()
                c.rotate(i * 45f, cx, cy)
                c.drawRect(cx - tw / 2f, cy - w * 0.42f, cx + tw / 2f, cy - w * 0.42f + th, p)
                c.restore()
            }
        }
    }

    fun power(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            val cx = w * 0.5f
            val cy = h * 0.54f
            val r = w * 0.30f
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.095f
            c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -52f, 284f, false, p)
            c.drawLine(cx, h * 0.16f, cx, h * 0.48f, p)
        }
    }

    fun arrowBack(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.095f
            val cy = h * 0.5f
            c.drawLine(w * 0.78f, cy, w * 0.24f, cy, p)
            val path = Path().apply {
                moveTo(w * 0.46f, h * 0.26f)
                lineTo(w * 0.22f, cy)
                lineTo(w * 0.46f, h * 0.74f)
            }
            c.drawPath(path, p)
        }
    }

    fun close(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.095f
            c.drawLine(w * 0.26f, h * 0.26f, w * 0.74f, h * 0.74f, p)
            c.drawLine(w * 0.74f, h * 0.26f, w * 0.26f, h * 0.74f, p)
        }
    }

    fun chevronRight(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.10f
            val path = Path().apply {
                moveTo(w * 0.36f, h * 0.24f)
                lineTo(w * 0.64f, h * 0.50f)
                lineTo(w * 0.36f, h * 0.76f)
            }
            c.drawPath(path, p)
        }
    }

    fun bedtime(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.095f
            val path = Path().apply {
                addArc(RectF(w * 0.20f, h * 0.18f, w * 0.82f, h * 0.82f), 55f, 240f)
            }
            c.drawPath(path, p)
            c.drawArc(RectF(w * 0.36f, h * 0.16f, w * 0.84f, h * 0.64f), 90f, 125f, false, p)
        }
    }

    fun restart(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            val cx = w * 0.5f
            val cy = h * 0.52f
            val r = w * 0.28f
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.095f
            c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -70f, 290f, false, p)
            val arrow = Path().apply {
                moveTo(cx + r * 0.15f, cy - r * 1.15f)
                lineTo(cx + r * 0.45f, cy - r * 0.85f)
                lineTo(cx + r * 0.05f, cy - r * 0.65f)
            }
            c.drawPath(arrow, p)
        }
    }

    fun openInNew(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.09f
            val box = Path().apply {
                moveTo(w * 0.52f, h * 0.22f)
                lineTo(w * 0.22f, h * 0.22f)
                lineTo(w * 0.22f, h * 0.78f)
                lineTo(w * 0.78f, h * 0.78f)
                lineTo(w * 0.78f, h * 0.48f)
            }
            c.drawPath(box, p)
            c.drawLine(w * 0.46f, h * 0.54f, w * 0.78f, h * 0.22f, p)
            val head = Path().apply {
                moveTo(w * 0.58f, h * 0.22f)
                lineTo(w * 0.78f, h * 0.22f)
                lineTo(w * 0.78f, h * 0.42f)
            }
            c.drawPath(head, p)
        }
    }

    fun cancel(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.09f
            c.drawCircle(w * 0.5f, h * 0.5f, w * 0.34f, p)
            c.drawLine(w * 0.36f, h * 0.36f, w * 0.64f, h * 0.64f, p)
            c.drawLine(w * 0.64f, h * 0.36f, w * 0.36f, h * 0.64f, p)
        }
    }

    fun clean(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.09f
            c.drawLine(w * 0.50f, h * 0.16f, w * 0.50f, h * 0.46f, p)
            val body = Path().apply {
                moveTo(w * 0.26f, h * 0.50f)
                lineTo(w * 0.74f, h * 0.50f)
                lineTo(w * 0.80f, h * 0.82f)
                lineTo(w * 0.20f, h * 0.82f)
                close()
            }
            c.drawPath(body, p)
            c.drawLine(w * 0.40f, h * 0.66f, w * 0.40f, h * 0.82f, p)
            c.drawLine(w * 0.60f, h * 0.66f, w * 0.60f, h * 0.82f, p)
        }
    }

    fun delete(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.09f
            c.drawLine(w * 0.22f, h * 0.28f, w * 0.78f, h * 0.28f, p)
            c.drawLine(w * 0.40f, h * 0.18f, w * 0.60f, h * 0.18f, p)
            c.drawRoundRect(RectF(w * 0.28f, h * 0.28f, w * 0.72f, h * 0.82f), w * 0.06f, w * 0.06f, p)
            c.drawLine(w * 0.43f, h * 0.44f, w * 0.43f, h * 0.68f, p)
            c.drawLine(w * 0.57f, h * 0.44f, w * 0.57f, h * 0.68f, p)
        }
    }

    fun shield(color: Int): Drawable = object : VectorIcon(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.09f
            val path = Path().apply {
                moveTo(w * 0.50f, h * 0.16f)
                lineTo(w * 0.78f, h * 0.28f)
                lineTo(w * 0.78f, h * 0.52f)
                quadTo(w * 0.78f, h * 0.74f, w * 0.50f, h * 0.85f)
                quadTo(w * 0.22f, h * 0.74f, w * 0.22f, h * 0.52f)
                lineTo(w * 0.22f, h * 0.28f)
                close()
            }
            c.drawPath(path, p)
        }
    }

    private abstract class VectorIcon(color: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

        protected abstract fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint)

        override fun draw(canvas: Canvas) {
            val b = bounds
            canvas.save()
            canvas.translate(b.left.toFloat(), b.top.toFloat())
            drawIcon(canvas, b.width().toFloat(), b.height().toFloat(), paint)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { paint.colorFilter = cf }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
