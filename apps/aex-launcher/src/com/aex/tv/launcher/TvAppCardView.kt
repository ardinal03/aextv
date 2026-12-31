package com.aex.tv.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.util.concurrent.Future

/**
 * Low-RAM 16:9 (aspect-video) Stitch TV app card powered by BannerManager (320x180 RGB_565):
 * - Single hardware ImageView (zero nested View overhead per card)
 * - Async off-thread banner resolution with bind-key guard & lifecycle Future cancellation (0 flicker)
 * - Idle: 1px hairline #27272A border, 0.88 opacity -> Focused (100ms): 2.5dp Signal Green #22C55E ring
 */
class TvAppCardView(
    ctx: Context,
    val entry: AppEntry,
    cardHeightPx: Int,
    showPinnedTag: Boolean = false,
    private val onFocused: ((AppEntry) -> Unit)? = null
) : FrameLayout(ctx) {

    private val radiusPx = AexTheme.dp(ctx, 6f).toFloat()
    private val idleRim = RimDrawable(ctx, radiusPx, false)
    private val focusedRim = RimDrawable(ctx, radiusPx, true)
    private val bannerIv: ImageView
    private val focusRingOverlay: View
    private var focusedState = false

    private var boundKey: String = entry.bannerCacheKey
    private var pendingTask: Future<*>? = null

    init {
        isFocusable = true
        isFocusableInTouchMode = false
        isClickable = true
        isLongClickable = true
        alpha = 0.88f

        val surface = FrameLayout(ctx).apply {
            setBackgroundColor(AexTheme.SURFACE_CONTAINER_LOW)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                }
            }
            clipToOutline = true
        }

        bannerIv = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        surface.addView(bannerIv, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        if (showPinnedTag && entry.isPinned) {
            val tag = TextView(ctx).apply {
                text = "PINNED"
                setTextColor(AexTheme.ON_PRIMARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                letterSpacing = 0.08f
                val px = AexTheme.dp(ctx, 6f)
                val py = AexTheme.dp(ctx, 2f)
                setPadding(px, py, px, py)
                background = AexTheme.panelDrawable(ctx, AexTheme.PRIMARY, AexTheme.PRIMARY, 2f, 0f)
            }
            val lp = LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                val m = AexTheme.dp(ctx, 8f)
                setMargins(m, m, m, m)
            }
            surface.addView(tag, lp)
        }

        focusRingOverlay = View(ctx).apply { background = idleRim }
        surface.addView(focusRingOverlay, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        addView(surface, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cardHeightPx))

        setOnFocusChangeListener { _, hasFocus ->
            applyFocus(hasFocus)
            if (hasFocus) onFocused?.invoke(entry)
        }

        bindBanner()
    }

    private fun bindBanner() {
        val key = entry.bannerCacheKey
        boundKey = key
        pendingTask?.cancel(false)
        pendingTask = BannerManager.loadAsync(context, entry) { bmp ->
            if (boundKey == key && bmp != null && !bmp.isRecycled) {
                bannerIv.setImageBitmap(bmp)
            }
        }
    }

    override fun onDetachedFromWindow() {
        pendingTask?.cancel(false)
        pendingTask = null
        super.onDetachedFromWindow()
    }

    private fun applyFocus(focused: Boolean) {
        if (focusedState == focused) return
        focusedState = focused
        focusRingOverlay.background = if (focused) focusedRim else idleRim

        animate()
            .scaleX(if (focused) 1.045f else 1.0f)
            .scaleY(if (focused) 1.045f else 1.0f)
            .alpha(if (focused) 1.0f else 0.88f)
            .setDuration(AexTheme.FOCUS_DURATION_MS)
            .setInterpolator(DecelerateInterpolator())
            .start()
        elevation = if (focused) AexTheme.dp(context, 12f).toFloat() else 0f
    }

    private class RimDrawable(ctx: Context, private val radius: Float, focused: Boolean) : Drawable() {
        private val strokeW = Math.max(1f, AexTheme.dp(ctx, if (focused) 2.5f else 1f).toFloat())
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            color = if (focused) AexTheme.PRIMARY else AexTheme.OUTLINE_SUBTLE
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val inset = strokeW / 2f
            canvas.drawRoundRect(
                RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset),
                radius, radius, paint
            )
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(cf: ColorFilter?) { paint.colorFilter = cf }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
