package com.aex.tv.launcher

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Screen 2: Semua Aplikasi — AEX TV OS (Google Stitch 10-foot App Drawer).
 * - Contextual topbar: <- AEX TV / Semua Aplikasi | Clock + Date | 4-bar Wi-Fi
 * - Focused App Header + Local Sort Tabs (Semua / Terakhir Dibuka / Urutan A-Z)
 * - Scrollable 4-column 16:9 card grid with PINNED tags + D-pad footer hints
 */
class AllAppsActivity : Activity() {
    companion object {
        private const val COLUMNS = 4
        private const val SORT_DEFAULT = 0
        private const val SORT_RECENT = 1
        private const val SORT_AZ = 2
    }

    private lateinit var repo: AppRepository
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var clockView: TextView
    private lateinit var dateView: TextView
    private lateinit var wifiIconView: ImageView

    private lateinit var focusStatusLabel: TextView
    private lateinit var focusPkgLabel: TextView
    private lateinit var focusTitleView: TextView
    private lateinit var focusMetaView: TextView
    private lateinit var countLabel: TextView

    private lateinit var tabDefault: TextView
    private lateinit var tabRecent: TextView
    private lateinit var tabAz: TextView

    private lateinit var gridContainer: LinearLayout
    private lateinit var scrollView: ScrollView

    private var currentSort = SORT_DEFAULT
    private var allApps: List<AppEntry> = emptyList()
    private var focusedEntry: AppEntry? = null

    private val clockTicker = object : Runnable {
        override fun run() {
            updateClockAndNetwork()
            handler.postDelayed(this, 15_000L)
        }
    }

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            reloadApps()
        }
    }

    private val langReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            AexLang.refresh()
            updateClockAndNetwork()
            reloadApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = AppRepository(this)
        setContentView(buildRoot())
        registerReceiver(pkgReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        })
        registerReceiver(langReceiver, IntentFilter(AexLang.ACTION_LANG_CHANGED))
        updateClockAndNetwork()
        reloadApps()
    }

    override fun onResume() {
        super.onResume()
        AexLang.refresh()
        updateClockAndNetwork()
        reloadApps()
        handler.removeCallbacks(clockTicker)
        handler.postDelayed(clockTicker, 15_000L)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockTicker)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(pkgReceiver) } catch (_: Throwable) {}
        try { unregisterReceiver(langReceiver) } catch (_: Throwable) {}
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            focusedEntry?.let { openAppInfo(it.packageName) }
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(
            AexDeckBackdropView(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        val padX = AexTheme.dp(this, 32f)
        val padTop = AexTheme.dp(this, 24f)
        val padBottom = AexTheme.dp(this, 20f)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(padX, padTop, padX, padBottom)
        }

        // 1. Contextual Topbar
        content.addView(buildTopbar(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // 2. Focused App Header + Sort Tabs
        content.addView(buildHeaderAndTabs(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AllAppsActivity, 14f)
            bottomMargin = AexTheme.dp(this@AllAppsActivity, 14f)
        })

        // 3. Scrollable 4-column Grid
        scrollView = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = false
            clipChildren = false
            clipToPadding = false
        }
        gridContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            val pad = AexTheme.dp(this@AllAppsActivity, 4f)
            setPadding(pad, pad, pad, AexTheme.dp(this@AllAppsActivity, 12f))
        }
        scrollView.addView(gridContainer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        content.addView(scrollView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // 4. Footer D-Pad Hint
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val leftHint = TextView(this).apply {
            text = AexLang.t(
                "Use D-Pad arrows to select an app • OK to open",
                "Gunakan tombol arah D-Pad untuk memilih aplikasi • OK untuk membuka"
            )
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        val rightHint = TextView(this).apply {
            text = AexLang.t("Hold OK for Pin / App Info", "Tahan OK untuk opsi Pin / Info Aplikasi")
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        footer.addView(leftHint)
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(rightHint)
        content.addView(footer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AllAppsActivity, 8f)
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
            AexLang.t("Back to Home", "Kembali ke Beranda")
        ) { finish() }
        bar.addView(backBtn)

        val brand = AexTheme.createBrandLogo(this, AexLang.t("All Apps", "Semua Aplikasi"))
        bar.addView(brand, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AllAppsActivity, 12f)
        })
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        val clockBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        clockView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.MONOSPACE
            includeFontPadding = false
        }
        dateView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        clockBox.addView(clockView)
        clockBox.addView(dateView)
        bar.addView(clockBox)

        val wifiWrap = FrameLayout(this)
        wifiIconView = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        val sz = AexTheme.dp(this, 24f)
        wifiWrap.addView(wifiIconView, FrameLayout.LayoutParams(sz, sz, Gravity.CENTER))
        bar.addView(wifiWrap, LinearLayout.LayoutParams(AexTheme.dp(this, 36f), AexTheme.dp(this, 36f)).apply {
            marginStart = AexTheme.dp(this@AllAppsActivity, 16f)
        })
        return bar
    }

    private fun buildHeaderAndTabs(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }

        // Left: Focused app metadata
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val statusLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusLine.addView(AexTheme.statusDot(this, AexTheme.PRIMARY))
        focusStatusLabel = TextView(this).apply {
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val sep = TextView(this).apply {
            text = "•"
            setTextColor(AexTheme.ON_SURFACE_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        focusPkgLabel = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        statusLine.addView(focusStatusLabel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AllAppsActivity, 7f)
        })
        statusLine.addView(sep, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AllAppsActivity, 8f)
            marginEnd = AexTheme.dp(this@AllAppsActivity, 8f)
        })
        statusLine.addView(focusPkgLabel)
        left.addView(statusLine)

        focusTitleView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }
        left.addView(focusTitleView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AllAppsActivity, 4f)
        })

        focusMetaView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        left.addView(focusMetaView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AllAppsActivity, 3f)
        })

        row.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        // Right: App counter + Sort tabs
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        countLabel = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        right.addView(countLabel)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tabDefault = buildSortTab(AexLang.t("All", "Semua"), SORT_DEFAULT)
        tabRecent = buildSortTab(AexLang.t("Recently Opened", "Terakhir Dibuka"), SORT_RECENT)
        tabAz = buildSortTab(AexLang.t("A–Z", "Urutan A–Z"), SORT_AZ)

        val tabGap = AexTheme.dp(this, 8f)
        tabs.addView(tabDefault)
        tabs.addView(tabRecent, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = tabGap })
        tabs.addView(tabAz, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = tabGap })

        val apkBtn = TextView(this).apply {
            text = AexLang.t("+ Install APK", "+ Pasang APK")
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            val px = AexTheme.dp(this@AllAppsActivity, 14f)
            val py = AexTheme.dp(this@AllAppsActivity, 7f)
            setPadding(px, py, px, py)
            isFocusable = true
            isClickable = true
            background = AexTheme.focusableRowBg(this@AllAppsActivity)
            setOnClickListener {
                startActivity(Intent(this@AllAppsActivity, ApkInstallerActivity::class.java))
            }
        }
        tabs.addView(apkBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = tabGap })

        right.addView(tabs, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@AllAppsActivity, 8f)
        })
        row.addView(right, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@AllAppsActivity, 16f)
        })
        return row
    }

    private fun buildSortTab(label: String, mode: Int): TextView {
        val px = AexTheme.dp(this, 14f)
        val py = AexTheme.dp(this, 7f)
        return TextView(this).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(px, py, px, py)
            isFocusable = true
            isClickable = true
            setOnClickListener {
                if (currentSort != mode) {
                    currentSort = mode
                    refreshTabVisuals()
                    renderGrid(keepFocusOnTabs = true)
                }
            }
        }
    }

    private fun refreshTabVisuals() {
        val pairs = listOf(tabDefault to SORT_DEFAULT, tabRecent to SORT_RECENT, tabAz to SORT_AZ)
        for ((tab, mode) in pairs) {
            val active = currentSort == mode
            tab.background = AexTheme.tabButtonBg(this, active)
            tab.setTextColor(if (active) AexTheme.ON_SURFACE else AexTheme.ON_SURFACE_VARIANT)
        }
    }

    private fun updateClockAndNetwork() {
        clockView.text = AexLang.formatClock()
        dateView.text = AexLang.formatFullDate()
        val net = SystemStats.getNetwork(this)
        wifiIconView.setImageDrawable(
            if (net.isEthernet) AexIcons.ethernet(AexTheme.PRIMARY)
            else AexIcons.wifiBars(net.bars, net.online)
        )
    }

    private fun isFocusInsideGrid(): Boolean {
        var cur: android.view.ViewParent? = currentFocus?.parent
        while (cur != null) {
            if (cur === gridContainer) return true
            cur = cur.parent
        }
        return false
    }

    private fun reloadApps() {
        AexExecutors.submit(Runnable {
            val apps = repo.loadApps(includeHidden = false)
            handler.post {
                if (!isFinishing) {
                    val wasInGrid = isFocusInsideGrid()
                    allApps = apps
                    countLabel.text = AexLang.t(
                        "${apps.size} apps installed • 100% local",
                        "${apps.size} aplikasi terinstal • 100% lokal"
                    )
                    tabDefault.text = AexLang.t("All (${apps.size})", "Semua (${apps.size})")
                    refreshTabVisuals()
                    renderGrid(keepFocusOnTabs = !wasInGrid && currentFocus != null)
                }
            }
        })
    }

    private fun renderGrid(keepFocusOnTabs: Boolean) {
        val prevPkg = focusedEntry?.packageName
        gridContainer.removeAllViews()

        val sorted = when (currentSort) {
            SORT_RECENT -> allApps.sortedWith(Comparator { a, b ->
                val cmp = b.lastOpenedTime.compareTo(a.lastOpenedTime)
                if (cmp != 0) cmp else a.label.compareTo(b.label, ignoreCase = true)
            })
            SORT_AZ -> allApps.sortedBy { it.label.lowercase() }
            else -> allApps // pinned first, then A-Z
        }

        if (sorted.isEmpty()) {
            focusStatusLabel.text = "AEX TV"
            focusPkgLabel.text = ""
            focusTitleView.text = AexLang.t("No Apps", "Tidak Ada Aplikasi")
            focusMetaView.text = ""
            tabDefault.post { tabDefault.requestFocus() }
            return
        }

        val dm = DisplayMetrics()
        windowManager.defaultDisplay.getMetrics(dm)
        val gap = AexTheme.dp(this, 16f)
        val availW = dm.widthPixels - AexTheme.dp(this, 72f)
        val cardW = Math.max(AexTheme.dp(this, 140f), (availW - gap * (COLUMNS - 1)) / COLUMNS)
        val cardH = Math.round(cardW * 9f / 16f)

        var firstCard: View? = null
        var restoreCard: View? = null
        var i = 0
        while (i < sorted.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
                clipToPadding = false
            }
            for (c in 0 until COLUMNS) {
                val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (c > 0) marginStart = gap
                }
                val idx = i + c
                if (idx < sorted.size) {
                    val entry = sorted[idx]
                    val card = TvAppCardView(this, entry, cardH, showPinnedTag = true) { focused ->
                        updateFocusHeader(focused)
                    }
                    card.setOnClickListener {
                        if (!repo.launchApp(entry)) {
                            Toast.makeText(this, AexLang.t("Cannot launch app", "Gagal membuka aplikasi"), Toast.LENGTH_SHORT).show()
                        }
                    }
                    card.setOnLongClickListener {
                        openAppInfo(entry.packageName)
                        true
                    }
                    if (firstCard == null) firstCard = card
                    if (prevPkg != null && entry.packageName == prevPkg) restoreCard = card
                    row.addView(card, lp)
                } else {
                    row.addView(View(this).apply { isFocusable = false }, lp)
                }
            }
            gridContainer.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                if (i > 0) topMargin = AexTheme.dp(this@AllAppsActivity, 14f)
            })
            i += COLUMNS
        }

        val target = restoreCard ?: firstCard
        val entryToShow = (target as? TvAppCardView)?.entry ?: sorted.first()
        updateFocusHeader(entryToShow)
        if (!keepFocusOnTabs) {
            target?.post { target.requestFocus() }
        }
    }

    private fun updateFocusHeader(entry: AppEntry) {
        focusedEntry = entry
        focusStatusLabel.text = if (entry.isPinned) "PINNED" else AexLang.t("ALL APPS", "SEMUA APLIKASI")
        focusPkgLabel.text = entry.packageName
        focusTitleView.text = entry.label
        val ver = if (entry.versionName.startsWith("v", true)) entry.versionName else "v${entry.versionName}"
        focusMetaView.text = "${entry.categoryLabel}  •  $ver  •  ${AexLang.formatLastOpened(entry.lastOpenedTime)}"
    }

    private fun openAppInfo(pkg: String) {
        startActivity(Intent(this, AppInfoActivity::class.java).apply {
            putExtra(AppInfoActivity.EXTRA_PACKAGE, pkg)
        })
    }
}
