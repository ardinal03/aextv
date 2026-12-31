package com.aex.tv.settings

import android.app.Activity
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedReader
import java.io.FileReader

/**
 * Stitch Sub-Screen: Kalibrasi Layar & HDMI — AEX TV OS.
 * - Left (6 cols): Overscan safe-area visual preview with 4 Signal Green corners, +/- live scaler, Full-Screen Guide CTA
 * - Right (6 cols): HDMI Output Resolution selector cards with Amlogic scaler sync + 10s safety revert modal
 */
class HdmiCalibrationActivity : Activity() {
    private var curMode = "1080p60hz"
    private var curAxis = "0 0 1919 1079"
    private var scalePct = 100
    private var scaleDirty = false
    private var activeDialog: Dialog? = null

    private lateinit var previewBox: SafeAreaPreviewView
    private lateinit var scaleBadgeTv: TextView
    private lateinit var scaleValueTv: TextView
    private lateinit var marginHintTv: TextView
    private lateinit var resListBox: LinearLayout
    private lateinit var minusBtn: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        curMode = DisplaySection.readFirstLine("/sys/class/display/mode", "1080p60hz")
        curAxis = DisplaySection.readFirstLine("/sys/class/graphics/fb0/window_axis", DisplaySection.defaultAxisForMode(curMode))
        scalePct = OverscanOverlay.estimatePercent(curAxis, baseWidthFor(curMode))

        setContentView(buildRoot())
        updateScaleUi()
        renderResolutions()
        minusBtn.post { minusBtn.requestFocus() }
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { activeDialog?.dismiss() }
        activeDialog = null
        if (scaleDirty) {
            scaleDirty = false
            OverscanOverlay.applyLiveAxis(curAxis)
        }
    }

    private fun baseWidthFor(mode: String): Int = when {
        mode.startsWith("720") -> 1280
        mode.startsWith("2160") -> 3840
        mode.startsWith("576") || mode.startsWith("480") -> 720
        else -> 1920
    }

    private fun baseHeightFor(mode: String): Int = when {
        mode.startsWith("720") -> 720
        mode.startsWith("2160") -> 2160
        mode.startsWith("576") -> 576
        mode.startsWith("480") -> 480
        else -> 1080
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(AexDeckBackdropView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val padX = SettingsTheme.dp(this, 32f)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, SettingsTheme.dp(this@HdmiCalibrationActivity, 24f), padX, SettingsTheme.dp(this@HdmiCalibrationActivity, 18f))
        }

        content.addView(SettingsTheme.createBrandTopbar(
            this,
            AexStrings.t("Display & HDMI Calibration", "Kalibrasi Layar & HDMI"),
            onBack = { finish() }
        ))

        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        cols.addView(buildLeftOverscanPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 6f))
        cols.addView(buildRightResolutionPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 6f).apply {
            marginStart = SettingsTheme.dp(this@HdmiCalibrationActivity, 20f)
        })
        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = SettingsTheme.dp(this@HdmiCalibrationActivity, 16f)
        })

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildLeftOverscanPanel(): View {
        val card = SettingsTheme.cardBox(this)

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = AexStrings.t("Safe Area Preview (Overscan)", "Pratinjau Area Aman (Overscan)")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        scaleBadgeTv = TextView(this).apply {
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            val px = SettingsTheme.dp(this@HdmiCalibrationActivity, 8f)
            val py = SettingsTheme.dp(this@HdmiCalibrationActivity, 3f)
            setPadding(px, py, px, py)
            background = SettingsTheme.panelDrawable(this@HdmiCalibrationActivity, SettingsTheme.PRIMARY_TINT_15, SettingsTheme.PRIMARY, 4f, 1f)
        }
        head.addView(scaleBadgeTv)
        card.addView(head)

        // Visual 16:9 Safe Area Preview Frame
        previewBox = SafeAreaPreviewView(this)
        card.addView(previewBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, SettingsTheme.dp(this, 160f)).apply {
            topMargin = SettingsTheme.dp(this@HdmiCalibrationActivity, 12f)
        })

        marginHintTv = TextView(this).apply {
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        card.addView(marginHintTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@HdmiCalibrationActivity, 8f)
        })

        // Interactive - / Scale% / + / Reset controls
        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        minusBtn = buildStepBtn("−") { adjustScale(-1) }
        val plusBtn = buildStepBtn("+") { adjustScale(+1) }
        val resetBtn = buildStepBtn(AexStrings.t("Reset 100%", "Reset 100%")) { setScale(100) }
        scaleValueTv = TextView(this).apply {
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }

        ctrlRow.addView(minusBtn, LinearLayout.LayoutParams(SettingsTheme.dp(this, 56f), ViewGroup.LayoutParams.WRAP_CONTENT))
        ctrlRow.addView(scaleValueTv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        ctrlRow.addView(plusBtn, LinearLayout.LayoutParams(SettingsTheme.dp(this, 56f), ViewGroup.LayoutParams.WRAP_CONTENT))
        ctrlRow.addView(resetBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = SettingsTheme.dp(this@HdmiCalibrationActivity, 10f)
        })
        card.addView(ctrlRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@HdmiCalibrationActivity, 12f)
        })

        // Primary CTA: Save Scale + Full-Screen Corner Guide
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val saveBtn = TextView(this).apply {
            text = AexStrings.t("Apply Scale", "Terapkan Skala")
            setTextColor(SettingsTheme.ON_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            val py = SettingsTheme.dp(this@HdmiCalibrationActivity, 10f)
            setPadding(SettingsTheme.dp(this@HdmiCalibrationActivity, 12f), py, SettingsTheme.dp(this@HdmiCalibrationActivity, 12f), py)
            isFocusable = true
            isClickable = true
            background = SettingsTheme.primaryButtonBg(this@HdmiCalibrationActivity)
            setOnClickListener {
                val axis = OverscanOverlay.computeAxis(baseWidthFor(curMode), baseHeightFor(curMode), scalePct)
                curAxis = axis
                scaleDirty = false
                OverscanOverlay.persistAxis(this@HdmiCalibrationActivity, axis)
            }
        }
        val liveBtn = TextView(this).apply {
            text = AexStrings.t("Full-Screen Guide", "Panduan Layar Penuh")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            val py = SettingsTheme.dp(this@HdmiCalibrationActivity, 10f)
            setPadding(SettingsTheme.dp(this@HdmiCalibrationActivity, 12f), py, SettingsTheme.dp(this@HdmiCalibrationActivity, 12f), py)
            isFocusable = true
            isClickable = true
            background = SettingsTheme.focusableRowBg(this@HdmiCalibrationActivity)
            setOnClickListener {
                OverscanOverlay.show(this@HdmiCalibrationActivity, curMode, curAxis) {
                    curAxis = DisplaySection.readFirstLine("/sys/class/graphics/fb0/window_axis", curAxis)
                    scalePct = OverscanOverlay.estimatePercent(curAxis, baseWidthFor(curMode))
                    scaleDirty = false
                    updateScaleUi()
                }
            }
        }
        btnRow.addView(saveBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        btnRow.addView(liveBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = SettingsTheme.dp(this@HdmiCalibrationActivity, 10f)
        })
        card.addView(btnRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@HdmiCalibrationActivity, 14f)
        })

        return card
    }

    private fun buildRightResolutionPanel(): View {
        val card = SettingsTheme.cardBox(this)
        card.addView(TextView(this).apply {
            text = AexStrings.t("HDMI Output Resolution", "Resolusi Output HDMI")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = AexStrings.t(
                "Auto-reverts after 10s if TV shows no picture.",
                "Otomatis kembali setelah 10 detik jika TV tidak menampilkan gambar."
            )
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@HdmiCalibrationActivity, 3f)
        })
        card.addView(SettingsTheme.divider(this))

        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        resListBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(resListBox)
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return card
    }

    private fun buildStepBtn(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        setTextColor(SettingsTheme.ON_SURFACE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        gravity = Gravity.CENTER
        val px = SettingsTheme.dp(this@HdmiCalibrationActivity, 12f)
        val py = SettingsTheme.dp(this@HdmiCalibrationActivity, 8f)
        setPadding(px, py, px, py)
        isFocusable = true
        isClickable = true
        background = SettingsTheme.focusableRowBg(this@HdmiCalibrationActivity)
        setOnClickListener { onClick() }
    }

    private fun adjustScale(delta: Int) = setScale((scalePct + delta).coerceIn(90, 100))

    private fun setScale(next: Int) {
        scalePct = next.coerceIn(90, 100)
        scaleDirty = true
        val axis = OverscanOverlay.computeAxis(baseWidthFor(curMode), baseHeightFor(curMode), scalePct)
        OverscanOverlay.applyLiveAxis(axis)
        updateScaleUi()
    }

    private fun updateScaleUi() {
        val margin = 100 - scalePct
        scaleBadgeTv.text = AexStrings.t("Scale $scalePct%", "Skala $scalePct%")
        scaleValueTv.text = "$scalePct%"
        marginHintTv.text = AexStrings.t(
            "${curMode.uppercase()} • Edge margin: $margin%",
            "${curMode.uppercase()} • Margin tepi: $margin%"
        )
        previewBox.updatePreview(scalePct, curMode.uppercase())
    }

    private fun renderResolutions() {
        val focusedIdx = (0 until resListBox.childCount).firstOrNull { resListBox.getChildAt(it).hasFocus() } ?: -1
        resListBox.removeAllViews()
        val detected = readDispCaps()
        val modes = if (detected.isNotEmpty()) detected else listOf("1080p60hz", "1080p50hz", "720p60hz", "720p50hz", "576cvbs")

        for (mode in modes) {
            if (!RootShell.isValidDisplayMode(mode)) continue
            val active = mode == curMode
            val desc = when {
                mode == "1080p60hz" -> AexStrings.t("Full HD • Recommended", "Full HD • Disarankan")
                mode == "1080p50hz" -> AexStrings.t("Full HD • PAL Broadcast", "Full HD • Standar PAL")
                mode.startsWith("720p") -> AexStrings.t("HD • Older LED TV / Low RAM", "HD • TV LED Lama / Hemat RAM")
                mode.startsWith("2160p") -> "Ultra HD 4K"
                mode.endsWith("cvbs") -> AexStrings.t("Analog AV / CVBS Output", "Output AV / CVBS Analog")
                else -> AexStrings.t("TV EDID supported mode", "Mode didukung EDID TV")
            }
            resListBox.addView(SettingsTheme.actionRow(
                ctx = this,
                title = mode.uppercase(),
                subtitle = desc,
                value = if (active) AexStrings.t("Active", "Aktif") else null,
                valueColor = SettingsTheme.PRIMARY
            ) {
                if (!active) switchResolutionWithSafety(mode)
            })
        }
        if (focusedIdx >= 0 && resListBox.childCount > 0) {
            val target = resListBox.getChildAt(focusedIdx.coerceAtMost(resListBox.childCount - 1))
            target.post { target.requestFocus() }
        }
    }

    private fun switchResolutionWithSafety(newMode: String) {
        val prevMode = curMode
        val prevAxis = curAxis
        val newAxis = DisplaySection.defaultAxisForMode(newMode)
        val cmd = "echo $newMode > /sys/class/display/mode; ${OverscanOverlay.buildScaleSysfsCmd(newAxis)}"
        RootShell.execAsync(cmd) { _, _ ->
            if (!RootShell.isUiAlive(this)) return@execAsync
            runCatching { activeDialog?.dismiss() }
            activeDialog = AexDialog.showCountdownRevert(
                this,
                AexStrings.t("Keep New Resolution?", "Simpan Resolusi Baru?"),
                AexStrings.t("Keep", "Simpan"),
                AexStrings.t("Revert", "Kembalikan"),
                10,
                { sec -> AexStrings.t("Switched to ${newMode.uppercase()}. Reverting in ${sec}s...", "Beralih ke ${newMode.uppercase()}. Kembali dalam $sec detik...") },
                onKeep = {
                    val saveCmd = "mkdir -p /data/misc/aexsu && echo $newMode > /data/misc/aexsu/display_mode && echo \"$newAxis\" > /data/misc/aexsu/window_axis && chmod 644 /data/misc/aexsu/display_mode /data/misc/aexsu/window_axis; setprop ubootenv.var.outputmode $newMode; setprop ubootenv.var.hdmimode $newMode"
                    RootShell.execAsync(saveCmd) { _, _ ->
                        if (!RootShell.isUiAlive(this)) return@execAsync
                        curMode = newMode
                        curAxis = newAxis
                        scalePct = 100
                        scaleDirty = false
                        updateScaleUi()
                        renderResolutions()
                        Toast.makeText(this, AexStrings.t("Saved: ", "Disimpan: ") + newMode.uppercase(), Toast.LENGTH_SHORT).show()
                    }
                },
                onRevert = {
                    val revCmd = "echo $prevMode > /sys/class/display/mode; ${OverscanOverlay.buildScaleSysfsCmd(prevAxis)}"
                    RootShell.execAsync(revCmd)
                }
            )
        }
    }

    private fun readDispCaps(): List<String> {
        val list = ArrayList<String>()
        try {
            BufferedReader(FileReader("/sys/class/amhdmitx/amhdmitx0/disp_cap")).use { br ->
                var line = br.readLine()
                while (line != null) {
                    val clean = line.replace("*", "").trim()
                    if (RootShell.isValidDisplayMode(clean) && !list.contains(clean)) list.add(clean)
                    line = br.readLine()
                }
            }
        } catch (_: Throwable) {}
        // Sort highest resolution + progressive (p before i) + highest refresh rate first
        return list.sortedByDescending { m ->
            val res = Regex("^(\\d+)").find(m)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val prog = if (m.contains("p")) 1 else 0
            val hz = Regex("(\\d+)hz$").find(m)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            res * 1000 + prog * 100 + hz
        }
    }

    private class SafeAreaPreviewView(ctx: android.content.Context) : View(ctx) {
        private var pct = 100
        private var label = "1080P60HZ"
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SettingsTheme.SURFACE_CONTAINER_LOW }
        private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SettingsTheme.OUTLINE_VARIANT
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SettingsTheme.PRIMARY
            style = Paint.Style.STROKE
            strokeWidth = SettingsTheme.dp(ctx, 2.5f).toFloat()
            strokeCap = Paint.Cap.SQUARE
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SettingsTheme.ON_SURFACE_SOFT
            textSize = SettingsTheme.dp(ctx, 14f).toFloat()
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }

        fun updatePreview(scale: Int, modeLabel: String) {
            pct = scale
            label = modeLabel
            invalidate()
        }

        override fun onDraw(c: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            c.drawRoundRect(0f, 0f, w, h, 10f, 10f, bgPaint)
            c.drawRoundRect(1f, 1f, w - 1f, h - 1f, 10f, 10f, framePaint)

            val padFrac = (100 - pct) / 100f * 1.6f + 0.05f
            val l = w * padFrac
            val t = h * padFrac
            val r = w - l
            val b = h - t
            val arm = Math.min(w, h) * 0.14f

            c.drawLine(l, t, l + arm, t, cornerPaint)
            c.drawLine(l, t, l, t + arm, cornerPaint)
            c.drawLine(r, t, r - arm, t, cornerPaint)
            c.drawLine(r, t, r, t + arm, cornerPaint)
            c.drawLine(l, b, l + arm, b, cornerPaint)
            c.drawLine(l, b, l, b - arm, cornerPaint)
            c.drawLine(r, b, r - arm, b, cornerPaint)
            c.drawLine(r, b, r, b - arm, cornerPaint)

            c.drawText("$label • $pct%", w * 0.5f, h * 0.54f, textPaint)
        }
    }
}
