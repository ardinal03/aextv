package com.aex.tv.launcher

import android.app.Activity
import android.app.Dialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale

/**
 * Screen 10: Pemasang APK Lokal — AEX TV OS (Google Stitch Local Sideload Installer).
 * - Scans /sdcard/Download, /sdcard, and mounted USB drives under /storage and /mnt/media_rw
 * - Reads real PackageManager.getPackageArchiveInfo (label, pkg, versionName, file size)
 * - Installs cleanly via aexsu `pm install -r -d` with strict path validation & Stitch modal
 */
class ApkInstallerActivity : Activity() {
    companion object {
        private const val SRC_ALL = 0
        private const val SRC_DOWNLOAD = 1
        private const val SRC_USB = 2
        private val SAFE_PATH_REGEX = Regex("^[A-Za-z0-9_./ \\-+()\\[\\]]+\\.apk$", RegexOption.IGNORE_CASE)
    }

    private data class ApkItem(
        val path: String,
        val fileName: String,
        val appName: String,
        val pkgName: String,
        val versionName: String,
        val sizeMb: Double,
        val sourceTag: String,
        val isUsb: Boolean
    )

    private val handler = Handler(Looper.getMainLooper())
    private var currentSource = SRC_ALL
    private var allApks: List<ApkItem> = emptyList()
    private var activeDialog: Dialog? = null

    private lateinit var srcAllBtn: LinearLayout
    private lateinit var srcDlBtn: LinearLayout
    private lateinit var srcUsbBtn: LinearLayout
    private lateinit var freeSpaceTv: TextView
    private lateinit var sideloadStateTv: TextView
    private lateinit var rescanBtn: LinearLayout
    private lateinit var rescanLabel: TextView
    private lateinit var countBadgeTv: TextView
    private lateinit var apkListBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildRoot())
        updateStorageTelemetry()
        refreshSourceStyles()
        scanApksAsync()
        rescanBtn.post { rescanBtn.requestFocus() }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        try { activeDialog?.dismiss() } catch (_: Throwable) {}
        activeDialog = null
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(AexDeckBackdropView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val padX = AexTheme.dp(this, 32f)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, AexTheme.dp(this@ApkInstallerActivity, 24f), padX, AexTheme.dp(this@ApkInstallerActivity, 18f))
        }

        // Topbar
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bar.addView(AexTheme.createIconButton(
            this,
            AexIcons.arrowBack(AexTheme.ON_SURFACE_VARIANT),
            AexIcons.arrowBack(AexTheme.PRIMARY),
            AexLang.t("Back", "Kembali")
        ) { finish() })
        bar.addView(AexTheme.createBrandLogo(this, AexLang.t("Local APK Installer", "Pemasang APK Lokal")),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = AexTheme.dp(this@ApkInstallerActivity, 12f)
            })
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val clockBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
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
        content.addView(bar)

        // 2-Column Layout (5:7)
        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        cols.addView(buildLeftPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f))
        cols.addView(buildRightPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 7f).apply {
            marginStart = AexTheme.dp(this@ApkInstallerActivity, 20f)
        })
        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 16f)
        })

        // Footer hint
        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        footer.addView(TextView(this).apply {
            text = AexLang.t("D-Pad Up/Down to select APK • OK to install", "D-Pad Atas/Bawah untuk memilih APK • OK untuk memasang")
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(TextView(this).apply {
            text = AexLang.t("Back to return", "Back untuk kembali")
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        content.addView(footer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 10f)
        })

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildLeftPanel(): View {
        val pad = AexTheme.dp(this, 18f)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(this@ApkInstallerActivity, 0xE618181C.toInt(), AexTheme.OUTLINE_VARIANT, 8f, 1f)
            setPadding(pad, pad, pad, pad)
        }

        card.addView(TextView(this).apply {
            text = AexLang.t("STORAGE SOURCES", "SUMBER PENYIMPANAN")
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.10f
        })
        card.addView(TextView(this).apply {
            text = AexLang.t("Choose APK Location", "Pilih Lokasi APK")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 3f)
            bottomMargin = AexTheme.dp(this@ApkInstallerActivity, 12f)
        })

        val gap = AexTheme.dp(this, 8f)
        srcAllBtn = buildSourceRow(AexLang.t("All Sources", "Semua Sumber"), SRC_ALL)
        srcDlBtn = buildSourceRow("Download / Send Files", SRC_DOWNLOAD)
        srcUsbBtn = buildSourceRow(AexLang.t("USB Drive", "USB Drive"), SRC_USB)
        card.addView(srcAllBtn)
        card.addView(srcDlBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        card.addView(srcUsbBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })

        card.addView(AexTheme.divider(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AexTheme.dp(this, 1f))).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 14f)
            bottomMargin = AexTheme.dp(this@ApkInstallerActivity, 10f)
        })

        freeSpaceTv = addMetaRow(card, AexLang.t("Internal Space", "Ruang Internal"))
        sideloadStateTv = addMetaRow(card, AexLang.t("Sideload Permission", "Izin Sideload"))

        rescanBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            val py = AexTheme.dp(this@ApkInstallerActivity, 11f)
            setPadding(AexTheme.dp(this@ApkInstallerActivity, 16f), py, AexTheme.dp(this@ApkInstallerActivity, 16f), py)
            background = AexTheme.primaryButtonBg(this@ApkInstallerActivity)
        }
        rescanLabel = TextView(this).apply {
            text = AexLang.t("Rescan APKs", "Pindai Ulang APK")
            setTextColor(AexTheme.ON_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        rescanBtn.addView(rescanLabel)
        rescanBtn.setOnClickListener { scanApksAsync() }
        card.addView(rescanBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 16f)
        })
        return card
    }

    private fun buildRightPanel(): View {
        val pad = AexTheme.dp(this, 18f)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(this@ApkInstallerActivity, 0xE618181C.toInt(), AexTheme.OUTLINE_VARIANT, 8f, 1f)
            setPadding(pad, pad, pad, pad)
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = AexLang.t("APK Packages Found", "Paket APK Ditemukan")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        col.addView(TextView(this).apply {
            text = AexLang.t(
                "100% local scan without Play Store • Drop .apk into /sdcard/Download or USB.",
                "Pemindaian lokal tanpa Play Store • Taruh .apk di /sdcard/Download atau USB."
            )
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        head.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        countBadgeTv = TextView(this).apply {
            text = "..."
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        head.addView(countBadgeTv)
        card.addView(head)
        card.addView(AexTheme.divider(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AexTheme.dp(this, 1f))).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 12f)
            bottomMargin = AexTheme.dp(this@ApkInstallerActivity, 10f)
        })

        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        apkListBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(apkListBox)
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return card
    }

    private fun buildSourceRow(label: String, mode: Int): LinearLayout {
        val px = AexTheme.dp(this, 12f)
        val py = AexTheme.dp(this, 10f)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
        }
        row.addView(TextView(this).apply {
            text = label
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        row.setOnClickListener {
            currentSource = mode
            refreshSourceStyles()
            renderApkList()
        }
        return row
    }

    private fun refreshSourceStyles() {
        val pairs = listOf(srcAllBtn to SRC_ALL, srcDlBtn to SRC_DOWNLOAD, srcUsbBtn to SRC_USB)
        for ((btn, mode) in pairs) {
            btn.background = AexTheme.tabButtonBg(this, currentSource == mode)
        }
    }

    private fun addMetaRow(parent: LinearLayout, label: String): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val py = AexTheme.dp(this@ApkInstallerActivity, 4f)
            setPadding(0, py, 0, py)
        }
        row.addView(TextView(this).apply {
            text = label
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val tv = TextView(this).apply {
            text = "--"
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.MONOSPACE
        }
        row.addView(tv)
        parent.addView(row)
        return tv
    }

    private fun updateStorageTelemetry() {
        try {
            val sf = StatFs(Environment.getDataDirectory().path)
            val freeGb = (sf.availableBlocksLong * sf.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            freeSpaceTv.text = String.format(Locale.US, "%.2f GB %s", freeGb, AexLang.t("free", "bebas"))
        } catch (_: Throwable) {
            freeSpaceTv.text = "--"
        }
        @Suppress("DEPRECATION")
        val allowed = try {
            Settings.Secure.getInt(contentResolver, Settings.Secure.INSTALL_NON_MARKET_APPS, 1) == 1
        } catch (_: Throwable) { true }
        sideloadStateTv.text = if (allowed) AexLang.t("Allowed", "Diizinkan") else AexLang.t("Root Sideload", "Root Sideload")
        sideloadStateTv.setTextColor(AexTheme.PRIMARY)
    }

    private fun scanApksAsync() {
        rescanLabel.text = AexLang.t("Scanning...", "Memindai...")
        AexExecutors.submit(Runnable {
            val cmd = "FIND=/system/xbin/busybox; if [ -x \"\$FIND\" ]; then " +
                "\"\$FIND\" find /sdcard/ /mnt/media_rw/ /storage/ -maxdepth 4 -type f -iname '*.apk' 2>/dev/null; " +
                "else find /sdcard/ /mnt/media_rw/ /storage/ -maxdepth 4 -type f -iname '*.apk' 2>/dev/null; fi | head -n 60 | " +
                "while IFS= read -r f; do sz=\$(wc -c < \"\$f\" 2>/dev/null || echo 0); echo \"\$sz|\$f\"; done"
            val raw = SystemStats.runSuCapture(cmd)
            val pm = packageManager
            val seen = HashSet<String>()
            val found = ArrayList<ApkItem>()

            for (line in raw.lineSequence()) {
                val sep = line.indexOf('|')
                if (sep <= 0) continue
                val rootBytes = line.substring(0, sep).trim().toLongOrNull() ?: 0L
                val p = line.substring(sep + 1).trim()
                if (p.isEmpty() || !SAFE_PATH_REGEX.matches(p) || p.contains("..")) continue
                val norm = p.replace("//", "/")
                if (norm.startsWith("/storage/emulated/0/") && seen.contains("/sdcard/" + norm.removePrefix("/storage/emulated/0/"))) continue
                if (norm.startsWith("/storage/self/primary/") && seen.contains("/sdcard/" + norm.removePrefix("/storage/self/primary/"))) continue
                if (!seen.add(norm)) continue

                val f = File(norm)
                val sizeBytes = if (rootBytes > 0L) rootBytes else if (f.exists()) f.length() else 0L
                val sizeMb = sizeBytes / (1024.0 * 1024.0)
                val fileName = norm.substringAfterLast("/")
                val isUsb = norm.startsWith("/mnt/media_rw/") ||
                    (norm.startsWith("/storage/") && !norm.startsWith("/storage/emulated/") && !norm.startsWith("/storage/self/"))
                val sourceTag = when {
                    isUsb -> "USB"
                    norm.contains("Download", true) -> "Download"
                    else -> "Internal"
                }

                var appName = fileName.removeSuffix(".apk")
                var pkgName = AexLang.t("Local APK package", "Paket APK lokal")
                var verName = "1.0"
                try {
                    val pi = pm.getPackageArchiveInfo(norm, 0)
                    if (pi != null) {
                        pi.applicationInfo?.let { ai ->
                            ai.sourceDir = norm
                            ai.publicSourceDir = norm
                            val lbl = ai.loadLabel(pm).toString().trim()
                            if (lbl.isNotEmpty()) appName = lbl
                        }
                        val pPkg = pi.packageName
                        if (!pPkg.isNullOrEmpty()) pkgName = pPkg
                        val pVer = pi.versionName
                        if (!pVer.isNullOrEmpty()) verName = pVer
                    }
                } catch (_: Throwable) {}

                found.add(ApkItem(norm, fileName, appName, pkgName, verName, sizeMb, sourceTag, isUsb))
            }

            handler.post {
                if (!isFinishing) {
                    rescanLabel.text = AexLang.t("Rescan APKs", "Pindai Ulang APK")
                    allApks = found
                    renderApkList()
                }
            }
        })
    }

    private fun renderApkList() {
        apkListBox.removeAllViews()
        val filtered = when (currentSource) {
            SRC_DOWNLOAD -> allApks.filter { !it.isUsb }
            SRC_USB -> allApks.filter { it.isUsb }
            else -> allApks
        }

        countBadgeTv.text = AexLang.t("${filtered.size} .apk files", "${filtered.size} berkas .apk")

        if (filtered.isEmpty()) {
            apkListBox.addView(TextView(this).apply {
                text = AexLang.t(
                    "No .apk files found. Copy APK files to /sdcard/Download or plug in a USB flash drive, then press Rescan.",
                    "Tidak ada berkas .apk ditemukan. Salin file APK ke /sdcard/Download atau colok flashdisk USB, lalu tekan Pindai Ulang."
                )
                setTextColor(AexTheme.ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setPadding(AexTheme.dp(this@ApkInstallerActivity, 4f), AexTheme.dp(this@ApkInstallerActivity, 12f), 0, 0)
            })
            return
        }

        val gap = AexTheme.dp(this, 8f)
        for ((idx, item) in filtered.withIndex()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isFocusable = true
                isClickable = true
                val px = AexTheme.dp(this@ApkInstallerActivity, 12f)
                val py = AexTheme.dp(this@ApkInstallerActivity, 10f)
                setPadding(px, py, px, py)
                background = AexTheme.focusableRowBg(this@ApkInstallerActivity)
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(this).apply {
                text = item.fileName
                setTextColor(AexTheme.ON_SURFACE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val szStr = String.format(Locale.US, "%.1f MB", item.sizeMb)
            col.addView(TextView(this).apply {
                text = "${item.sourceTag} • $szStr • ${item.pkgName} • v${item.versionName}"
                setTextColor(AexTheme.ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.MONOSPACE
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = AexTheme.dp(this@ApkInstallerActivity, 10f)
            })
            row.addView(TextView(this).apply {
                text = AexLang.t("Install", "Pasang")
                setTextColor(AexTheme.PRIMARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                val bpx = AexTheme.dp(this@ApkInstallerActivity, 10f)
                val bpy = AexTheme.dp(this@ApkInstallerActivity, 5f)
                setPadding(bpx, bpy, bpx, bpy)
                background = AexTheme.badgeBg(this@ApkInstallerActivity, AexTheme.PRIMARY_TINT_15, AexTheme.PRIMARY)
            })
            row.setOnClickListener { showInstallDialog(item) }
            apkListBox.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                if (idx > 0) topMargin = gap
            })
        }
    }

    private fun showInstallDialog(item: ApkItem) {
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.80f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        val pad = AexTheme.dp(this, 22f)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(this@ApkInstallerActivity, AexTheme.SURFACE_CONTAINER, AexTheme.OUTLINE_VARIANT, 8f, 1f)
            setPadding(pad, pad, pad, pad)
        }
        card.addView(TextView(this).apply {
            text = AexLang.t("Install ${item.appName}?", "Pasang ${item.appName}?")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = "${item.pkgName} • v${item.versionName} • ${String.format(Locale.US, "%.1f MB", item.sizeMb)}"
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 6f)
        })
        val statusTv = TextView(this).apply {
            text = AexLang.t(
                "This package is stored locally (${item.sourceTag}) and will be installed directly via AEX Root.",
                "Aplikasi ini berasal dari penyimpanan lokal (${item.sourceTag}) dan dipasang langsung via AEX Root."
            )
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        card.addView(statusTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@ApkInstallerActivity, 10f)
            bottomMargin = AexTheme.dp(this@ApkInstallerActivity, 18f)
        })

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        val px = AexTheme.dp(this, 18f)
        val py = AexTheme.dp(this, 10f)
        val cancelBtn = TextView(this).apply {
            text = AexLang.t("Cancel", "Batal")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(px, py, px, py)
            isFocusable = true; isClickable = true
            background = AexTheme.focusableRowBg(this@ApkInstallerActivity)
            setOnClickListener { dlg.dismiss() }
        }
        val installBtn = TextView(this).apply {
            text = AexLang.t("Install Now", "Pasang Sekarang")
            setTextColor(AexTheme.ON_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(px, py, px, py)
            isFocusable = true; isClickable = true
            background = AexTheme.primaryButtonBg(this@ApkInstallerActivity)
        }
        installBtn.setOnClickListener {
            if (!SAFE_PATH_REGEX.matches(item.path) || item.path.contains("..")) return@setOnClickListener
            installBtn.isEnabled = false
            statusTv.text = AexLang.t("Installing package...", "Memasang paket...")
            statusTv.setTextColor(AexTheme.PRIMARY)
            AexExecutors.submit(Runnable {
                // Stage to /data/local/tmp so USB /mnt/media_rw installs always succeed on Android 6
                val installCmd = "cp \"${item.path}\" /data/local/tmp/aex_stage.apk && chmod 644 /data/local/tmp/aex_stage.apk && pm install -r -d /data/local/tmp/aex_stage.apk 2>&1; RC=\$?; rm -f /data/local/tmp/aex_stage.apk; exit \$RC"
                val out = SystemStats.runSuCapture(installCmd)
                val ok = out.contains("Success", ignoreCase = true)
                handler.post {
                    if (!isFinishing) {
                        if (ok) {
                            Toast.makeText(this, AexLang.t("Installed: ", "Terpasang: ") + item.appName, Toast.LENGTH_LONG).show()
                            dlg.dismiss()
                        } else {
                            installBtn.isEnabled = true
                            statusTv.text = AexLang.t("Install failed: ", "Gagal memasang: ") + out.take(160)
                            statusTv.setTextColor(AexTheme.ERROR)
                        }
                    }
                }
            })
        }
        btnRow.addView(cancelBtn)
        btnRow.addView(installBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@ApkInstallerActivity, 10f)
        })
        card.addView(btnRow)
        activeDialog?.dismiss()
        activeDialog = dlg
        dlg.setContentView(card, ViewGroup.LayoutParams(AexTheme.dp(this, 480f), ViewGroup.LayoutParams.WRAP_CONTENT))
        dlg.show()
        installBtn.post { installBtn.requestFocus() }
    }
}
