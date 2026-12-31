package com.aex.tv.settings

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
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

/**
 * AEX Settings v3.0 — Google Stitch "Pengaturan — AEX TV OS" (Pure Kotlin).
 * - AEXDeck WebP backdrop + contextual "<- AEX TV / Pengaturan" topbar
 * - 5 Left-Rail Category Cards with live subtitles + deterministic D-Pad routing
 * - Focus Parking View & runFocusSafeSlotUpdate prevent focus teleport during async refreshes
 */
class SettingsActivity : Activity() {
    companion object {
        private const val TAB_NETWORK = 0
        private const val TAB_DISPLAY = 1
        private const val TAB_APPS = 2
        private const val TAB_SYSTEM = 3
        private const val TAB_REMOTE = 4
        private const val TAB_ABOUT = 5
    }

    private val handler = Handler(Looper.getMainLooper())
    private var activeTab = TAB_NETWORK
    private var isRendering = false

    private lateinit var rootFrame: FrameLayout
    private lateinit var focusParkingView: View
    private lateinit var sidebarContainer: LinearLayout
    private lateinit var contentContainer: LinearLayout
    private lateinit var contentScroll: ScrollView
    private var clockTv: TextView? = null
    private var dateTv: TextView? = null
    private var topbarWifiIv: ImageView? = null
    private var topbarBackBtn: View? = null
    private val tabViews = ArrayList<LinearLayout>()

    private lateinit var networkSection: NetworkSection
    private lateinit var displaySection: DisplaySection
    private lateinit var appsSection: AppsSection
    private lateinit var systemSection: SystemSection
    private lateinit var aboutSection: AboutSection

    private val clockTicker = object : Runnable {
        override fun run() {
            clockTv?.text = AexStrings.formatClock()
            dateTv?.text = AexStrings.formatFullDate()
            handler.postDelayed(this, 15_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AexStrings.refresh()

        networkSection = NetworkSection(this, { refreshCurrentTab(preserveFocus = true) }, object : NetworkSection.Host {
            override fun isTabActive(): Boolean = activeTab == TAB_NETWORK
            override fun runFocusSafeSlotUpdate(updater: () -> Unit) = this@SettingsActivity.runFocusSafeSlotUpdate(updater)
        })
        displaySection = DisplaySection(this) { refreshCurrentTab(preserveFocus = true) }
        appsSection = AppsSection(this, { refreshCurrentTab(preserveFocus = true) }, object : NetworkSection.Host {
            override fun isTabActive(): Boolean = activeTab == TAB_APPS
            override fun runFocusSafeSlotUpdate(updater: () -> Unit) = this@SettingsActivity.runFocusSafeSlotUpdate(updater)
        })
        systemSection = SystemSection(this, { refreshCurrentTab(preserveFocus = true) }, { rebuildForLanguageChange() })
        aboutSection = AboutSection(this) { refreshCurrentTab(preserveFocus = true) }

        buildUi()
        networkSection.startListening()
    }

    override fun onResume() {
        super.onResume()
        AexStrings.refresh()
        networkSection.startListening()
        refreshSidebarSubtitles()
        handler.removeCallbacks(clockTicker)
        handler.postDelayed(clockTicker, 15_000L)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockTicker)
        networkSection.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        networkSection.stopListening()
    }

    /** Deterministic 10-foot D-pad router between Left Category Rail and Right Content Pane. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val focused = currentFocus
            if (focused != null) {
                if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && focused === topbarBackBtn) {
                    tabViews.getOrNull(activeTab)?.requestFocus()
                    return true
                }
                val inSidebar = isDescendantOf(focused, sidebarContainer)
                val inContent = isDescendantOf(focused, contentContainer)
                if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && inSidebar) {
                    val first = findFirstFocusable(contentContainer)
                    if (first != null) {
                        first.requestFocus()
                        return true
                    }
                } else if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT && inContent) {
                    tabViews.getOrNull(activeTab)?.requestFocus()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun parkFocus() {
        focusParkingView.isFocusable = true
        focusParkingView.requestFocus()
    }

    private fun unparkFocus() {
        focusParkingView.isFocusable = false
    }

    private fun buildUi() {
        rootFrame = FrameLayout(this)
        rootFrame.addView(AexDeckBackdropView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Focus Parking View prevents Android from randomly jumping focus when tearing down dynamic rows.
        // Disabled at rest so D-Pad navigation can never trap on this 1x1 invisible view.
        focusParkingView = View(this).apply {
            isFocusable = false
            isFocusableInTouchMode = false
        }
        rootFrame.addView(focusParkingView, FrameLayout.LayoutParams(1, 1))

        val padX = SettingsTheme.dp(this, 32f)
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, SettingsTheme.dp(this@SettingsActivity, 22f), padX, SettingsTheme.dp(this@SettingsActivity, 18f))
        }

        main.addView(SettingsTheme.createBrandTopbar(
            this,
            AexStrings.t("Settings", "Pengaturan"),
            onBack = { finish() },
            wifiIconOut = { topbarWifiIv = it },
            clockOut = { c, d -> clockTv = c; dateTv = d },
            backBtnOut = { topbarBackBtn = it }
        ))

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }

        // Left Category Rail (285dp)
        val sidebarScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = false
        }
        sidebarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        sidebarScroll.addView(sidebarContainer)
        body.addView(sidebarScroll, LinearLayout.LayoutParams(SettingsTheme.dp(this, 285f), ViewGroup.LayoutParams.MATCH_PARENT))

        // Right Content Pane
        contentScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = false
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = SettingsTheme.dp(this@SettingsActivity, 4f)
            setPadding(p, 0, p, SettingsTheme.dp(this@SettingsActivity, 24f))
        }
        contentScroll.addView(contentContainer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        body.addView(contentScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
            marginStart = SettingsTheme.dp(this@SettingsActivity, 26f)
        })

        main.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = SettingsTheme.dp(this@SettingsActivity, 18f)
        })

        rootFrame.addView(main, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(rootFrame)

        populateSidebar()
        renderActiveTab(focusContent = false)
        tabViews.getOrNull(activeTab)?.post { tabViews[activeTab].requestFocus() }
    }

    private fun populateSidebar() {
        sidebarContainer.removeAllViews()
        tabViews.clear()

        val defs = listOf(
            Triple(TAB_NETWORK, AexStrings.t("Network & Internet", "Jaringan & Internet"), networkSection.getSidebarSummary()),
            Triple(TAB_DISPLAY, AexStrings.t("Display & Sound", "Tampilan & Suara"), displaySection.getSidebarSummary()),
            Triple(TAB_APPS, AexStrings.t("Apps & Cache", "Aplikasi & Cache"), AexStrings.t("Installed TV apps & APK", "Aplikasi TV & APK Lokal")),
            Triple(TAB_SYSTEM, AexStrings.t("Device & System", "Preferensi & Sistem"), AexStrings.t("Language, Time, ADB, Root", "Bahasa, Waktu, ADB, Root")),
            Triple(TAB_REMOTE, AexStrings.t("Remote & Accessories", "Remote & Aksesori"), AexStrings.t("B860H IR • Button Mapping", "Remote B860H • Pintasan")),
            Triple(TAB_ABOUT, AexStrings.t("About & OTA Update", "Tentang & Update OTA"), "AEX TV OS 1.2 • B860H v1.1")
        )

        val gap = SettingsTheme.dp(this, 8f)
        for ((idx, title, sub) in defs) {
            val item = buildSidebarCard(idx, title, sub)
            tabViews.add(item)
            sidebarContainer.addView(item, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                if (idx > 0) topMargin = gap
            })
        }
        updateSidebarStyles()
    }

    private fun buildSidebarCard(tabIdx: Int, title: String, subtitle: String): LinearLayout {
        val px = SettingsTheme.dp(this, 14f)
        val py = SettingsTheme.dp(this, 12f)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setPadding(px, py, px, py)
        }
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            tag = "icon"
        }
        val sz = SettingsTheme.dp(this, 21f)
        row.addView(iv, LinearLayout.LayoutParams(sz, sz))

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        col.addView(TextView(this).apply {
            text = subtitle
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            tag = "sub"
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@SettingsActivity, 2f)
        })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = SettingsTheme.dp(this@SettingsActivity, 12f)
        })

        row.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && activeTab != tabIdx && !isRendering) {
                activeTab = tabIdx
                renderActiveTab(focusContent = false)
            }
            updateSidebarStyles()
        }
        row.setOnClickListener {
            if (activeTab != tabIdx) {
                activeTab = tabIdx
                renderActiveTab(focusContent = true)
                updateSidebarStyles()
            } else {
                findFirstFocusable(contentContainer)?.requestFocus()
            }
        }
        return row
    }

    private fun iconForTab(tabIdx: Int, color: Int): Drawable = when (tabIdx) {
        TAB_NETWORK -> SettingsIcons.wifiBars(4, true, color)
        TAB_DISPLAY -> SettingsIcons.tv(color)
        TAB_APPS -> SettingsIcons.apps(color)
        TAB_SYSTEM -> SettingsIcons.tune(color)
        TAB_REMOTE -> SettingsIcons.remote(color)
        else -> SettingsIcons.info(color)
    }

    private fun updateSidebarStyles() {
        for (i in tabViews.indices) {
            val v = tabViews[i]
            val active = i == activeTab
            val focused = v.hasFocus()
            v.background = SettingsTheme.sidebarItemBg(this, active, focused)
            val iv = v.findViewWithTag<ImageView>("icon")
            iv?.setImageDrawable(iconForTab(i, if (active || focused) SettingsTheme.PRIMARY else SettingsTheme.ON_SURFACE_VARIANT))
        }
    }

    private fun refreshSidebarSubtitles() {
        tabViews.getOrNull(TAB_NETWORK)?.findViewWithTag<TextView>("sub")?.text = networkSection.getSidebarSummary()
        tabViews.getOrNull(TAB_DISPLAY)?.findViewWithTag<TextView>("sub")?.text = displaySection.getSidebarSummary()
        SettingsTheme.updateTopbarNetworkIcon(this, topbarWifiIv)
    }

    private fun renderActiveTab(focusContent: Boolean) {
        isRendering = true
        val wasInContent = currentFocus?.let { isDescendantOf(it, contentContainer) } == true
        if (wasInContent) parkFocus()

        contentContainer.removeAllViews()
        contentScroll.scrollTo(0, 0)
        when (activeTab) {
            TAB_NETWORK -> networkSection.render(contentContainer)
            TAB_DISPLAY -> displaySection.render(contentContainer)
            TAB_APPS -> appsSection.render(contentContainer)
            TAB_SYSTEM -> systemSection.render(contentContainer)
            TAB_REMOTE -> renderRemoteTab(contentContainer)
            TAB_ABOUT -> aboutSection.render(contentContainer)
        }
        isRendering = false
        updateSidebarStyles()
        refreshSidebarSubtitles()

        if (focusContent || wasInContent) {
            val target = findFirstFocusable(contentContainer)
            if (target != null) {
                target.post {
                    target.requestFocus()
                    unparkFocus()
                }
            } else {
                unparkFocus()
            }
        } else {
            unparkFocus()
        }
    }

    private fun renderRemoteTab(container: LinearLayout) {
        container.addView(SettingsTheme.sectionTitle(this, AexStrings.t("Remote & Accessories", "Remote & Aksesori")))
        container.addView(SettingsTheme.sectionSubtitle(this, AexStrings.t(
            "IR remote controller status, live keycode tester, and custom button shortcuts.",
            "Status remote IR bawaan, uji tombol langsung, dan pintasan tombol kustom."
        )))

        val infoCard = SettingsTheme.cardBox(this)
        infoCard.addView(SettingsTheme.kvRow(this, AexStrings.t("Controller", "Perangkat Remote"), "Remote ZXV10 B860H", SettingsTheme.PRIMARY))
        infoCard.addView(SettingsTheme.kvRow(this, AexStrings.t("Protocol", "Protokol"), "IR NEC + USB/BT HID"))
        infoCard.addView(SettingsTheme.kvRow(this, AexStrings.t("Status", "Status"), AexStrings.t("Active", "Aktif"), SettingsTheme.PRIMARY))
        container.addView(infoCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = SettingsTheme.dp(this@SettingsActivity, 14f)
        })

        container.addView(SettingsTheme.actionRow(
            ctx = this,
            title = AexStrings.t("Remote Button Mapping", "Pemetaan Tombol Remote"),
            subtitle = AexStrings.t("Configure TV, Red/Green/Blue/Yellow quick shortcuts & test live keycodes", "Atur pintasan tombol TV, F1–F4, dan uji keycode remote langsung"),
            showChevron = true,
            leadingIcon = SettingsIcons.remote(SettingsTheme.PRIMARY)
        ) {
            startActivity(android.content.Intent(this, RemoteMappingActivity::class.java))
        })
    }

    private fun refreshCurrentTab(preserveFocus: Boolean) {
        if (isRendering || isFinishing) return
        val wasInContent = currentFocus?.let { isDescendantOf(it, contentContainer) } == true
        val focusedIdx = if (wasInContent) indexOfFocusable(contentContainer, currentFocus) else -1
        renderActiveTab(focusContent = false)
        if (preserveFocus && wasInContent) {
            val target = focusableAt(contentContainer, focusedIdx) ?: findFirstFocusable(contentContainer)
            target?.post { target.requestFocus() }
        }
    }

    private fun runFocusSafeSlotUpdate(updater: () -> Unit) {
        if (isRendering || isFinishing) return
        val wasInContent = currentFocus?.let { isDescendantOf(it, contentContainer) } == true
        val focusedIdx = if (wasInContent) indexOfFocusable(contentContainer, currentFocus) else -1
        if (wasInContent) parkFocus()
        updater()
        if (wasInContent) {
            val target = focusableAt(contentContainer, focusedIdx) ?: findFirstFocusable(contentContainer)
            if (target != null) {
                target.post {
                    target.requestFocus()
                    unparkFocus()
                }
            } else {
                unparkFocus()
            }
        } else {
            unparkFocus()
        }
    }

    private fun rebuildForLanguageChange() {
        val keepTab = activeTab
        buildUi()
        activeTab = keepTab
        renderActiveTab(focusContent = true)
    }

    private fun isDescendantOf(child: View, ancestor: ViewGroup): Boolean {
        var p = child.parent
        while (p is View) {
            if (p === ancestor) return true
            p = p.parent
        }
        return false
    }

    private fun collectFocusables(root: View, out: MutableList<View>) {
        if (root.visibility != View.VISIBLE) return
        if (root.isFocusable) out.add(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) collectFocusables(root.getChildAt(i), out)
        }
    }

    private fun findFirstFocusable(root: ViewGroup): View? {
        val list = ArrayList<View>()
        collectFocusables(root, list)
        return list.firstOrNull()
    }

    private fun indexOfFocusable(root: ViewGroup, target: View?): Int {
        if (target == null) return -1
        val list = ArrayList<View>()
        collectFocusables(root, list)
        return list.indexOf(target)
    }

    private fun focusableAt(root: ViewGroup, index: Int): View? {
        if (index < 0) return null
        val list = ArrayList<View>()
        collectFocusables(root, list)
        if (list.isEmpty()) return null
        return list[index.coerceIn(0, list.lastIndex)]
    }
}
