package com.aex.tv.launcher

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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

/**
 * Screen 3: Info Aplikasi — AEX TV OS (Google Stitch 2-Column App Info + Uninstall Modal).
 * - Left (5 cols): 16:9 Banner, Status/Pkg/Version, Action Stack (Open, Force Stop, Clear Cache, Uninstall)
 * - Right (7 cols): Storage Breakdown (async via aexsu), Pin & Auto-Boot Switches, Package Metadata
 */
class AppInfoActivity : Activity() {
    companion object {
        const val EXTRA_PACKAGE = "extra_pkg"
    }

    private lateinit var repo: AppRepository
    private val handler = Handler(Looper.getMainLooper())
    private var entry: AppEntry? = null
    private var storageInfo = SystemStats.AppStorageInfo(0.0, 0.0, 0.0)
    private var activeDialog: Dialog? = null

    private lateinit var statusLabel: TextView
    private var cacheActionValue: TextView? = null
    private var forceStopStatusValue: TextView? = null
    private lateinit var storageTotalTv: TextView
    private lateinit var storageApkTv: TextView
    private lateinit var storageDataTv: TextView
    private lateinit var storageCacheTv: TextView
    private lateinit var pinSwitch: FrameLayout
    private lateinit var autoBootSwitch: FrameLayout
    private var openBtn: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = AppRepository(this)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE) ?: ""
        if (pkg.isEmpty()) {
            finish()
            return
        }
        // Instant obsidian backdrop while loading package info off the main thread
        setContentView(AexDeckBackdropView(this))
        AexExecutors.submit(Runnable {
            val loaded = repo.loadSingleApp(pkg)
            handler.post {
                if (isFinishing) return@post
                if (loaded == null) {
                    finish()
                    return@post
                }
                entry = loaded
                setContentView(buildRoot(loaded))
                loadStorageAsync(loaded.packageName)
                openBtn?.post { openBtn?.requestFocus() }
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        try { activeDialog?.dismiss() } catch (_: Throwable) {}
        activeDialog = null
    }

    private fun buildRoot(app: AppEntry): View {
        val root = FrameLayout(this)
        root.addView(
            AexDeckBackdropView(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        val padX = AexTheme.dp(this, 32f)
        val padTop = AexTheme.dp(this, 24f)
        val padBottom = AexTheme.dp(this, 22f)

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

        val leftCol = buildLeftColumn(app)
        val rightScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = false
        }
        rightScroll.addView(
            buildRightColumn(app),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        cols.addView(leftCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f))
        cols.addView(rightScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 7f).apply {
            marginStart = AexTheme.dp(this@AppInfoActivity, 26f)
        })

        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 18f)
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

        val brand = AexTheme.createBrandLogo(this, AexLang.t("App Info", "Info Aplikasi"))
        bar.addView(brand, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AppInfoActivity, 12f)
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
            marginStart = AexTheme.dp(this@AppInfoActivity, 16f)
        })
        return bar
    }

    private fun buildLeftColumn(app: AppEntry): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // 16:9 Banner Preview (non-focusable visual identity)
        val bannerCard = TvAppCardView(this, app, AexTheme.dp(this, 138f), showPinnedTag = false, onFocused = null).apply {
            isFocusable = false
            isClickable = false
            alpha = 1f
        }
        col.addView(bannerCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Status + Package + Name + Version
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusRow.addView(AexTheme.statusDot(this, AexTheme.PRIMARY))
        statusLabel = TextView(this).apply {
            text = if (app.isPinned) "PINNED" else AexLang.t("INSTALLED", "TERINSTAL")
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.12f
        }
        statusRow.addView(statusLabel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AppInfoActivity, 7f)
        })
        statusRow.addView(TextView(this).apply {
            text = "•"
            setTextColor(AexTheme.ON_SURFACE_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AppInfoActivity, 8f)
            marginEnd = AexTheme.dp(this@AppInfoActivity, 8f)
        })
        statusRow.addView(TextView(this).apply {
            text = app.packageName
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        col.addView(statusRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 14f)
        })

        col.addView(TextView(this).apply {
            text = app.label
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 25f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 4f)
        })

        val verText = AexLang.t(
            "Version ${app.versionName} • Internal Storage",
            "Versi ${app.versionName} • Penyimpanan Internal"
        )
        col.addView(TextView(this).apply {
            text = verText
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 2f)
            bottomMargin = AexTheme.dp(this@AppInfoActivity, 16f)
        })

        // Action Stack
        val gap = AexTheme.dp(this, 8f)

        val openPair = buildActionButton(
            icon = AexIcons.openInNew(AexTheme.PRIMARY),
            label = AexLang.t("Open App", "Buka Aplikasi"),
            trailingText = null,
            showChevron = true,
            destructive = false
        ) {
            repo.launchApp(app)
        }
        openBtn = openPair.first
        col.addView(openPair.first)

        val stopPair = buildActionButton(
            icon = AexIcons.cancel(AexTheme.ON_SURFACE_SOFT),
            label = AexLang.t("Force Stop", "Paksa Berhenti"),
            trailingText = AexLang.t("Active", "Aktif"),
            showChevron = false,
            destructive = false
        ) {
            forceStopStatusValue?.text = "..."
            AexExecutors.submit(Runnable {
                val ok = SystemStats.forceStopApp(app.packageName)
                handler.post {
                    if (!isFinishing) {
                        forceStopStatusValue?.text = if (ok) AexLang.t("Stopped", "Dihentikan") else AexLang.t("Failed", "Gagal")
                        forceStopStatusValue?.setTextColor(if (ok) AexTheme.PRIMARY else AexTheme.ERROR)
                    }
                }
            })
        }
        forceStopStatusValue = stopPair.second
        col.addView(stopPair.first, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })

        val cachePair = buildActionButton(
            icon = AexIcons.clean(AexTheme.ON_SURFACE_SOFT),
            label = AexLang.t("Clear Cache", "Hapus Cache"),
            trailingText = "...",
            showChevron = false,
            destructive = false
        ) {
            cacheActionValue?.text = "..."
            AexExecutors.submit(Runnable {
                val ok = SystemStats.clearAppCache(app.packageName)
                handler.post {
                    if (!isFinishing) {
                        Toast.makeText(
                            this,
                            if (ok) AexLang.t("Cache cleared", "Cache berhasil dibersihkan")
                            else AexLang.t("Failed to clear cache", "Gagal menghapus cache"),
                            Toast.LENGTH_SHORT
                        ).show()
                        loadStorageAsync(app.packageName)
                    }
                }
            })
        }
        cacheActionValue = cachePair.second
        col.addView(cachePair.first, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })

        if (!app.isSystemApp) {
            val uninstallPair = buildActionButton(
                icon = AexIcons.delete(AexTheme.ERROR),
                label = AexLang.t("Uninstall App", "Uninstall Aplikasi"),
                trailingText = null,
                showChevron = false,
                destructive = true
            ) {
                showUninstallConfirmDialog(app)
            }
            col.addView(uninstallPair.first, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        }

        return col
    }

    private fun buildRightColumn(app: AppEntry): View {
        val stack = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val cardGap = AexTheme.dp(this, 14f)

        // Card 1: Storage
        val storageCard = buildCardContainer()
        val sHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        sHeader.addView(TextView(this).apply {
            text = AexLang.t("Storage", "Penyimpanan")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        sHeader.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        storageTotalTv = TextView(this).apply {
            text = AexLang.t("Calculating...", "Menghitung...")
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
        }
        sHeader.addView(storageTotalTv)
        storageCard.addView(sHeader)
        storageCard.addView(AexTheme.divider(this), dividerLp())

        storageApkTv = addKeyValueRow(storageCard, AexLang.t("App Size", "Ukuran Aplikasi"), "...")
        storageDataTv = addKeyValueRow(storageCard, AexLang.t("User Data", "Data Pengguna"), "...")
        storageCacheTv = addKeyValueRow(storageCard, AexLang.t("Cache", "Cache"), "...")
        stack.addView(storageCard)

        // Card 2: Preferences (Pin + Auto-Boot switches)
        val prefCard = buildCardContainer()
        prefCard.addView(TextView(this).apply {
            text = AexLang.t("Preferences", "Izin & Preferensi")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        prefCard.addView(AexTheme.divider(this), dividerLp())

        val pinPair = buildToggleRow(
            title = AexLang.t("Show in Pinned Apps", "Tampilkan di Pinned Apps"),
            desc = AexLang.t("Pin to the top row on Home screen", "Sematkan di baris paling atas layar Beranda"),
            initial = repo.isPinned(app.packageName)
        ) { checked ->
            repo.setPinned(app.packageName, checked)
            statusLabel.text = if (checked) "PINNED" else AexLang.t("INSTALLED", "TERINSTAL")
        }
        pinSwitch = pinPair.second
        prefCard.addView(pinPair.first)

        val bootPair = buildToggleRow(
            title = AexLang.t("Auto-Launch at Boot", "Buka Otomatis saat Boot"),
            desc = AexLang.t("Launch this app automatically when STB powers on", "Langsung jalankan aplikasi saat STB dinyalakan"),
            initial = repo.isAutoBoot(app.packageName)
        ) { checked ->
            repo.setAutoBoot(app.packageName, checked)
        }
        autoBootSwitch = bootPair.second
        prefCard.addView(bootPair.first, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 8f)
        })
        stack.addView(prefCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = cardGap })

        // Card 3: Package Metadata
        val metaCard = buildCardContainer()
        metaCard.addView(TextView(this).apply {
            text = AexLang.t("Package Metadata", "Metadata Paket")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        metaCard.addView(AexTheme.divider(this), dividerLp())
        addKeyValueRow(metaCard, AexLang.t("Install Source", "Sumber Instalasi"), app.sourceLabel)
        addKeyValueRow(metaCard, AexLang.t("Last Updated", "Terakhir Diperbarui"), AexLang.formatDateWithYear(app.lastUpdateTime))
        addKeyValueRow(metaCard, AexLang.t("Last Opened", "Terakhir Dibuka"), AexLang.formatLastOpened(app.lastOpenedTime))
        stack.addView(metaCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = cardGap })

        return stack
    }

    private fun buildCardContainer(): LinearLayout {
        val p = AexTheme.dp(this, 16f)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(this@AppInfoActivity, 0xE618181C.toInt(), AexTheme.OUTLINE_VARIANT, 8f, 1f)
            setPadding(p, p, p, p)
        }
    }

    private fun dividerLp(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AexTheme.dp(this, 1f))).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 10f)
            bottomMargin = AexTheme.dp(this@AppInfoActivity, 10f)
        }

    private fun addKeyValueRow(parent: LinearLayout, key: String, value: String): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val py = AexTheme.dp(this@AppInfoActivity, 4f)
            setPadding(0, py, 0, py)
        }
        row.addView(TextView(this).apply {
            text = key
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        })
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val valTv = TextView(this).apply {
            text = value
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.MONOSPACE
        }
        row.addView(valTv)
        parent.addView(row)
        return valTv
    }

    private fun buildToggleRow(
        title: String,
        desc: String,
        initial: Boolean,
        onToggle: (Boolean) -> Unit
    ): Pair<LinearLayout, FrameLayout> {
        var state = initial
        val px = AexTheme.dp(this, 12f)
        val py = AexTheme.dp(this, 10f)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
            background = AexTheme.focusableRowBg(this@AppInfoActivity, destructive = false, radiusDp = 6f)
        }
        val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        textCol.addView(TextView(this).apply {
            text = title
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        textCol.addView(TextView(this).apply {
            text = desc
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 2f)
        })
        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = AexTheme.dp(this@AppInfoActivity, 14f)
        })

        val sw = AexTheme.createSwitchView(this, state)
        row.addView(sw)
        row.setOnClickListener {
            state = !state
            AexTheme.updateSwitchView(this, sw, state)
            onToggle(state)
        }
        return row to sw
    }

    private fun buildActionButton(
        icon: Drawable,
        label: String,
        trailingText: String?,
        showChevron: Boolean,
        destructive: Boolean,
        onClick: () -> Unit
    ): Pair<LinearLayout, TextView?> {
        val px = AexTheme.dp(this, 14f)
        val py = AexTheme.dp(this, 11f)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
            background = AexTheme.focusableRowBg(this@AppInfoActivity, destructive = destructive)
        }

        val iv = ImageView(this).apply {
            setImageDrawable(icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val iconSz = AexTheme.dp(this, 20f)
        row.addView(iv, LinearLayout.LayoutParams(iconSz, iconSz))

        row.addView(TextView(this).apply {
            text = label
            setTextColor(if (destructive) AexTheme.ERROR else AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = AexTheme.dp(this@AppInfoActivity, 12f)
        })

        var trailingTv: TextView? = null
        if (trailingText != null) {
            trailingTv = TextView(this).apply {
                text = trailingText
                setTextColor(AexTheme.ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.MONOSPACE
            }
            row.addView(trailingTv)
        } else if (showChevron) {
            val chev = ImageView(this).apply {
                setImageDrawable(AexIcons.chevronRight(AexTheme.PRIMARY))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val chevSz = AexTheme.dp(this, 18f)
            row.addView(chev, LinearLayout.LayoutParams(chevSz, chevSz))
        }

        row.setOnClickListener { onClick() }
        return row to trailingTv
    }

    private fun loadStorageAsync(pkg: String) {
        AexExecutors.submit(Runnable {
            val info = SystemStats.readAppStorage(this, pkg)
            handler.post {
                if (!isFinishing) {
                    storageInfo = info
                    storageTotalTv.text = "Total ${SystemStats.formatMb(info.totalMb)}"
                    storageApkTv.text = SystemStats.formatMb(info.apkMb)
                    storageDataTv.text = SystemStats.formatMb(info.dataMb)
                    storageCacheTv.text = SystemStats.formatMb(info.cacheMb)
                    cacheActionValue?.text = SystemStats.formatMb(info.cacheMb)
                }
            }
        })
    }

    /** Stitch-styled destructive Uninstall confirmation modal. */
    private fun showUninstallConfirmDialog(app: AppEntry) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.80f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }

        val pad = AexTheme.dp(this, 22f)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = AexTheme.panelDrawable(this@AppInfoActivity, AexTheme.SURFACE_CONTAINER, AexTheme.ERROR_BORDER, 8f, 1f)
            setPadding(pad, pad, pad, pad)
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iv = ImageView(this).apply {
            setImageDrawable(AexIcons.delete(AexTheme.ERROR))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val iconSz = AexTheme.dp(this, 24f)
        topRow.addView(iv, LinearLayout.LayoutParams(iconSz, iconSz))
        topRow.addView(TextView(this).apply {
            text = AexLang.t("Uninstall ${app.label}?", "Uninstall ${app.label}?")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AppInfoActivity, 10f)
        })
        card.addView(topRow)

        val freedTxt = SystemStats.formatMb(storageInfo.totalMb)
        card.addView(TextView(this).apply {
            text = AexLang.t("${app.packageName} • $freedTxt will be freed", "${app.packageName} • $freedTxt akan dibebaskan")
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 10f)
        })

        card.addView(TextView(this).apply {
            text = AexLang.t(
                "All local user data and cache for this app will be permanently removed from TV storage.",
                "Semua data pengguna dan cache lokal aplikasi ini akan dihapus permanen dari penyimpanan TV."
            )
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AppInfoActivity, 8f)
            bottomMargin = AexTheme.dp(this@AppInfoActivity, 18f)
        })

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val py = AexTheme.dp(this, 10f)
        val px = AexTheme.dp(this, 18f)

        val cancelBtn = TextView(this).apply {
            text = AexLang.t("Cancel", "Batal")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(px, py, px, py)
            isFocusable = true
            isClickable = true
            background = AexTheme.focusableRowBg(this@AppInfoActivity, destructive = false)
            setOnClickListener { dialog.dismiss() }
        }

        val confirmBtn = TextView(this).apply {
            text = AexLang.t("Delete App", "Hapus Aplikasi")
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(px, py, px, py)
            isFocusable = true
            isClickable = true
            background = AexTheme.primaryButtonBg(this@AppInfoActivity, destructive = true)
            setOnClickListener {
                dialog.dismiss()
                Toast.makeText(this@AppInfoActivity, AexLang.t("Uninstalling...", "Menghapus aplikasi..."), Toast.LENGTH_SHORT).show()
                AexExecutors.submit(Runnable {
                    val ok = SystemStats.uninstallApp(app.packageName)
                    handler.post {
                        if (!isFinishing) {
                            if (ok) {
                                Toast.makeText(this@AppInfoActivity, AexLang.t("Uninstalled", "Aplikasi dihapus"), Toast.LENGTH_SHORT).show()
                                finish()
                            } else {
                                Toast.makeText(this@AppInfoActivity, AexLang.t("Uninstall failed", "Gagal menghapus aplikasi"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                })
            }
        }

        btnRow.addView(cancelBtn)
        btnRow.addView(confirmBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AppInfoActivity, 10f)
        })
        card.addView(btnRow)

        activeDialog?.dismiss()
        activeDialog = dialog
        dialog.setContentView(card, ViewGroup.LayoutParams(AexTheme.dp(this, 460f), ViewGroup.LayoutParams.WRAP_CONTENT))
        dialog.show()
        cancelBtn.post { cancelBtn.requestFocus() }
    }
}
