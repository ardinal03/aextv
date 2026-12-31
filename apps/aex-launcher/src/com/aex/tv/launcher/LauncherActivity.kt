package com.aex.tv.launcher

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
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
 * Screen 1: Beranda — AEX TV OS (Google Stitch 10-foot TV Launcher).
 * - AEXDeck Blue-Obsidian + Signal Green architectural grid canvas
 * - Seamless Topbar: AEX TV logo | 24h mono clock + full date | 4-bar Wi-Fi | RAM | Settings | Power
 * - Contextual Hero Focus area updating live on D-pad navigation
 * - 4-column 16:9 Pinned Apps & All Apps rows with "Lihat Semua (N) ›" link
 */
class LauncherActivity : Activity() {
    companion object {
        private const val COLUMNS = 4
    }

    private lateinit var repo: AppRepository
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var clockView: TextView
    private lateinit var dateView: TextView
    private lateinit var wifiIconView: ImageView

    private lateinit var heroStatusDot: View
    private lateinit var heroStatusLabel: TextView
    private lateinit var heroPkgLabel: TextView
    private lateinit var heroTitleView: TextView
    private lateinit var heroMetaView: TextView
    private lateinit var heroHintView: TextView

    private lateinit var rowsContainer: LinearLayout
    private lateinit var scrollView: ScrollView

    private var firstCard: View? = null
    private var focusedEntry: AppEntry? = null
    private var hasInitialFocus = false
    private var isReloading = false
    private var allAppsCache: List<AppEntry> = emptyList()
    private var lastRenderSignature: String = ""
    private var activePowerDialog: android.app.Dialog? = null

    @Volatile
    private var remoteMapEnabled = true
    @Volatile
    private var remoteKeyMap: Map<Int, String> = emptyMap()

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

    private val netReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateClockAndNetwork()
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
        registerReceivers()
        updateClockAndNetwork()
        reloadApps()

        // Optional Auto-Launch at Boot configured from Info Aplikasi
        val autoBootPkg = repo.consumeAutoBootPackageIfReady()
        if (autoBootPkg != null) {
            handler.postDelayed({ repo.launchPackage(autoBootPkg) }, 450L)
        }
    }

    override fun onResume() {
        super.onResume()
        AexLang.refresh()
        updateClockAndNetwork()
        refreshRemoteMapAsync()
        reloadApps(force = false)
        handler.removeCallbacks(clockTicker)
        handler.postDelayed(clockTicker, 15_000L)
        maybeRunAutoTrim()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockTicker)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        try { activePowerDialog?.dismiss() } catch (_: Throwable) {}
        activePowerDialog = null
        try { unregisterReceiver(pkgReceiver) } catch (_: Throwable) {}
        try { unregisterReceiver(netReceiver) } catch (_: Throwable) {}
        try { unregisterReceiver(langReceiver) } catch (_: Throwable) {}
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            BannerManager.trimMemory()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        firstCard?.let {
            it.requestFocus()
            scrollView.smoothScrollTo(0, 0)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            val target = focusedEntry ?: allAppsCache.firstOrNull()
            if (target != null) {
                openAppInfo(target.packageName)
            } else {
                activePowerDialog = PowerMenuDialog.show(this)
            }
            return true
        }
        if (handleMappedRemoteKey(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun refreshRemoteMapAsync() {
        AexExecutors.submit(Runnable {
            val conf = java.io.File("/data/misc/aexsu/remote_map.conf")
            if (!conf.exists()) {
                remoteKeyMap = emptyMap()
                return@Runnable
            }
            try {
                var en = true
                val parsed = HashMap<Int, String>()
                conf.forEachLine { line ->
                    val parts = line.trim().split("=", limit = 2)
                    if (parts.size == 2) {
                        if (parts[0] == "enabled") en = parts[1] != "0"
                        else parts[0].toIntOrNull()?.let { kc -> parsed[kc] = parts[1] }
                    }
                }
                remoteMapEnabled = en
                remoteKeyMap = parsed
            } catch (_: Throwable) {}
        })
    }

    /** Executes cached remote button shortcuts without disk I/O on key events. */
    private fun handleMappedRemoteKey(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE -> return false
        }
        if (!remoteMapEnabled) return false
        val act = remoteKeyMap[keyCode] ?: return false
        if (act.isEmpty() || act == "none") return false
        when (act) {
            "ram_monitor" -> startActivity(Intent(this, RamMonitorActivity::class.java))
            "clean_ram" -> {
                SystemStats.runSuAsync("sync; echo 3 > /proc/sys/vm/drop_caches")
                Toast.makeText(this, AexLang.t("RAM trimmed", "RAM dibersihkan"), Toast.LENGTH_SHORT).show()
            }
            "all_apps" -> startActivity(Intent(this, AllAppsActivity::class.java))
            "apk_installer" -> startActivity(Intent(this, ApkInstallerActivity::class.java))
            "settings" -> repo.openStbSettings()
            "power_menu" -> activePowerDialog = PowerMenuDialog.show(this)
            else -> if (act.startsWith("pkg:")) {
                repo.launchPackage(act.removePrefix("pkg:"))
            } else return false
        }
        return true
    }

    private fun registerReceivers() {
        val pf = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        registerReceiver(pkgReceiver, pf)

        @Suppress("DEPRECATION")
        val nf = IntentFilter().apply {
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
        }
        registerReceiver(netReceiver, nf)

        registerReceiver(langReceiver, IntentFilter(AexLang.ACTION_LANG_CHANGED))
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(
            AexDeckBackdropView(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        val pagePadX = AexTheme.dp(this, 32f)
        val pagePadTop = AexTheme.dp(this, 24f)
        val pagePadBottom = AexTheme.dp(this, 22f)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(pagePadX, pagePadTop, pagePadX, pagePadBottom)
        }

        // 1. Seamless Topbar
        content.addView(buildTopbar(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // 2. Contextual Hero Focus Area (middle flexible breathing space)
        content.addView(buildHeroSection(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // 3. Bottom Scrollable Rows (Pinned Apps + All Apps)
        scrollView = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = false
            clipChildren = false
            clipToPadding = false
        }
        rowsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            val pad = AexTheme.dp(this@LauncherActivity, 8f)
            setPadding(pad, pad, pad, AexTheme.dp(this@LauncherActivity, 10f))
        }
        scrollView.addView(
            rowsContainer,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        content.addView(scrollView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildTopbar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }

        bar.addView(AexTheme.createBrandLogo(this))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        // Right cluster: Clock + Date | Wi-Fi | RAM | Settings | Power
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }

        val clockBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        clockView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = Typeface.MONOSPACE
            includeFontPadding = false
        }
        dateView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        clockBox.addView(clockView)
        clockBox.addView(dateView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@LauncherActivity, 2f)
        })
        right.addView(clockBox)

        // Wi-Fi 4-bar Signal Icon
        val wifiWrap = FrameLayout(this)
        wifiIconView = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        val wifiSz = AexTheme.dp(this, 24f)
        wifiWrap.addView(wifiIconView, FrameLayout.LayoutParams(wifiSz, wifiSz, Gravity.CENTER))
        right.addView(wifiWrap, LinearLayout.LayoutParams(AexTheme.dp(this, 36f), AexTheme.dp(this, 36f)).apply {
            marginStart = AexTheme.dp(this@LauncherActivity, 18f)
        })

        // Monitor RAM Button
        val ramBtn = AexTheme.createIconButton(
            this,
            AexIcons.memory(AexTheme.ON_SURFACE_VARIANT),
            AexIcons.memory(AexTheme.PRIMARY),
            AexLang.t("RAM Monitor", "Monitor RAM")
        ) {
            startActivity(Intent(this, RamMonitorActivity::class.java))
        }
        right.addView(ramBtn, (ramBtn.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = AexTheme.dp(this@LauncherActivity, 10f)
        })

        // Settings Button
        val settingsBtn = AexTheme.createIconButton(
            this,
            AexIcons.settings(AexTheme.ON_SURFACE_VARIANT),
            AexIcons.settings(AexTheme.PRIMARY),
            AexLang.t("Settings", "Pengaturan")
        ) {
            repo.openStbSettings()
        }
        right.addView(settingsBtn, (settingsBtn.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = AexTheme.dp(this@LauncherActivity, 8f)
        })

        // Power Menu Button
        val powerBtn = AexTheme.createIconButton(
            this,
            AexIcons.power(AexTheme.ON_SURFACE_VARIANT),
            AexIcons.power(AexTheme.PRIMARY),
            AexLang.t("Power Menu", "Menu Daya")
        ) {
            activePowerDialog = PowerMenuDialog.show(this)
        }
        right.addView(powerBtn, (powerBtn.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = AexTheme.dp(this@LauncherActivity, 8f)
        })

        bar.addView(right)
        return bar
    }

    private fun buildHeroSection(): View {
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            val pv = AexTheme.dp(this@LauncherActivity, 10f)
            setPadding(0, pv, 0, pv)
        }

        // Line 1: ● PINNED • com.package.name
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heroStatusDot = AexTheme.statusDot(this, AexTheme.PRIMARY)
        heroStatusLabel = TextView(this).apply {
            setTextColor(AexTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val sep = TextView(this).apply {
            text = "•"
            setTextColor(AexTheme.ON_SURFACE_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        heroPkgLabel = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.MONOSPACE
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        statusRow.addView(heroStatusDot)
        statusRow.addView(heroStatusLabel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@LauncherActivity, 7f)
        })
        statusRow.addView(sep, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = AexTheme.dp(this@LauncherActivity, 8f)
            marginEnd = AexTheme.dp(this@LauncherActivity, 8f)
        })
        statusRow.addView(heroPkgLabel)
        hero.addView(statusRow)

        // Line 2: Display LG App Title
        heroTitleView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 38f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = -0.02f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }
        hero.addView(heroTitleView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@LauncherActivity, 6f)
        })

        // Line 3: Category • vX.Y.Z • Last Opened
        heroMetaView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        hero.addView(heroMetaView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@LauncherActivity, 6f)
        })

        // Line 4: Subtle D-Pad Hint
        heroHintView = TextView(this).apply {
            setTextColor(AexTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            alpha = 0.72f
        }
        hero.addView(heroHintView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = AexTheme.dp(this@LauncherActivity, 5f)
        })

        return hero
    }

    private fun updateHero(entry: AppEntry?) {
        focusedEntry = entry
        if (entry == null) {
            heroStatusLabel.text = "AEX TV OS"
            heroPkgLabel.text = "com.aex.tv.launcher"
            heroTitleView.text = AexLang.t("No Apps Installed", "Belum Ada Aplikasi")
            heroMetaView.text = AexLang.t("Open Settings to manage your STB", "Buka Pengaturan untuk kelola STB")
            heroHintView.text = ""
            return
        }
        heroStatusLabel.text = if (entry.isPinned) "PINNED" else AexLang.t("ALL APPS", "SEMUA APLIKASI")
        heroPkgLabel.text = entry.packageName
        heroTitleView.text = entry.label
        val ver = if (entry.versionName.startsWith("v", true)) entry.versionName else "v${entry.versionName}"
        heroMetaView.text = "${entry.categoryLabel}  •  $ver  •  ${AexLang.formatLastOpened(entry.lastOpenedTime)}"
        heroHintView.text = AexLang.t(
            "OK open  •  Hold OK / MENU for App Info & Pin",
            "OK buka  •  Tahan OK / MENU untuk Info Aplikasi & Pin"
        )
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

    private fun reloadApps(force: Boolean = true) {
        if (isReloading) return
        isReloading = true
        val prevPkg = focusedEntry?.packageName

        AexExecutors.submit(Runnable {
            val apps = repo.loadApps(includeHidden = false)
            val sig = buildSignature(apps)
            handler.post {
                isReloading = false
                if (!isFinishing) {
                    allAppsCache = apps
                    if (force || sig != lastRenderSignature) {
                        lastRenderSignature = sig
                        renderAppRows(apps, prevPkg)
                    } else {
                        val updatedFocused = apps.firstOrNull { it.packageName == prevPkg } ?: apps.firstOrNull()
                        updateHero(updatedFocused)
                    }
                }
            }
        })
    }

    private fun buildSignature(apps: List<AppEntry>): String =
        (if (AexLang.isIndonesian()) "id|" else "en|") +
            apps.joinToString(";") { "${it.packageName}:${it.versionCode}:${it.isPinned}:${it.lastOpenedTime}" }

    private fun isFocusInsideRows(): Boolean {
        var cur: android.view.ViewParent? = currentFocus?.parent
        while (cur != null) {
            if (cur === rowsContainer) return true
            cur = cur.parent
        }
        return false
    }

    private fun renderAppRows(apps: List<AppEntry>, restorePkg: String?) {
        val wasInRows = isFocusInsideRows()
        rowsContainer.removeAllViews()
        firstCard = null

        if (apps.isEmpty()) {
            updateHero(null)
            return
        }

        val dm = DisplayMetrics()
        windowManager.defaultDisplay.getMetrics(dm)
        val gap = AexTheme.dp(this, 16f)
        val availW = dm.widthPixels - AexTheme.dp(this, 72f)
        val cardW = Math.max(AexTheme.dp(this, 140f), (availW - gap * (COLUMNS - 1)) / COLUMNS)
        val cardH = Math.round(cardW * 9f / 16f) // Strict 16:9 aspect-video per Stitch

        val pinned = apps.filter { it.isPinned }
        var restoreView: View? = null

        // Section 1: Pinned Apps (if any pinned exist)
        if (pinned.isNotEmpty()) {
            rowsContainer.addView(buildSectionHeader(AexLang.t("Pinned Apps", "Aplikasi Tersemat"), null, null))
            val rowView = buildCardRow(pinned.take(COLUMNS), cardH, gap, restorePkg) { v ->
                if (restoreView == null) restoreView = v
            }
            rowsContainer.addView(rowView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = AexTheme.dp(this@LauncherActivity, 10f)
                bottomMargin = AexTheme.dp(this@LauncherActivity, 20f)
            })
        }

        // Section 2: All Apps + "Lihat Semua (N) ›"
        val seeAllLabel = AexLang.t("View All (${apps.size})", "Lihat Semua (${apps.size})")
        rowsContainer.addView(buildSectionHeader(AexLang.t("All Apps", "Semua Aplikasi"), seeAllLabel) {
            startActivity(Intent(this, AllAppsActivity::class.java))
        })

        // Show up to 1 row if Pinned row is visible (fits cleanly on 16:9 TV without scrolling), or up to 2 rows if no Pinned row
        val maxHomeApps = if (pinned.isNotEmpty()) COLUMNS else COLUMNS * 2
        val slice = apps.take(maxHomeApps)
        var idx = 0
        while (idx < slice.size) {
            val end = Math.min(idx + COLUMNS, slice.size)
            val rowView = buildCardRow(slice.subList(idx, end), cardH, gap, restorePkg) { v ->
                if (restoreView == null) restoreView = v
            }
            rowsContainer.addView(rowView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = AexTheme.dp(this@LauncherActivity, 10f)
                if (end < slice.size) bottomMargin = AexTheme.dp(this@LauncherActivity, 12f)
            })
            idx += COLUMNS
        }

        val targetFocus = restoreView ?: firstCard
        val heroEntry = (targetFocus as? TvAppCardView)?.entry ?: apps.first()
        updateHero(heroEntry)

        targetFocus?.post {
            if (!hasInitialFocus || wasInRows || currentFocus == null) {
                hasInitialFocus = true
                targetFocus.requestFocus()
            }
        }
    }

    private fun buildSectionHeader(title: String, actionLabel: String?, onAction: (() -> Unit)?): View {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tv = TextView(this).apply {
            text = title
            setTextColor(AexTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        header.addView(tv)
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        if (actionLabel != null && onAction != null) {
            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isFocusable = true
                isClickable = true
                val px = AexTheme.dp(this@LauncherActivity, 10f)
                val py = AexTheme.dp(this@LauncherActivity, 4f)
                setPadding(px, py, px, py)
                background = AexTheme.panelDrawable(this@LauncherActivity, 0x00000000, 0x00000000, 4f, 0f)
            }
            val lbl = TextView(this).apply {
                text = actionLabel
                setTextColor(AexTheme.ON_SURFACE_VARIANT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val chev = ImageView(this).apply {
                setImageDrawable(AexIcons.chevronRight(AexTheme.ON_SURFACE_VARIANT))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val chevSz = AexTheme.dp(this, 16f)
            btn.addView(lbl)
            btn.addView(chev, LinearLayout.LayoutParams(chevSz, chevSz).apply {
                marginStart = AexTheme.dp(this@LauncherActivity, 4f)
            })
            btn.setOnFocusChangeListener { v, hasFocus ->
                lbl.setTextColor(if (hasFocus) AexTheme.PRIMARY else AexTheme.ON_SURFACE_VARIANT)
                chev.setImageDrawable(AexIcons.chevronRight(if (hasFocus) AexTheme.PRIMARY else AexTheme.ON_SURFACE_VARIANT))
                v.background = if (hasFocus) {
                    AexTheme.panelDrawable(this, AexTheme.PRIMARY_TINT_15, AexTheme.PRIMARY, 4f, 1.5f)
                } else {
                    AexTheme.panelDrawable(this, 0x00000000, 0x00000000, 4f, 0f)
                }
            }
            btn.setOnClickListener { onAction() }
            header.addView(btn)
        }
        return header
    }

    private fun buildCardRow(
        items: List<AppEntry>,
        cardH: Int,
        gap: Int,
        restorePkg: String?,
        onRestoreMatch: (View) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            clipToPadding = false
        }
        for (c in 0 until COLUMNS) {
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (c > 0) marginStart = gap
            }
            if (c < items.size) {
                val entry = items[c]
                val card = TvAppCardView(this, entry, cardH, showPinnedTag = false) { focused ->
                    updateHero(focused)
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
                if (restorePkg != null && entry.packageName == restorePkg) onRestoreMatch(card)
                row.addView(card, lp)
            } else {
                val spacer = View(this).apply { isFocusable = false }
                row.addView(spacer, lp)
            }
        }
        return row
    }

    private fun openAppInfo(pkg: String) {
        startActivity(Intent(this, AppInfoActivity::class.java).apply {
            putExtra(AppInfoActivity.EXTRA_PACKAGE, pkg)
        })
    }

    private fun maybeRunAutoTrim() {
        if (!repo.isAutoTrimEnabled()) return
        AexExecutors.submit(Runnable {
            val snap = SystemStats.readRamSnapshot(this)
            if (snap.availMb < 220) {
                SystemStats.runSuExitCode("sync; echo 3 > /proc/sys/vm/drop_caches")
            }
        })
    }
}
