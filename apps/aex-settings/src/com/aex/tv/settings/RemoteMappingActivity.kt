package com.aex.tv.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.LinkedHashMap

/**
 * Screen 11: Pemetaan Tombol Remote — AEX TV OS (Google Stitch Remote Key Remapper).
 * - Left (5 cols): Detected Remote info, Live KeyCode Tester, Master Enable switch, Reset button
 * - Right (7 cols): Configurable shortcuts for TV / Red / Green / Blue / Yellow keys persisted to
 *   /data/misc/aexsu/remote_map.conf and executed live by AEX Launcher.
 */
class RemoteMappingActivity : Activity() {
    companion object {
        private const val CONF_PATH = "/data/misc/aexsu/remote_map.conf"
    }

    private data class RemoteSlot(val keyCode: Int, val codeLabel: String, val nameEn: String, val nameId: String, val defaultAction: String)

    private val slots = listOf(
        RemoteSlot(KeyEvent.KEYCODE_TV, "KEYCODE_TV", "TV / Live Button", "Tombol TV / Live", "all_apps"),
        RemoteSlot(KeyEvent.KEYCODE_PROG_RED, "KEYCODE_PROG_RED", "Red Button (F1)", "Tombol Merah (F1)", "ram_monitor"),
        RemoteSlot(KeyEvent.KEYCODE_PROG_GREEN, "KEYCODE_PROG_GREEN", "Green Button (F2)", "Tombol Hijau (F2)", "clean_ram"),
        RemoteSlot(KeyEvent.KEYCODE_PROG_BLUE, "KEYCODE_PROG_BLUE", "Blue Button (F3)", "Tombol Biru (F3)", "settings"),
        RemoteSlot(KeyEvent.KEYCODE_PROG_YELLOW, "KEYCODE_PROG_YELLOW", "Yellow Button (F4)", "Tombol Kuning (F4)", "apk_installer")
    )

    private var enabled = true
    private val mappings = LinkedHashMap<Int, String>()
    @Volatile
    private var installedAppOptions: List<Pair<String, String>> = emptyList()

    private lateinit var activeCountTv: TextView
    private lateinit var keyTesterTv: TextView
    private lateinit var enableSwitch: FrameLayout
    private lateinit var slotListBox: LinearLayout
    private lateinit var resetBtn: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadConfig()
        preloadInstalledApps()
        setContentView(buildRoot())
        renderSlots()
        updateSummary()
        resetBtn.post { resetBtn.requestFocus() }
    }

    private fun preloadInstalledApps() {
        RootShell.submitIo {
            val pm = packageManager
            val seen = HashSet<String>()
            val list = ArrayList<Pair<String, String>>()
            for (cat in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
                for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                    val pkg = ri.activityInfo?.packageName ?: continue
                    if (pkg == packageName || pkg == "com.aex.tv.launcher" || !seen.add(pkg)) continue
                    val lbl = ri.loadLabel(pm).toString().trim().ifEmpty { pkg }
                    list.add("pkg:$pkg" to "${AexStrings.t("Open", "Buka")} $lbl")
                }
            }
            installedAppOptions = list.sortedBy { it.second.lowercase() }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val name = KeyEvent.keyCodeToString(keyCode)
        keyTesterTv.text = "$name ($keyCode)"
        keyTesterTv.setTextColor(SettingsTheme.PRIMARY)
        return super.onKeyDown(keyCode, event)
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(AexDeckBackdropView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val padX = SettingsTheme.dp(this, 32f)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, SettingsTheme.dp(this@RemoteMappingActivity, 24f), padX, SettingsTheme.dp(this@RemoteMappingActivity, 18f))
        }

        content.addView(SettingsTheme.createBrandTopbar(
            this,
            AexStrings.t("Remote Button Mapping", "Pemetaan Tombol Remote"),
            onBack = { finish() }
        ))

        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        cols.addView(buildLeftPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f))
        cols.addView(buildRightPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 7f).apply {
            marginStart = SettingsTheme.dp(this@RemoteMappingActivity, 20f)
        })
        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = SettingsTheme.dp(this@RemoteMappingActivity, 16f)
        })

        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        footer.addView(TextView(this).apply {
            text = AexStrings.t("D-Pad Up/Down to select key • OK to change shortcut", "D-Pad Atas/Bawah untuk memilih tombol • OK untuk ubah pintasan")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(TextView(this).apply {
            text = AexStrings.t("Back to Settings", "Back kembali ke Pengaturan")
            setTextColor(SettingsTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        content.addView(footer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@RemoteMappingActivity, 10f)
        })

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildLeftPanel(): View {
        val card = SettingsTheme.cardBox(this)
        card.addView(TextView(this).apply {
            text = AexStrings.t("DETECTED REMOTE", "PERANGKAT TERDETEKSI")
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.10f
        })
        card.addView(TextView(this).apply {
            text = "Remote ZXV10 B860H"
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@RemoteMappingActivity, 4f)
        })
        card.addView(SettingsTheme.divider(this))

        card.addView(SettingsTheme.kvRow(this, AexStrings.t("Input Protocol", "Protokol Input"), "IR NEC + HID"))
        activeCountTv = TextView(this).apply {
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
        }
        val countRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val py = SettingsTheme.dp(this@RemoteMappingActivity, 5f)
            setPadding(0, py, 0, py)
        }
        countRow.addView(TextView(this).apply {
            text = AexStrings.t("Mapped Buttons", "Tombol Dipetakan")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        })
        countRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        countRow.addView(activeCountTv)
        card.addView(countRow)

        // Live Remote Keycode Tester Box
        val testerBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = SettingsTheme.dp(this@RemoteMappingActivity, 12f)
            setPadding(p, p, p, p)
            background = SettingsTheme.panelDrawable(this@RemoteMappingActivity, SettingsTheme.SURFACE_CONTAINER_LOW, SettingsTheme.OUTLINE_VARIANT, 6f, 1f)
        }
        testerBox.addView(TextView(this).apply {
            text = AexStrings.t("LIVE KEY TESTER (PRESS ANY REMOTE KEY)", "UJI TOMBOL LANGSUNG (TEKAN REMOTE)")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        keyTesterTv = TextView(this).apply {
            text = AexStrings.t("Waiting for key input...", "Menunggu input tombol...")
            setTextColor(SettingsTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
        }
        testerBox.addView(keyTesterTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@RemoteMappingActivity, 4f)
        })
        card.addView(testerBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@RemoteMappingActivity, 10f)
            bottomMargin = SettingsTheme.dp(this@RemoteMappingActivity, 12f)
        })

        // Master Enable Switch
        val enableRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true; isClickable = true
            val px = SettingsTheme.dp(this@RemoteMappingActivity, 12f)
            val py = SettingsTheme.dp(this@RemoteMappingActivity, 10f)
            setPadding(px, py, px, py)
            background = SettingsTheme.focusableRowBg(this@RemoteMappingActivity)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = AexStrings.t("Enable Button Shortcuts", "Aktifkan Pintasan Tombol")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        col.addView(TextView(this).apply {
            text = AexStrings.t("Trigger custom shortcuts from AEX Launcher", "Jalankan pintasan kustom di AEX Launcher")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        })
        enableRow.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = SettingsTheme.dp(this@RemoteMappingActivity, 10f)
        })
        enableSwitch = SettingsTheme.createSwitchView(this, enabled)
        enableRow.addView(enableSwitch)
        enableRow.setOnClickListener {
            enabled = !enabled
            SettingsTheme.updateSwitchView(this, enableSwitch, enabled)
            saveConfig()
        }
        card.addView(enableRow)

        resetBtn = TextView(this).apply {
            text = AexStrings.t("Restore Defaults", "Kembalikan ke Bawaan")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            val py = SettingsTheme.dp(this@RemoteMappingActivity, 10f)
            setPadding(SettingsTheme.dp(this@RemoteMappingActivity, 14f), py, SettingsTheme.dp(this@RemoteMappingActivity, 14f), py)
            isFocusable = true; isClickable = true
            background = SettingsTheme.focusableRowBg(this@RemoteMappingActivity)
            setOnClickListener {
                enabled = true
                SettingsTheme.updateSwitchView(this@RemoteMappingActivity, enableSwitch, true)
                for (s in slots) mappings[s.keyCode] = s.defaultAction
                saveConfig()
                renderSlots()
                updateSummary()
                Toast.makeText(this@RemoteMappingActivity, AexStrings.t("Default mapping restored", "Pemetaan bawaan dikembalikan"), Toast.LENGTH_SHORT).show()
            }
        }
        card.addView(resetBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@RemoteMappingActivity, 10f)
        })

        return card
    }

    private fun buildRightPanel(): View {
        val card = SettingsTheme.cardBox(this)
        card.addView(TextView(this).apply {
            text = AexStrings.t("Remote Button List", "Daftar Tombol Remote")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = AexStrings.t(
                "Select a button to assign any TV app or quick system action.",
                "Pilih tombol untuk mengubah aplikasi atau aksi pintasan cepat."
            )
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        card.addView(SettingsTheme.divider(this))

        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        slotListBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(slotListBox)
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return card
    }

    private fun renderSlots() {
        val focusedIdx = (0 until slotListBox.childCount).firstOrNull { slotListBox.getChildAt(it).hasFocus() } ?: -1
        slotListBox.removeAllViews()
        for (slot in slots) {
            val action = mappings[slot.keyCode] ?: slot.defaultAction
            slotListBox.addView(SettingsTheme.actionRow(
                ctx = this,
                title = AexStrings.t(slot.nameEn, slot.nameId),
                subtitle = "${slot.codeLabel} • ${AexStrings.t("Single press", "Tekan 1x")}",
                value = describeAction(action),
                valueColor = if (action == "none") SettingsTheme.ON_SURFACE_VARIANT else SettingsTheme.PRIMARY,
                showChevron = true
            ) {
                showActionPicker(slot, action)
            })
        }
        if (focusedIdx >= 0 && slotListBox.childCount > 0) {
            val target = slotListBox.getChildAt(focusedIdx.coerceAtMost(slotListBox.childCount - 1))
            target.post { target.requestFocus() }
        }
    }

    private fun showActionPicker(slot: RemoteSlot, current: String) {
        val options = ArrayList<Pair<String, String>>()
        options.add("ram_monitor" to AexStrings.t("Open RAM Monitor", "Buka Monitor RAM"))
        options.add("clean_ram" to AexStrings.t("Quick Free RAM", "Bebaskan RAM Cepat"))
        options.add("all_apps" to AexStrings.t("Open All Apps", "Buka Semua Aplikasi"))
        options.add("apk_installer" to AexStrings.t("Open Local APK Installer", "Buka Pemasang APK Lokal"))
        options.add("settings" to AexStrings.t("Open AEX Settings", "Buka Pengaturan AEX"))
        options.add("power_menu" to AexStrings.t("Open Power Menu", "Buka Menu Daya"))
        options.addAll(installedAppOptions)
        options.add("none" to AexStrings.t("Disable Button", "Matikan Fungsi Tombol"))

        val labels = options.map { it.second }.toTypedArray()
        val checked = options.indexOfFirst { it.first == current }
        AexDialog.showPicker(
            this,
            AexStrings.t(slot.nameEn, slot.nameId),
            slot.codeLabel,
            labels,
            checked
        ) { which ->
            mappings[slot.keyCode] = options[which].first
            saveConfig()
            renderSlots()
            updateSummary()
        }
    }

    private fun describeAction(action: String): String = when {
        action == "ram_monitor" -> AexStrings.t("RAM Monitor", "Monitor RAM")
        action == "clean_ram" -> AexStrings.t("Free RAM", "Bebaskan RAM")
        action == "all_apps" -> AexStrings.t("All Apps", "Semua Aplikasi")
        action == "apk_installer" -> AexStrings.t("APK Installer", "Pemasang APK")
        action == "settings" -> AexStrings.t("AEX Settings", "Pengaturan AEX")
        action == "power_menu" -> AexStrings.t("Power Menu", "Menu Daya")
        action == "none" -> AexStrings.t("Disabled", "Nonaktif")
        action.startsWith("pkg:") -> {
            val pkg = action.removePrefix("pkg:")
            try {
                val ai = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(ai).toString()
            } catch (_: Throwable) { pkg }
        }
        else -> action
    }

    private fun updateSummary() {
        val active = slots.count { (mappings[it.keyCode] ?: it.defaultAction) != "none" }
        activeCountTv.text = AexStrings.t("$active buttons active", "$active tombol aktif")
    }

    private fun loadConfig() {
        for (s in slots) mappings[s.keyCode] = s.defaultAction
        val f = File(CONF_PATH)
        if (!f.exists()) return
        try {
            f.forEachLine { line ->
                val p = line.trim().split("=", limit = 2)
                if (p.size == 2) {
                    if (p[0] == "enabled") enabled = p[1] != "0"
                    else p[0].toIntOrNull()?.let { kc -> mappings[kc] = p[1] }
                }
            }
        } catch (_: Throwable) {}
    }

    private fun saveConfig() {
        val lines = ArrayList<String>()
        lines.add("enabled=${if (enabled) "1" else "0"}")
        for (s in slots) {
            val act = mappings[s.keyCode] ?: s.defaultAction
            if (act.matches(Regex("^[a-zA-Z0-9_.:-]+$"))) {
                lines.add("${s.keyCode}=$act")
            }
        }
        val content = lines.joinToString("\\n")
        RootShell.execAsync("mkdir -p /data/misc/aexsu && printf '$content\\n' > $CONF_PATH && chmod 644 $CONF_PATH")
    }
}
