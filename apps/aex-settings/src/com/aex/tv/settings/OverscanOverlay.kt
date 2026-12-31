package com.aex.tv.settings

import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Full-screen live HDMI overscan adjuster with Signal Green (#22C55E) alignment brackets. */
object OverscanOverlay {

    fun show(ctx: Context, curMode: String, origAxis: String, onSaved: (() -> Unit)? = null) {
        if (!RootShell.isUiAlive(ctx)) return

        val baseW = when {
            curMode.startsWith("720") -> 1280
            curMode.startsWith("2160") -> 3840
            curMode.startsWith("576") || curMode.startsWith("480") -> 720
            else -> 1920
        }
        val baseH = when {
            curMode.startsWith("720") -> 720
            curMode.startsWith("2160") -> 2160
            curMode.startsWith("576") -> 576
            curMode.startsWith("480") -> 480
            else -> 1080
        }

        var pct = estimatePercent(origAxis, baseW)
        var saved = false

        val dlg = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(0xCC05080A.toInt()))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        }

        val root = FrameLayout(ctx)

        // 4 Crisp Signal Green corner brackets at exact framebuffer edges
        val guides = object : View(ctx) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SettingsTheme.PRIMARY
                style = Paint.Style.STROKE
                strokeWidth = SettingsTheme.dp(ctx, 4f).toFloat()
                strokeCap = Paint.Cap.SQUARE
            }

            override fun onDraw(c: Canvas) {
                val cw = width.toFloat()
                val ch = height.toFloat()
                val len = SettingsTheme.dp(ctx, 44f).toFloat()
                val m = p.strokeWidth / 2f
                c.drawLine(m, m, m + len, m, p)
                c.drawLine(m, m, m, m + len, p)
                c.drawLine(cw - m, m, cw - m - len, m, p)
                c.drawLine(cw - m, m, cw - m, m + len, p)
                c.drawLine(m, ch - m, m + len, ch - m, p)
                c.drawLine(m, ch - m, m, ch - m - len, p)
                c.drawLine(cw - m, ch - m, cw - m - len, ch - m, p)
                c.drawLine(cw - m, ch - m, cw - m, ch - m - len, p)
            }
        }
        root.addView(guides, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val hud = SettingsTheme.cardBox(ctx).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            background = SettingsTheme.panelDrawable(ctx, SettingsTheme.SURFACE_CONTAINER, SettingsTheme.PRIMARY, 8f, 1.5f)
        }
        hud.addView(TextView(ctx).apply {
            text = AexStrings.t("Live Screen Scale (Overscan)", "Skala Layar Langsung (Overscan)")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        hud.addView(TextView(ctx).apply {
            text = AexStrings.t("Align all four green corners cleanly with your TV frame.", "Pastikan keempat siku hijau terlihat utuh di pinggiran panel TV.")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 4f)
        })

        val pctText = TextView(ctx).apply {
            text = "$pct%"
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        hud.addView(pctText, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(ctx, 8f)
            bottomMargin = SettingsTheme.dp(ctx, 8f)
        })

        hud.addView(TextView(ctx).apply {
            text = AexStrings.t("◀ / ▶  Adjust 90%–100%   •   OK  Save   •   BACK  Cancel", "◀ / ▶  Atur 90%–100%   •   OK  Simpan   •   BACK  Batal")
            setTextColor(SettingsTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
        })

        root.addView(hud, FrameLayout.LayoutParams(SettingsTheme.dp(ctx, 480f), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        dlg.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP -> {
                    if (pct < 100) {
                        pct++
                        pctText.text = "$pct%"
                        applyLiveAxis(computeAxis(baseW, baseH, pct))
                    }
                    true
                }
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (pct > 90) {
                        pct--
                        pctText.text = "$pct%"
                        applyLiveAxis(computeAxis(baseW, baseH, pct))
                    }
                    true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    saved = true
                    persistAxis(ctx, computeAxis(baseW, baseH, pct), onSaved)
                    dlg.dismiss()
                    true
                }
                else -> false
            }
        }

        dlg.setOnDismissListener {
            if (!saved && RootShell.isValidAxis(origAxis)) applyLiveAxis(origAxis)
        }

        dlg.setContentView(root)
        dlg.show()
    }

    fun computeAxis(baseW: Int, baseH: Int, pct: Int): String {
        val mx = (baseW * (100 - pct)) / 200
        val my = (baseH * (100 - pct)) / 200
        return "$mx $my ${baseW - 1 - mx} ${baseH - 1 - my}"
    }

    fun buildScaleSysfsCmd(axis: String): String =
        "echo 1 > /sys/class/graphics/fb0/freescale_mode 2>/dev/null" +
            "; echo \"0 0 1919 1079\" > /sys/class/graphics/fb0/free_scale_axis 2>/dev/null" +
            "; echo \"$axis\" > /sys/class/graphics/fb0/window_axis" +
            "; echo 0x10001 > /sys/class/graphics/fb0/free_scale"

    fun applyLiveAxis(axis: String) {
        if (RootShell.isValidAxis(axis)) RootShell.execAsync(buildScaleSysfsCmd(axis))
    }

    fun persistAxis(ctx: Context, axis: String, onSaved: (() -> Unit)? = null) {
        if (!RootShell.isValidAxis(axis)) return
        val cmd = buildScaleSysfsCmd(axis) +
            "; mkdir -p /data/misc/aexsu && echo \"$axis\" > /data/misc/aexsu/window_axis && chmod 644 /data/misc/aexsu/window_axis"
        RootShell.execAsync(cmd) { _, _ ->
            if (!RootShell.isUiAlive(ctx)) return@execAsync
            Toast.makeText(ctx, AexStrings.t("Screen scale saved", "Skala layar disimpan"), Toast.LENGTH_SHORT).show()
            onSaved?.invoke()
        }
    }

    fun estimatePercent(axis: String, baseW: Int): Int {
        return try {
            val parts = axis.trim().split(Regex("\\s+"))
            if (parts.size >= 3) {
                val x0 = parts[0].toInt()
                val x1 = parts[2].toInt()
                Math.round(((x1 - x0 + 1) * 100f) / baseW).coerceIn(90, 100)
            } else 96
        } catch (_: Throwable) {
            96
        }
    }
}
