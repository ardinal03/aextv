package com.aex.tv.settings

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * AEX Settings v3.0 — Google Stitch "AEXDeck Obsidian + Signal Green" Component System.
 * Unified tokens & 100ms D-pad focus language matching AEX Launcher v3.0.
 */
object SettingsTheme {
    const val SURFACE = 0xFF09090B.toInt()
    const val SURFACE_CONTAINER_LOW = 0xFF111114.toInt()
    const val SURFACE_CONTAINER = 0xFF18181C.toInt()
    const val SURFACE_CONTAINER_HIGH = 0xFF222228.toInt()
    const val PANEL_BG = 0xE618181C.toInt()

    const val ON_SURFACE = 0xFFFFFFFF.toInt()
    const val ON_SURFACE_SOFT = 0xB3FFFFFF.toInt()
    const val ON_SURFACE_VARIANT = 0xFFA1A1AA.toInt()
    const val ON_SURFACE_MUTED = 0x66FFFFFF.toInt()

    const val PRIMARY = 0xFF22C55E.toInt()
    const val ON_PRIMARY = 0xFF052E16.toInt()
    const val PRIMARY_TINT_15 = 0x2622C55E.toInt()
    const val PRIMARY_TINT_10 = 0x1A22C55E.toInt()

    const val OUTLINE = 0xFF787880.toInt()
    const val OUTLINE_VARIANT = 0xFF27272A.toInt()
    const val OUTLINE_SUBTLE = 0x9927272A.toInt()

    const val WARNING = 0xFFF59E0B.toInt()
    const val WARNING_TINT_15 = 0x26F59E0B.toInt()
    const val WARNING_BORDER = 0x66F59E0B.toInt()
    const val ERROR = 0xFFEF4444.toInt()
    const val ERROR_TINT_15 = 0x26EF4444.toInt()
    const val ERROR_BORDER = 0x66EF4444.toInt()

    const val FOCUS_DURATION_MS = 100L

    fun dp(ctx: Context, value: Float): Int =
        Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, ctx.resources.displayMetrics))

    fun panelDrawable(
        ctx: Context,
        bg: Int = PANEL_BG,
        border: Int = OUTLINE_VARIANT,
        radiusDp: Float = 8f,
        strokeDp: Float = 1f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, radiusDp).toFloat()
        setColor(bg)
        if (strokeDp > 0f) setStroke(Math.max(1, dp(ctx, strokeDp)), border)
    }

    fun focusableRowBg(ctx: Context, destructive: Boolean = false, radiusDp: Float = 6f): StateListDrawable {
        val focused = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(if (destructive) ERROR_TINT_15 else PRIMARY_TINT_15)
            setStroke(dp(ctx, 2f), if (destructive) ERROR else PRIMARY)
        }
        val idle = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setColor(0xCC111114.toInt())
            setStroke(Math.max(1, dp(ctx, 1f)), if (destructive) ERROR_BORDER else OUTLINE_SUBTLE)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), idle)
        }
    }

    fun primaryButtonBg(ctx: Context, destructive: Boolean = false): StateListDrawable {
        val focused = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 6f).toFloat()
            setColor(if (destructive) 0xFFF87171.toInt() else 0xFF4ADE80.toInt())
            setStroke(dp(ctx, 2f), ON_SURFACE)
        }
        val idle = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 6f).toFloat()
            setColor(if (destructive) ERROR else PRIMARY)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), idle)
        }
    }

    fun sidebarItemBg(ctx: Context, active: Boolean, focused: Boolean): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, 6f).toFloat()
        when {
            focused -> {
                setColor(PRIMARY_TINT_15)
                setStroke(dp(ctx, 2f), PRIMARY)
            }
            active -> {
                setColor(0xD918181C.toInt())
                setStroke(Math.max(1, dp(ctx, 1.5f)), PRIMARY)
            }
            else -> {
                setColor(0xB3111114.toInt())
                setStroke(Math.max(1, dp(ctx, 1f)), OUTLINE_SUBTLE)
            }
        }
    }

    fun circleIconBg(ctx: Context, focused: Boolean): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (focused) PRIMARY_TINT_15 else 0x00000000)
        if (focused) setStroke(dp(ctx, 2f), PRIMARY)
    }

    fun createBackButton(ctx: Context, onClick: () -> Unit): FrameLayout {
        val size = dp(ctx, 38f)
        val iconSz = dp(ctx, 20f)
        val btn = FrameLayout(ctx).apply {
            isFocusable = true
            isClickable = true
            background = circleIconBg(ctx, false)
            layoutParams = LinearLayout.LayoutParams(size, size)
        }
        val iv = ImageView(ctx).apply {
            setImageDrawable(SettingsIcons.arrowBack(ON_SURFACE_VARIANT))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        btn.addView(iv, FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER))
        btn.setOnFocusChangeListener { v, hasFocus ->
            v.background = circleIconBg(ctx, hasFocus)
            iv.setImageDrawable(SettingsIcons.arrowBack(if (hasFocus) PRIMARY else ON_SURFACE_VARIANT))
        }
        btn.setOnClickListener { onClick() }
        return btn
    }

    @Suppress("DEPRECATION")
    fun updateTopbarNetworkIcon(ctx: Context, iv: ImageView?) {
        if (iv == null) return
        try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val info = cm?.activeNetworkInfo
            if (info != null && info.isConnected) {
                if (info.type == ConnectivityManager.TYPE_ETHERNET) {
                    iv.setImageDrawable(SettingsIcons.ethernet(PRIMARY))
                    return
                }
                if (info.type == ConnectivityManager.TYPE_WIFI) {
                    val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    val rssi = wm?.connectionInfo?.rssi ?: -65
                    val bars = (WifiManager.calculateSignalLevel(rssi, 4) + 1).coerceIn(1, 4)
                    iv.setImageDrawable(SettingsIcons.wifiBars(bars, true))
                    return
                }
            }
        } catch (_: Throwable) {}
        iv.setImageDrawable(SettingsIcons.wifiBars(0, false))
    }

    fun createBrandTopbar(
        ctx: Context,
        pageTitle: String,
        onBack: () -> Unit,
        wifiIconOut: ((ImageView) -> Unit)? = null,
        clockOut: ((TextView, TextView) -> Unit)? = null,
        backBtnOut: ((View) -> Unit)? = null
    ): LinearLayout {
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val backBtn = createBackButton(ctx, onBack)
        bar.addView(backBtn)
        backBtnOut?.invoke(backBtn)

        val brand = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brand.addView(TextView(ctx).apply {
            text = "AEX"
            setTextColor(ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = -0.02f
        })
        brand.addView(TextView(ctx).apply {
            text = "TV"
            setTextColor(PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            letterSpacing = 0.04f
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(ctx, 5f)
        })
        brand.addView(TextView(ctx).apply {
            text = "/"
            setTextColor(0x59FFFFFF)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(ctx, 10f)
            marginEnd = dp(ctx, 10f)
        })
        brand.addView(TextView(ctx).apply {
            text = pageTitle
            setTextColor(ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        bar.addView(brand, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(ctx, 12f)
        })
        bar.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))

        val clockBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        val clockTv = TextView(ctx).apply {
            text = AexStrings.formatClock()
            setTextColor(ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.MONOSPACE
            includeFontPadding = false
        }
        val dateTv = TextView(ctx).apply {
            text = AexStrings.formatFullDate()
            setTextColor(ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        clockBox.addView(clockTv)
        clockBox.addView(dateTv)
        bar.addView(clockBox)
        clockOut?.invoke(clockTv, dateTv)

        val wifiWrap = FrameLayout(ctx)
        val wifiIv = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        updateTopbarNetworkIcon(ctx, wifiIv)
        val sz = dp(ctx, 24f)
        wifiWrap.addView(wifiIv, FrameLayout.LayoutParams(sz, sz, Gravity.CENTER))
        bar.addView(wifiWrap, LinearLayout.LayoutParams(dp(ctx, 36f), dp(ctx, 36f)).apply {
            marginStart = dp(ctx, 16f)
        })
        wifiIconOut?.invoke(wifiIv)
        return bar
    }

    fun sectionTitle(ctx: Context, title: String): TextView = TextView(ctx).apply {
        text = title
        setTextColor(ON_SURFACE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        letterSpacing = -0.01f
    }

    fun sectionSubtitle(ctx: Context, sub: String): TextView = TextView(ctx).apply {
        text = sub
        setTextColor(ON_SURFACE_VARIANT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(ctx, 3f)
            bottomMargin = dp(ctx, 16f)
        }
    }

    fun groupHeader(ctx: Context, text: String): TextView = TextView(ctx).apply {
        this.text = text.uppercase()
        setTextColor(PRIMARY)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        letterSpacing = 0.10f
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(ctx, 16f)
            bottomMargin = dp(ctx, 8f)
        }
    }

    fun cardBox(ctx: Context): LinearLayout {
        val p = dp(ctx, 16f)
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = panelDrawable(ctx)
            setPadding(p, p, p, p)
        }
    }

    fun divider(ctx: Context): View = View(ctx).apply {
        setBackgroundColor(OUTLINE_VARIANT)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 1f))).apply {
            topMargin = dp(ctx, 8f)
            bottomMargin = dp(ctx, 8f)
        }
    }

    fun createSwitchView(ctx: Context, checked: Boolean): FrameLayout {
        val track = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 42f), dp(ctx, 22f))
        }
        val thumb = View(ctx)
        track.addView(thumb, FrameLayout.LayoutParams(dp(ctx, 16f), dp(ctx, 16f), Gravity.CENTER_VERTICAL))
        updateSwitchView(ctx, track, checked)
        return track
    }

    fun updateSwitchView(ctx: Context, track: FrameLayout, checked: Boolean) {
        track.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 999f).toFloat()
            setColor(if (checked) PRIMARY else SURFACE_CONTAINER_HIGH)
            if (!checked) setStroke(Math.max(1, dp(ctx, 1f)), OUTLINE_VARIANT)
        }
        val thumb = track.getChildAt(0)
        thumb.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (checked) ON_PRIMARY else ON_SURFACE_VARIANT)
        }
        val lp = thumb.layoutParams as FrameLayout.LayoutParams
        val pad = dp(ctx, 3f)
        lp.gravity = Gravity.CENTER_VERTICAL or if (checked) Gravity.END else Gravity.START
        lp.marginStart = pad
        lp.marginEnd = pad
        thumb.layoutParams = lp
    }

    fun actionRow(
        ctx: Context,
        title: String,
        subtitle: String? = null,
        value: String? = null,
        valueColor: Int = PRIMARY,
        showChevron: Boolean = false,
        destructive: Boolean = false,
        leadingIcon: Drawable? = null,
        onClick: () -> Unit
    ): LinearLayout {
        val px = dp(ctx, 14f)
        val py = dp(ctx, 12f)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
            background = focusableRowBg(ctx, destructive = destructive)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 8f)
            }
        }
        if (leadingIcon != null) {
            val iv = ImageView(ctx).apply {
                setImageDrawable(leadingIcon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val sz = dp(ctx, 20f)
            row.addView(iv, LinearLayout.LayoutParams(sz, sz).apply { marginEnd = dp(ctx, 12f) })
        }

        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(ctx).apply {
            text = title
            setTextColor(if (destructive) ERROR else ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        if (!subtitle.isNullOrEmpty()) {
            col.addView(TextView(ctx).apply {
                text = subtitle
                setTextColor(ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 2f)
            })
        }
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(ctx, 12f)
        })

        if (!value.isNullOrEmpty()) {
            row.addView(TextView(ctx).apply {
                text = value
                setTextColor(valueColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.MONOSPACE
            })
        }
        if (showChevron) {
            val chev = ImageView(ctx).apply {
                setImageDrawable(SettingsIcons.chevronRight(ON_SURFACE_VARIANT))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val sz = dp(ctx, 18f)
            row.addView(chev, LinearLayout.LayoutParams(sz, sz).apply {
                marginStart = dp(ctx, 8f)
            })
            row.setOnFocusChangeListener { _, hasFocus ->
                chev.setImageDrawable(SettingsIcons.chevronRight(if (hasFocus) PRIMARY else ON_SURFACE_VARIANT))
            }
        }
        row.setOnClickListener { onClick() }
        return row
    }

    fun toggleRow(
        ctx: Context,
        title: String,
        subtitle: String? = null,
        checked: Boolean,
        onClick: () -> Unit
    ): LinearLayout {
        val px = dp(ctx, 14f)
        val py = dp(ctx, 12f)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
            background = focusableRowBg(ctx)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 8f)
            }
        }
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(ctx).apply {
            text = title
            setTextColor(ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        if (!subtitle.isNullOrEmpty()) {
            col.addView(TextView(ctx).apply {
                text = subtitle
                setTextColor(ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 2f)
            })
        }
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(ctx, 14f)
        })
        row.addView(createSwitchView(ctx, checked))
        row.setOnClickListener { onClick() }
        return row
    }

    fun kvRow(ctx: Context, key: String, value: String, valueColor: Int = ON_SURFACE): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val py = dp(ctx, 5f)
            setPadding(0, py, 0, py)
        }
        row.addView(TextView(ctx).apply {
            text = key
            setTextColor(ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        })
        row.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        row.addView(TextView(ctx).apply {
            text = value
            setTextColor(valueColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.MONOSPACE
        })
        return row
    }
}
