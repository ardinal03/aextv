package com.aex.tv.launcher

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * Screen 5: Monitor RAM & Pembersih — AEX TV OS (Google Stitch 2-Column Memory Manager).
 * - Left (5 cols): Honest /proc/meminfo Used/Free RAM, ZRAM Swap, SoC Temp, "Bebaskan RAM Sekarang" CTA, Auto-Trim switch
 * - Right (7 cols): Live running background user apps with RSS MB & per-app "Hentikan" button + Protected AEX Launcher row
 */
class RamMonitorActivity : Activity() {
    private lateinit var repo: AppRepository
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var ramHeaderLabel: TextView
    private lateinit var ramUsedTitle: TextView
    private lateinit var ramFreeSub: TextView
    private lateinit var ramStatusBadge: TextView
    private lateinit var ramBarTrack: FrameLayout
    private lateinit var ramBarFill: View
    private lateinit var ramMaxLabel: TextView

    private lateinit var zramValTv: TextView
    private lateinit var procCountTv: TextView
    private lateinit var socTempTv: TextView
    private lateinit var cleanBtn: LinearLayout
    private lateinit var cleanBtnLabel: TextView
    private lateinit var autoTrimSwitch: FrameLayout

    private lateinit var procListContainer: LinearLayout
    private lateinit var procHeaderBadge: TextView

    private var currentProcs: List<SystemStats.RunningAppProc> = emptyList()
    private var isCleaning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = AppRepository(this)
        setContentView(buildRoot())
        refreshAllAsync()
        cleanBtn.post { cleanBtn.requestFocus() }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(
            AexDeckBackdropView(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        val padX = AexTheme.dp(this, 32f)
        val padTop = AexTheme.dp(this, 24f)
        val padBottom = AexTheme.dp(this, 18f)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, padTop, padX, padBottom)
        }

        content.addView(buildTopbar(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Main 2-column layout (5:7)
        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        cols.addView(buildLeftPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f))
        cols.addView(buildRightPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 7f).apply {
            marginStart = AexTheme.dp(this@RamMonitorActivity, 20f)
        })

        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 16f)
        })

        // Footer D-Pad Hint
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        footer.addView(TextView(this).apply {
            text = AexLang.t(
                "D-Pad to navigate • OK to free RAM or stop an app",
                "D-Pad Atas/Bawah/Kiri/Kanan untuk memilih • OK untuk membersihkan RAM"
            )
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(TextView(this).apply {
            text = AexLang.t("Back to return Home", "Back kembali ke Beranda")
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        content.addView(footer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 12f)
        })

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildTopbar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val backBtn = AexTheme.createIconButton(
            this,
            AexIcons.arrowBack(AexTheme.ON_SURFACE_VARIANT),
            AexIcons.arrowBack(AexTheme.PRIMARY),
            AexLang.t("Back", "Kembali")
        ) { finish() }
        bar.addView(backBtn)

        val brand = AexTheme.createBrandLogo(this, AexLang.t("RAM Monitor", "Monitor RAM"))
        bar.addView(brand, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@RamMonitorActivity, 12f)
        })
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        val clockBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        clockBox.addView(TextView(this).apply {
            text = AexLang.formatClock()
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.MONOSPACE
            includeFontPadding = false
        })
        clockBox.addView(TextView(this).apply {
            text = AexLang.formatFullDate()
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        bar.addView(clockBox)

        val net = SystemStats.getNetwork(this)
        val wifiWrap = FrameLayout(this)
        val iv = ImageView(this).apply {
            setImageDrawable(
                if (net.isEthernet) AexIcons.ethernet(AexTheme.PRIMARY)
                else AexIcons.wifiBars(net.bars, net.online)
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val sz = AexTheme.dp(this, 24f)
        wifiWrap.addView(iv, FrameLayout.LayoutParams(sz, sz, Gravity.CENTER))
        bar.addView(wifiWrap, LinearLayout.LayoutParams(AexTheme.dp(this, 36f), AexTheme.dp(this, 36f)).apply {
            marginStart = AexTheme.dp(this@RamMonitorActivity, 16f)
        })
        return bar
    }

    private fun buildLeftPanel(): View {
        val pad = AexTheme.dp(this, 18f)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(this@RamMonitorActivity, 0xE618181C.toInt(), AexTheme.OUTLINE_VARIANT, 8f, 1f)
            setPadding(pad, pad, pad, pad)
        }

        // Top summary + pressure status badge
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }
        val sumCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ramHeaderLabel = TextView(this).apply {
            text = AexLang.t("SYSTEM MEMORY", "MEMORI SISTEM")
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.12f
        }
        ramUsedTitle = TextView(this).apply {
            text = "-- MB"
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f)
            typeface = Typeface.MONOSPACE
            includeFontPadding = false
        }
        ramFreeSub = TextView(this).apply {
            text = "..."
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        sumCol.addView(ramHeaderLabel)
        sumCol.addView(ramUsedTitle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 4f)
        })
        sumCol.addView(ramFreeSub, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 3f)
        })
        top.addView(sumCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        ramStatusBadge = TextView(this).apply {
            text = "--"
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.06f
            val px = AexTheme.dp(this@RamMonitorActivity, 8f)
            val py = AexTheme.dp(this@RamMonitorActivity, 4f)
            setPadding(px, py, px, py)
            background = AexTheme.badgeBg(this@RamMonitorActivity, AexTheme.PRIMARY_TINT_15, AexTheme.PRIMARY)
        }
        top.addView(ramStatusBadge)
        card.addView(top)

        // Progress Bar
        val barH = AexTheme.dp(this, 10f)
        ramBarTrack = FrameLayout(this).apply {
            background = AexTheme.panelDrawable(this@RamMonitorActivity, AexTheme.SURFACE_CONTAINER_HIGH, AexTheme.SURFACE_CONTAINER_HIGH, 999f, 0f)
        }
        ramBarFill = View(this).apply {
            background = AexTheme.panelDrawable(this@RamMonitorActivity, AexTheme.PRIMARY, AexTheme.PRIMARY, 999f, 0f)
        }
        ramBarTrack.addView(ramBarFill, FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT))
        card.addView(ramBarTrack, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barH).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 14f)
        })

        val scaleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scaleRow.addView(TextView(this).apply {
            text = "0 MB"
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
        })
        scaleRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        ramMaxLabel = TextView(this).apply {
            text = "-- MB"
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
        }
        scaleRow.addView(ramMaxLabel)
        card.addView(scaleRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 5f)
        })

        card.addView(AexTheme.divider(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AexTheme.dp(this, 1f))).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 12f)
            bottomMargin = AexTheme.dp(this@RamMonitorActivity, 10f)
        })

        // Telemetry Rows
        zramValTv = addTelemetryRow(card, AexLang.t("ZRAM Compressed Swap", "ZRAM Swap Terkompresi"), "--")
        procCountTv = addTelemetryRow(card, AexLang.t("Background Processes", "Proses Latar Belakang"), "--")
        socTempTv = addTelemetryRow(card, AexLang.t("SoC Temp (B860H / S905X)", "Suhu SoC (B860H / S905X)"), "--")

        // Primary CTA Button: Bebaskan RAM Sekarang
        cleanBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            val py = AexTheme.dp(this@RamMonitorActivity, 11f)
            setPadding(AexTheme.dp(this@RamMonitorActivity, 16f), py, AexTheme.dp(this@RamMonitorActivity, 16f), py)
            background = AexTheme.primaryButtonBg(this@RamMonitorActivity, destructive = false)
        }
        val cleanIcon = ImageView(this).apply {
            setImageDrawable(AexIcons.clean(AexTheme.ON_PRIMARY))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val icSz = AexTheme.dp(this, 18f)
        cleanBtnLabel = TextView(this).apply {
            text = AexLang.t("Free RAM Now", "Bebaskan RAM Sekarang")
            setTextColor(AexTheme.ON_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        cleanBtn.addView(cleanIcon, LinearLayout.LayoutParams(icSz, icSz))
        cleanBtn.addView(cleanBtnLabel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@RamMonitorActivity, 8f)
        })
        cleanBtn.setOnClickListener { triggerCleanRam() }
        card.addView(cleanBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 14f)
        })

        // Auto-Trim Anti-ANR Toggle Row
        var autoTrim = repo.isAutoTrimEnabled()
        val trimRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            val px = AexTheme.dp(this@RamMonitorActivity, 12f)
            val py = AexTheme.dp(this@RamMonitorActivity, 10f)
            setPadding(px, py, px, py)
            background = AexTheme.focusableRowBg(this@RamMonitorActivity, destructive = false, radiusDp = 6f)
        }
        val trimText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        trimText.addView(TextView(this).apply {
            text = "Auto-Trim Anti-ANR"
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        trimText.addView(TextView(this).apply {
            text = AexLang.t("Auto-trim cache when free < 220 MB", "Pangkas cache otomatis saat bebas < 220 MB")
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        })
        trimRow.addView(trimText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = AexTheme.dp(this@RamMonitorActivity, 10f)
        })
        autoTrimSwitch = AexTheme.createSwitchView(this, autoTrim)
        trimRow.addView(autoTrimSwitch)
        trimRow.setOnClickListener {
            autoTrim = !autoTrim
            repo.setAutoTrimEnabled(autoTrim)
            AexTheme.updateSwitchView(this, autoTrimSwitch, autoTrim)
        }
        card.addView(trimRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 10f)
        })

        return card
    }

    private fun buildRightPanel(): View {
        val pad = AexTheme.dp(this, 18f)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(this@RamMonitorActivity, 0xE618181C.toInt(), AexTheme.OUTLINE_VARIANT, 8f, 1f)
            setPadding(pad, pad, pad, pad)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = AexLang.t("Running Processes", "Proses Berjalan")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        col.addView(TextView(this).apply {
            text = AexLang.t(
                "Select an app to force-stop and free memory.",
                "Pilih aplikasi untuk dihentikan paksa agar RAM lega."
            )
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        header.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        procHeaderBadge = TextView(this).apply {
            text = AexLang.t("Scanning...", "Memindai...")
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            val px = AexTheme.dp(this@RamMonitorActivity, 8f)
            val py = AexTheme.dp(this@RamMonitorActivity, 4f)
            setPadding(px, py, px, py)
            background = AexTheme.badgeBg(this@RamMonitorActivity, AexTheme.PRIMARY_TINT_10, AexTheme.OUTLINE_VARIANT)
        }
        header.addView(procHeaderBadge)
        card.addView(header)

        card.addView(AexTheme.divider(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AexTheme.dp(this, 1f))).apply {
            topMargin = AexTheme.dp(this@RamMonitorActivity, 12f)
            bottomMargin = AexTheme.dp(this@RamMonitorActivity, 10f)
        })

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = false
        }
        procListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(procListContainer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        return card
    }

    private fun addTelemetryRow(parent: LinearLayout, key: String, initial: String): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val py = AexTheme.dp(this@RamMonitorActivity, 4f)
            setPadding(0, py, 0, py)
        }
        row.addView(TextView(this).apply {
            text = key
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val valTv = TextView(this).apply {
            text = initial
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.MONOSPACE
        }
        row.addView(valTv)
        parent.addView(row)
        return valTv
    }

    private fun refreshAllAsync() {
        AexExecutors.submit(Runnable {
            val snap = SystemStats.readRamSnapshot(this)
            val labels = repo.loadAppLabels()
            val procs = SystemStats.readRunningApps(this, labels)
            handler.post {
                if (!isFinishing) {
                    bindRamSnapshot(snap, procs)
                    bindProcessList(procs)
                }
            }
        })
    }

    private fun bindRamSnapshot(snap: SystemStats.RamSnapshot, procs: List<SystemStats.RunningAppProc>) {
        val gb = String.format(Locale.US, "%.2f GB", snap.totalMb / 1024.0)
        ramHeaderLabel.text = AexLang.t("SYSTEM MEMORY ($gb)", "MEMORI SISTEM ($gb)")
        ramUsedTitle.text = "${snap.usedMb} MB"
        val zramDesc = if (snap.zramTotalMb > 0) " • ZRAM ${snap.zramTotalMb} MB" else ""
        ramFreeSub.text = AexLang.t("${snap.availMb} MB free$zramDesc", "${snap.availMb} MB bebas$zramDesc")
        ramMaxLabel.text = "${snap.totalMb} MB"

        val (statusText, statusColor, bgTint, borderCol) = when {
            snap.usedPercent >= 82 -> Quad(AexLang.t("High (${snap.usedPercent}%)", "Tinggi (${snap.usedPercent}%)"), AexTheme.ERROR, AexTheme.ERROR_TINT_15, AexTheme.ERROR_BORDER)
            snap.usedPercent >= 65 -> Quad(AexLang.t("Busy (${snap.usedPercent}%)", "Padat (${snap.usedPercent}%)"), AexTheme.WARNING, AexTheme.WARNING_TINT_15, AexTheme.WARNING_BORDER)
            else -> Quad(AexLang.t("Healthy (${snap.usedPercent}%)", "Lega (${snap.usedPercent}%)"), AexTheme.PRIMARY, AexTheme.PRIMARY_TINT_15, AexTheme.PRIMARY)
        }
        ramStatusBadge.text = statusText
        ramStatusBadge.setTextColor(statusColor)
        ramStatusBadge.background = AexTheme.badgeBg(this, bgTint, borderCol)

        ramBarFill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = AexTheme.dp(this@RamMonitorActivity, 999f).toFloat()
            setColor(statusColor)
        }
        ramBarTrack.post {
            val w = ramBarTrack.width
            if (w > 0) {
                val fillW = Math.max(AexTheme.dp(this, 8f), (w * snap.usedPercent) / 100)
                val lp = ramBarFill.layoutParams
                lp.width = fillW
                ramBarFill.layoutParams = lp
            }
        }

        zramValTv.text = if (snap.zramTotalMb > 0) "${snap.zramUsedMb} MB / ${snap.zramTotalMb} MB" else AexLang.t("Inactive", "Nonaktif")
        val killableCount = procs.count { !it.isProtected }
        val enUnit = if (killableCount == 1) "app" else "apps"
        procCountTv.text = AexLang.t("$killableCount $enUnit can be stopped", "$killableCount aplikasi dapat ditutup")

        if (snap.socTempC > 0) {
            val tempLabel = when {
                snap.socTempC >= 78 -> AexLang.t("Warm", "Hangat")
                else -> "Normal"
            }
            socTempTv.text = "${snap.socTempC}°C • $tempLabel"
            socTempTv.setTextColor(if (snap.socTempC >= 78) AexTheme.WARNING else AexTheme.PRIMARY)
        } else {
            socTempTv.text = "--"
            socTempTv.setTextColor(AexTheme.ON_SURFACE_VARIANT)
        }

        procHeaderBadge.text = if (killableCount > 0) {
            AexLang.t("Ready to clean", "Siap dibersihkan")
        } else {
            AexLang.t("Memory clean", "RAM optimal")
        }
    }

    private fun bindProcessList(procs: List<SystemStats.RunningAppProc>) {
        val focusedChildIdx = (0 until procListContainer.childCount).firstOrNull { procListContainer.getChildAt(it) === currentFocus } ?: -1
        currentProcs = procs
        procListContainer.removeAllViews()

        val focusableRows = ArrayList<View>()
        val gap = AexTheme.dp(this, 8f)
        for ((index, proc) in procs.withIndex()) {
            val row = buildProcRow(proc)
            if (row.isFocusable) focusableRows.add(row)
            procListContainer.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                if (index > 0) topMargin = gap
            })
        }

        if (focusedChildIdx >= 0) {
            val nextTarget = focusableRows.getOrNull(focusedChildIdx.coerceAtMost(focusableRows.lastIndex)) ?: cleanBtn
            nextTarget.post { nextTarget.requestFocus() }
        }
    }

    private fun buildProcRow(proc: SystemStats.RunningAppProc): View {
        val px = AexTheme.dp(this, 12f)
        val py = AexTheme.dp(this, 10f)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = !proc.isProtected
            isClickable = !proc.isProtected
            setPadding(px, py, px, py)
            background = if (proc.isProtected) {
                AexTheme.panelDrawable(this@RamMonitorActivity, AexTheme.SURFACE_CONTAINER_LOW, AexTheme.OUTLINE_SUBTLE, 6f, 1f)
            } else {
                AexTheme.focusableRowBg(this@RamMonitorActivity, destructive = false, radiusDp = 6f)
            }
        }

        val iconView = ImageView(this).apply {
            setImageDrawable(
                if (proc.isProtected) AexIcons.shield(AexTheme.PRIMARY)
                else AexIcons.memory(AexTheme.ON_SURFACE_VARIANT)
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val iconSz = AexTheme.dp(this, 20f)
        row.addView(iconView, LinearLayout.LayoutParams(iconSz, iconSz))

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = proc.label
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        val roleDesc = if (proc.isProtected) {
            AexLang.t("Protected (Anti-Kill)", "Dilindungi (Anti-Kill)")
        } else {
            AexLang.t("Background", "Latar belakang")
        }
        col.addView(TextView(this).apply {
            text = "${proc.packageName} • $roleDesc"
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = AexTheme.dp(this@RamMonitorActivity, 12f)
            marginEnd = AexTheme.dp(this@RamMonitorActivity, 10f)
        })

        if (proc.isProtected) {
            row.addView(TextView(this).apply {
                text = AexLang.t("${proc.rssMb} MB • Core", "${proc.rssMb} MB • Inti")
                setTextColor(AexTheme.PRIMARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.MONOSPACE
            })
        } else {
            row.addView(TextView(this).apply {
                text = "${proc.rssMb} MB"
                setTextColor(AexTheme.ON_SURFACE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.MONOSPACE
            })
            val stopTag = TextView(this).apply {
                text = AexLang.t("Stop", "Hentikan")
                setTextColor(AexTheme.ERROR)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                val spx = AexTheme.dp(this@RamMonitorActivity, 9f)
                val spy = AexTheme.dp(this@RamMonitorActivity, 4f)
                setPadding(spx, spy, spx, spy)
                background = AexTheme.badgeBg(this@RamMonitorActivity, AexTheme.ERROR_TINT_15, AexTheme.ERROR_BORDER)
            }
            row.addView(stopTag, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = AexTheme.dp(this@RamMonitorActivity, 10f)
            })
            row.setOnClickListener {
                stopTag.text = "..."
                AexExecutors.submit(Runnable {
                    SystemStats.forceStopApp(proc.packageName)
                    handler.post {
                        if (!isFinishing) {
                            Toast.makeText(
                                this,
                                AexLang.t("Stopped ${proc.label}", "${proc.label} dihentikan"),
                                Toast.LENGTH_SHORT
                            ).show()
                            refreshAllAsync()
                        }
                    }
                })
            }
        }
        return row
    }

    private fun triggerCleanRam() {
        if (isCleaning) return
        isCleaning = true
        cleanBtnLabel.text = AexLang.t("Cleaning RAM...", "Membersihkan RAM...")
        val killable = currentProcs.filter { !it.isProtected }.map { it.packageName }

        AexExecutors.submit(Runnable {
            val before = SystemStats.readRamSnapshot(this)
            val stopped = SystemStats.cleanRamNow(killable)
            try { Thread.sleep(250L) } catch (_: InterruptedException) {}
            val after = SystemStats.readRamSnapshot(this)
            val gainedMb = (after.availMb - before.availMb).coerceAtLeast(0)
            handler.post {
                isCleaning = false
                if (!isFinishing) {
                    cleanBtnLabel.text = AexLang.t("Free RAM Now", "Bebaskan RAM Sekarang")
                    val msg = AexLang.t(
                        "Freed ~$gainedMb MB ($stopped apps stopped)",
                        "Berhasil lega +$gainedMb MB ($stopped aplikasi ditutup)"
                    )
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    refreshAllAsync()
                }
            }
        })
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
