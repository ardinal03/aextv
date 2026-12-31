package com.aex.tv.settings

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** Crisp anti-aliased Canvas vector icons matching Google Stitch Material Symbols. */
object SettingsIcons {

    fun wifiBars(activeBars: Int, online: Boolean, tintOverride: Int? = null): Drawable = object : Vec(SettingsTheme.PRIMARY) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            val active = tintOverride ?: if (online) SettingsTheme.PRIMARY else 0x66EF4444
            val dim = 0x33FFFFFF
            val cx = w * 0.5f
            val cy = h * 0.78f
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.095f
            val radii = floatArrayOf(w * 0.16f, w * 0.29f, w * 0.42f)
            for (i in radii.indices) {
                p.color = if (online && activeBars >= i + 2) active else dim
                val r = radii[i]
                c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 225f, 90f, false, p)
            }
            p.style = Paint.Style.FILL
            p.color = if (online && activeBars >= 1) active else dim
            c.drawCircle(cx, cy, w * 0.075f, p)
        }
    }

    fun padlock(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.095f
            c.drawArc(RectF(w * 0.30f, h * 0.16f, w * 0.70f, h * 0.56f), 180f, 180f, false, p)
            p.style = Paint.Style.FILL
            c.drawRoundRect(RectF(w * 0.22f, h * 0.44f, w * 0.78f, h * 0.84f), w * 0.09f, w * 0.09f, p)
        }
    }

    fun ethernet(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.09f
            c.drawRoundRect(RectF(w * 0.18f, h * 0.20f, w * 0.82f, h * 0.70f), w * 0.08f, w * 0.08f, p)
            p.style = Paint.Style.FILL
            c.drawRect(w * 0.44f, h * 0.70f, w * 0.56f, h * 0.86f, p)
            c.drawRect(w * 0.26f, h * 0.82f, w * 0.74f, h * 0.90f, p)
            val pw = w * 0.07f
            for (t in floatArrayOf(0.32f, 0.50f, 0.68f)) {
                c.drawRect(w * t - pw / 2f, h * 0.22f, w * t + pw / 2f, h * 0.40f, p)
            }
        }
    }

    fun tv(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.09f
            c.drawRoundRect(RectF(w * 0.14f, h * 0.20f, w * 0.86f, h * 0.70f), w * 0.08f, w * 0.08f, p)
            c.drawLine(w * 0.34f, h * 0.82f, w * 0.66f, h * 0.82f, p)
            c.drawLine(w * 0.50f, h * 0.70f, w * 0.50f, h * 0.82f, p)
        }
    }

    fun apps(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.FILL
            val sz = w * 0.24f
            val r = w * 0.05f
            for (row in 0..1) {
                for (col in 0..1) {
                    val x = w * (0.20f + col * 0.36f)
                    val y = h * (0.20f + row * 0.36f)
                    c.drawRoundRect(RectF(x, y, x + sz, y + sz), r, r, p)
                }
            }
        }
    }

    fun tune(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.09f
            c.drawLine(w * 0.18f, h * 0.30f, w * 0.82f, h * 0.30f, p)
            c.drawLine(w * 0.18f, h * 0.50f, w * 0.82f, h * 0.50f, p)
            c.drawLine(w * 0.18f, h * 0.70f, w * 0.82f, h * 0.70f, p)
            p.style = Paint.Style.FILL
            c.drawCircle(w * 0.36f, h * 0.30f, w * 0.09f, p)
            c.drawCircle(w * 0.64f, h * 0.50f, w * 0.09f, p)
            c.drawCircle(w * 0.42f, h * 0.70f, w * 0.09f, p)
        }
    }

    fun info(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.09f
            c.drawCircle(w * 0.5f, h * 0.5f, w * 0.34f, p)
            p.style = Paint.Style.FILL
            c.drawCircle(w * 0.5f, h * 0.33f, w * 0.055f, p)
            c.drawRect(w * 0.455f, h * 0.44f, w * 0.545f, h * 0.69f, p)
        }
    }

    fun remote(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.085f
            c.drawRoundRect(RectF(w * 0.28f, h * 0.14f, w * 0.72f, h * 0.86f), w * 0.14f, w * 0.14f, p)
            p.style = Paint.Style.FILL
            c.drawCircle(w * 0.50f, h * 0.34f, w * 0.09f, p)
            c.drawCircle(w * 0.42f, h * 0.56f, w * 0.045f, p)
            c.drawCircle(w * 0.58f, h * 0.56f, w * 0.045f, p)
            c.drawCircle(w * 0.42f, h * 0.70f, w * 0.045f, p)
            c.drawCircle(w * 0.58f, h * 0.70f, w * 0.045f, p)
        }
    }

    fun arrowBack(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.095f
            c.drawLine(w * 0.78f, h * 0.5f, w * 0.24f, h * 0.5f, p)
            val path = Path().apply {
                moveTo(w * 0.46f, h * 0.26f)
                lineTo(w * 0.22f, h * 0.5f)
                lineTo(w * 0.46f, h * 0.74f)
            }
            c.drawPath(path, p)
        }
    }

    fun chevronRight(color: Int): Drawable = object : Vec(color) {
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

    fun clean(color: Int): Drawable = object : Vec(color) {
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
        }
    }

    fun speed(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.095f
            c.drawArc(RectF(w * 0.16f, h * 0.22f, w * 0.84f, h * 0.90f), 195f, 150f, false, p)
            c.drawLine(w * 0.50f, h * 0.62f, w * 0.72f, h * 0.38f, p)
            p.style = Paint.Style.FILL
            c.drawCircle(w * 0.50f, h * 0.62f, w * 0.07f, p)
        }
    }

    fun eye(visible: Boolean, color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.085f
            c.drawOval(RectF(w * 0.16f, h * 0.32f, w * 0.84f, h * 0.68f), p)
            p.style = Paint.Style.FILL
            c.drawCircle(w * 0.5f, h * 0.5f, w * 0.10f, p)
            if (!visible) {
                p.style = Paint.Style.STROKE
                c.drawLine(w * 0.22f, h * 0.22f, w * 0.78f, h * 0.78f, p)
            }
        }
    }

    fun check(color: Int): Drawable = object : Vec(color) {
        override fun drawIcon(c: Canvas, w: Float, h: Float, p: Paint) {
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            p.strokeWidth = w * 0.11f
            val path = Path().apply {
                moveTo(w * 0.22f, h * 0.52f)
                lineTo(w * 0.42f, h * 0.72f)
                lineTo(w * 0.78f, h * 0.30f)
            }
            c.drawPath(path, p)
        }
    }

    private abstract class Vec(color: Int) : Drawable() {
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
