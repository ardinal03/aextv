package com.aex.tv.launcher

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * AEX TV OS — Stitch Design System ("AEXDeck Obsidian + Signal Green").
 * Zero external dependencies, 10-foot TV typography, 1px hairline separation & 100ms D-pad focus.
 */
object AexTheme {
    // Surface & Void
    const val SURFACE_LOWEST = 0xFF000000.toInt()
    const val SURFACE = 0xFF09090B.toInt()
    const val SURFACE_CONTAINER_LOW = 0xFF111114.toInt()
    const val SURFACE_CONTAINER = 0xFF18181C.toInt()
    const val SURFACE_CONTAINER_HIGH = 0xFF222228.toInt()

    // Foreground
    const val ON_SURFACE = 0xFFFFFFFF.toInt()
    const val ON_SURFACE_SOFT = 0xB3FFFFFF.toInt()     // 70% white
    const val ON_SURFACE_VARIANT = 0xFFA1A1AA.toInt()
    const val ON_SURFACE_MUTED = 0x66FFFFFF.toInt()    // 40% white

    // Primary / Signal Green
    const val PRIMARY = 0xFF22C55E.toInt()
    const val ON_PRIMARY = 0xFF052E16.toInt()
    const val PRIMARY_CONTAINER = 0xFF0D2818.toInt()
    const val ON_PRIMARY_CONTAINER = 0xFFBBF7D0.toInt()
    const val PRIMARY_TINT_15 = 0x2622C55E.toInt()
    const val PRIMARY_TINT_10 = 0x1A22C55E.toInt()

    // Outline / Hairline
    const val OUTLINE = 0xFF787880.toInt()
    const val OUTLINE_VARIANT = 0xFF27272A.toInt()
    const val OUTLINE_SUBTLE = 0x9927272A.toInt()

    // Status
    const val SUCCESS = 0xFF22C55E.toInt()
    const val WARNING = 0xFFF59E0B.toInt()
    const val WARNING_TINT_15 = 0x26F59E0B.toInt()
    const val WARNING_BORDER = 0x66F59E0B.toInt()
    const val ERROR = 0xFFEF4444.toInt()
    const val ERROR_TINT_15 = 0x26EF4444.toInt()
    const val ERROR_BORDER = 0x66EF4444.toInt()

    const val SCRIM_MODAL = 0xCC000000.toInt()
    const val FOCUS_DURATION_MS = 100L

    fun dp(ctx: Context, value: Float): Int =
        Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, ctx.resources.displayMetrics))

    fun panelDrawable(
        ctx: Context,
        bgColor: Int = SURFACE_CONTAINER,
        borderColor: Int = OUTLINE_VARIANT,
        radiusDp: Float = 8f,
        strokeDp: Float = 1f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, radiusDp).toFloat()
        setColor(bgColor)
        if (strokeDp > 0f) {
            setStroke(Math.max(1, dp(ctx, strokeDp)), borderColor)
        }
    }

    fun circleIconBg(ctx: Context, focused: Boolean): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (focused) PRIMARY_TINT_15 else 0x00000000)
        if (focused) {
            setStroke(dp(ctx, 2f), PRIMARY)
        }
    }

    fun focusableRowBg(
        ctx: Context,
        destructive: Boolean = false,
        radiusDp: Float = 6f,
        idleBg: Int = 0xCC111114.toInt()
    ): StateListDrawable {
        val focused = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(if (destructive) ERROR_TINT_15 else PRIMARY_TINT_15)
            setStroke(dp(ctx, 2f), if (destructive) ERROR else PRIMARY)
        }
        val idle = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(idleBg)
            setStroke(Math.max(1, dp(ctx, 1f)), if (destructive) ERROR_BORDER else OUTLINE_SUBTLE)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), idle)
        }
    }

    fun primaryButtonBg(ctx: Context, destructive: Boolean = false): StateListDrawable {
        val base = if (destructive) ERROR else PRIMARY
        val focusColor = if (destructive) 0xFFF87171.toInt() else 0xFF4ADE80.toInt()
        val focused = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 6f).toFloat()
            setColor(focusColor)
            setStroke(dp(ctx, 2f), ON_SURFACE)
        }
        val idle = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 6f).toFloat()
            setColor(base)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), idle)
        }
    }

    fun tabButtonBg(ctx: Context, selected: Boolean): StateListDrawable {
        val focused = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 6f).toFloat()
            setColor(PRIMARY_TINT_15)
            setStroke(dp(ctx, 2f), PRIMARY)
        }
        val idle = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 6f).toFloat()
            setColor(if (selected) PRIMARY_TINT_15 else 0xB3111114.toInt())
            setStroke(Math.max(1, dp(ctx, 1f)), if (selected) PRIMARY else OUTLINE_SUBTLE)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), idle)
        }
    }

    fun badgeBg(ctx: Context, bgColor: Int, borderColor: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, 4f).toFloat()
        setColor(bgColor)
        setStroke(Math.max(1, dp(ctx, 1f)), borderColor)
    }

    fun statusDot(ctx: Context, color: Int): View = View(ctx).apply {
        val d = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
        background = d
        val sz = dp(ctx, 7f)
        layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    fun divider(ctx: Context): View = View(ctx).apply {
        setBackgroundColor(OUTLINE_VARIANT)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 1f)))
    }

    /** Crisp Stitch-style circular icon button with 2dp Signal Green ring on D-pad focus. */
    fun createIconButton(
        ctx: Context,
        iconIdle: android.graphics.drawable.Drawable,
        iconFocused: android.graphics.drawable.Drawable,
        contentDesc: String,
        onClick: () -> Unit
    ): FrameLayout {
        val size = dp(ctx, 38f)
        val iconSz = dp(ctx, 20f)
        val btn = FrameLayout(ctx).apply {
            isFocusable = true
            isClickable = true
            contentDescription = contentDesc
            background = circleIconBg(ctx, false)
        }
        val iv = ImageView(ctx).apply {
            setImageDrawable(iconIdle)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        btn.addView(iv, FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER))
        btn.setOnFocusChangeListener { v, hasFocus ->
            v.background = circleIconBg(ctx, hasFocus)
            iv.setImageDrawable(if (hasFocus) iconFocused else iconIdle)
            v.animate().scaleX(if (hasFocus) 1.08f else 1f).scaleY(if (hasFocus) 1.08f else 1f)
                .setDuration(FOCUS_DURATION_MS).start()
        }
        btn.setOnClickListener { onClick() }
        btn.layoutParams = LinearLayout.LayoutParams(size, size)
        return btn
    }

    /** Stitch pill toggle switch (h=22dp, w=42dp, Signal Green ON / dark container OFF). */
    fun createSwitchView(ctx: Context, checked: Boolean): FrameLayout {
        val w = dp(ctx, 42f)
        val h = dp(ctx, 22f)
        val thumbSz = dp(ctx, 16f)
        val pad = dp(ctx, 3f)
        val track = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(w, h)
        }
        val thumb = View(ctx)
        track.addView(thumb, FrameLayout.LayoutParams(thumbSz, thumbSz, Gravity.CENTER_VERTICAL))
        updateSwitchView(ctx, track, checked)
        return track
    }

    fun updateSwitchView(ctx: Context, track: FrameLayout, checked: Boolean) {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 999f).toFloat()
            setColor(if (checked) PRIMARY else SURFACE_CONTAINER_HIGH)
            if (!checked) setStroke(Math.max(1, dp(ctx, 1f)), OUTLINE_VARIANT)
        }
        track.background = bg
        val thumb = track.getChildAt(0)
        val thumbBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (checked) ON_PRIMARY else ON_SURFACE_VARIANT)
        }
        thumb.background = thumbBg
        val lp = thumb.layoutParams as FrameLayout.LayoutParams
        val pad = dp(ctx, 3f)
        lp.gravity = Gravity.CENTER_VERTICAL or if (checked) Gravity.END else Gravity.START
        lp.marginStart = pad
        lp.marginEnd = pad
        thumb.layoutParams = lp
    }

    /** Builds the exact Stitch typography-only brand logo: bold white "AEX" + Signal Green "TV". */
    fun createBrandLogo(ctx: Context, pageTitle: String? = null): LinearLayout {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val aex = TextView(ctx).apply {
            text = "AEX"
            setTextColor(ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = -0.02f
        }
        val tv = TextView(ctx).apply {
            text = "TV"
            setTextColor(PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            letterSpacing = 0.04f
        }
        box.addView(aex)
        box.addView(tv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(ctx, 5f)
        })
        if (!pageTitle.isNullOrEmpty()) {
            val slash = TextView(ctx).apply {
                text = "/"
                setTextColor(0x59FFFFFF)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            }
            val title = TextView(ctx).apply {
                text = pageTitle
                setTextColor(ON_SURFACE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            box.addView(slash, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(ctx, 10f)
                marginEnd = dp(ctx, 10f)
            })
            box.addView(title)
        }
        return box
    }
}
