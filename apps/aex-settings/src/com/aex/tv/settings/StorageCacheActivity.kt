package com.aex.tv.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * Stitch Sub-Screen: Penyimpanan & Bersihkan Cache — AEX TV OS.
 * - Left (5 cols): eMMC Internal usage bar, System/Apps/Cache/Free breakdown, "Bersihkan Semua Cache" CTA
 * - Right (7 cols): Per-app live cache list with individual safe cache clear buttons (keeps user logins intact)
 */
class StorageCacheActivity : Activity() {
    private data class AppCacheItem(val pkg: String, val label: String, val cacheKb: Long)

    private lateinit var usedHeaderTv: TextView
    private lateinit var pctBadgeTv: TextView
    private lateinit var barTrack: FrameLayout
    private lateinit var barFill: View
    private lateinit var sysSizeTv: TextView
    private lateinit var cacheTotalTv: TextView
    private lateinit var freeSizeTv: TextView
    private lateinit var cleanAllBtn: LinearLayout
    private lateinit var cleanAllLabel: TextView
    private lateinit var appListBox: LinearLayout
    private lateinit var appCountBadge: TextView

    private var items: List<AppCacheItem> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildRoot())
        loadStorageAndCaches()
        cleanAllBtn.post { cleanAllBtn.requestFocus() }
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(AexDeckBackdropView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val padX = SettingsTheme.dp(this, 32f)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, SettingsTheme.dp(this@StorageCacheActivity, 24f), padX, SettingsTheme.dp(this@StorageCacheActivity, 18f))
        }

        content.addView(SettingsTheme.createBrandTopbar(
            this,
            AexStrings.t("Storage & Cache Cleaner", "Penyimpanan & Bersihkan Cache"),
            onBack = { finish() }
        ))

        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        cols.addView(buildLeftPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f))
        cols.addView(buildRightPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 7f).apply {
            marginStart = SettingsTheme.dp(this@StorageCacheActivity, 20f)
        })
        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = SettingsTheme.dp(this@StorageCacheActivity, 16f)
        })

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildLeftPanel(): View {
        val card = SettingsTheme.cardBox(this)
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(TextView(this).apply {
            text = "eMMC INTERNAL • B860H v1.1"
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.10f
        })
        usedHeaderTv = TextView(this).apply {
            text = "-- GB / -- GB"
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.MONOSPACE
        }
        left.addView(usedHeaderTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@StorageCacheActivity, 4f)
        })
        top.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        pctBadgeTv = TextView(this).apply {
            text = "--%"
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            val px = SettingsTheme.dp(this@StorageCacheActivity, 8f)
            val py = SettingsTheme.dp(this@StorageCacheActivity, 4f)
            setPadding(px, py, px, py)
            background = SettingsTheme.panelDrawable(this@StorageCacheActivity, SettingsTheme.PRIMARY_TINT_15, SettingsTheme.PRIMARY, 4f, 1f)
        }
        top.addView(pctBadgeTv)
        card.addView(top)

        barTrack = FrameLayout(this).apply {
            background = SettingsTheme.panelDrawable(this@StorageCacheActivity, SettingsTheme.SURFACE_CONTAINER_HIGH, SettingsTheme.SURFACE_CONTAINER_HIGH, 999f, 0f)
        }
        barFill = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = SettingsTheme.dp(this@StorageCacheActivity, 999f).toFloat()
                setColor(SettingsTheme.PRIMARY)
            }
        }
        barTrack.addView(barFill, FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT))
        card.addView(barTrack, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, SettingsTheme.dp(this, 10f)).apply {
            topMargin = SettingsTheme.dp(this@StorageCacheActivity, 14f)
        })

        card.addView(SettingsTheme.divider(this))

        sysSizeTv = addMetric(card, AexStrings.t("System Partition (/system)", "Partisi Sistem (/system)"))
        cacheTotalTv = addMetric(card, AexStrings.t("Clearable App Cache", "Cache Aplikasi (Dapat Dihapus)"))
        freeSizeTv = addMetric(card, AexStrings.t("Available Free Space", "Ruang Kosong Tersedia"))

        cleanAllBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            val py = SettingsTheme.dp(this@StorageCacheActivity, 11f)
            setPadding(SettingsTheme.dp(this@StorageCacheActivity, 16f), py, SettingsTheme.dp(this@StorageCacheActivity, 16f), py)
            background = SettingsTheme.primaryButtonBg(this@StorageCacheActivity)
        }
        cleanAllLabel = TextView(this).apply {
            text = AexStrings.t("Clear All App Cache", "Bersihkan Semua Cache")
            setTextColor(SettingsTheme.ON_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        cleanAllBtn.addView(cleanAllLabel)
        cleanAllBtn.setOnClickListener { clearAllCaches() }
        card.addView(cleanAllBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@StorageCacheActivity, 18f)
        })
        return card
    }

    private fun buildRightPanel(): View {
        val card = SettingsTheme.cardBox(this)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = AexStrings.t("App Cache Breakdown", "Rincian Cache Aplikasi")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        col.addView(TextView(this).apply {
            text = AexStrings.t(
                "Removes temporary buffers without wiping logins or playlists.",
                "Hapus cache sementara tanpa menghapus data login atau daftar saluran."
            )
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        head.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        appCountBadge = TextView(this).apply {
            text = "..."
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        head.addView(appCountBadge)
        card.addView(head)
        card.addView(SettingsTheme.divider(this))

        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        appListBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(appListBox)
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return card
    }

    private fun addMetric(parent: LinearLayout, key: String): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val py = SettingsTheme.dp(this@StorageCacheActivity, 5f)
            setPadding(0, py, 0, py)
        }
        row.addView(TextView(this).apply {
            text = key
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        })
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val tv = TextView(this).apply {
            text = "..."
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
        }
        row.addView(tv)
        parent.addView(row)
        return tv
    }

    private fun loadStorageAndCaches() {
        RootShell.submitIo {
            val dataFs = StatFs(Environment.getDataDirectory().path)
            val totalDataGb = (dataFs.blockCountLong * dataFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            val freeDataGb = (dataFs.availableBlocksLong * dataFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            val usedDataGb = (totalDataGb - freeDataGb).coerceAtLeast(0.0)
            val pct = if (totalDataGb > 0.0) ((usedDataGb / totalDataGb) * 100.0).toInt().coerceIn(0, 100) else 0

            val sysFs = StatFs(Environment.getRootDirectory().path)
            val sysUsedGb = ((sysFs.blockCountLong - sysFs.availableBlocksLong) * sysFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)

            RootShell.postMain {
                if (!RootShell.isUiAlive(this)) return@postMain
                usedHeaderTv.text = String.format(Locale.US, "%.1f GB / %.1f GB", usedDataGb, totalDataGb)
                pctBadgeTv.text = "$pct%"
                sysSizeTv.text = String.format(Locale.US, "%.2f GB", sysUsedGb)
                freeSizeTv.text = String.format(Locale.US, "%.2f GB", freeDataGb)
                freeSizeTv.setTextColor(SettingsTheme.PRIMARY)

                barTrack.post {
                    val w = barTrack.width
                    if (w > 0) {
                        barFill.layoutParams = barFill.layoutParams.apply {
                            width = Math.max(SettingsTheme.dp(this@StorageCacheActivity, 8f), (w * pct) / 100)
                        }
                    }
                }
            }

            // Gather visible apps off main thread and query cache sizes in safe chunks (<= 40 pkgs/call, zero awk dependency)
            val pm = packageManager
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val ql = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            val map = LinkedHashMap<String, String>()
            for (ri in pm.queryIntentActivities(ql, 0) + pm.queryIntentActivities(q, 0)) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!map.containsKey(pkg) && RootShell.isValidPackageName(pkg)) {
                    map[pkg] = ri.loadLabel(pm).toString().trim().ifEmpty { pkg }
                }
            }

            val totals = LinkedHashMap<String, Long>()
            for (pkg in map.keys) totals[pkg] = 0L

            val pkgList = map.keys.toList()
            for (chunk in pkgList.chunked(35)) {
                val joined = chunk.joinToString(" ")
                val cmd = "for p in $joined; do echo \"===\$p\"; du -sk /data/data/\$p/cache /data/data/\$p/code_cache /sdcard/Android/data/\$p/cache 2>/dev/null; done"
                val out = RootShell.execSync(cmd)
                var curPkg: String? = null
                for (rawLine in out.lineSequence()) {
                    val line = rawLine.trim()
                    if (line.startsWith("===")) {
                        curPkg = line.removePrefix("===").trim()
                    } else if (curPkg != null && line.isNotEmpty()) {
                        val kb = line.split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: 0L
                        totals[curPkg] = (totals[curPkg] ?: 0L) + kb
                    }
                }
            }

            val list = ArrayList<AppCacheItem>(totals.size)
            var totalKb = 0L
            for ((pkg, kb) in totals) {
                totalKb += kb
                list.add(AppCacheItem(pkg, map[pkg] ?: pkg, kb))
            }
            list.sortByDescending { it.cacheKb }

            RootShell.postMain {
                if (!RootShell.isUiAlive(this)) return@postMain
                items = list
                val totalMb = String.format(Locale.US, "%.1f MB", totalKb / 1024.0)
                cacheTotalTv.text = totalMb
                cleanAllLabel.text = AexStrings.t("Clear All Cache ($totalMb)", "Bersihkan Semua Cache ($totalMb)")
                appCountBadge.text = AexStrings.t("${list.size} Apps", "${list.size} Aplikasi")
                renderAppList()
            }
        }
    }

    private fun renderAppList() {
        val focusedIdx = (0 until appListBox.childCount).firstOrNull { appListBox.getChildAt(it).hasFocus() } ?: -1
        appListBox.removeAllViews()
        for (item in items) {
            val mb = String.format(Locale.US, "%.1f MB", item.cacheKb / 1024.0)
            appListBox.addView(SettingsTheme.actionRow(
                ctx = this,
                title = item.label,
                subtitle = item.pkg,
                value = "$mb  •  ${AexStrings.t("Clear", "Hapus")}",
                valueColor = if (item.cacheKb > 1024L) SettingsTheme.WARNING else SettingsTheme.ON_SURFACE_VARIANT
            ) {
                RootShell.execAsync("rm -rf /data/data/${item.pkg}/cache/* /data/data/${item.pkg}/code_cache/* /sdcard/Android/data/${item.pkg}/cache/*") { _, _ ->
                    if (!RootShell.isUiAlive(this)) return@execAsync
                    Toast.makeText(this, AexStrings.t("Cache cleared: ", "Cache dibersihkan: ") + item.label, Toast.LENGTH_SHORT).show()
                    loadStorageAndCaches()
                }
            })
        }
        if (focusedIdx >= 0) {
            if (appListBox.childCount > 0) {
                val target = appListBox.getChildAt(focusedIdx.coerceAtMost(appListBox.childCount - 1))
                target.post { target.requestFocus() }
            } else {
                cleanAllBtn.post { cleanAllBtn.requestFocus() }
            }
        }
    }

    private fun clearAllCaches() {
        val pkgs = items.map { it.pkg }.filter { RootShell.isValidPackageName(it) }
        cleanAllLabel.text = AexStrings.t("Cleaning...", "Membersihkan...")
        RootShell.submitIo {
            for (chunk in pkgs.chunked(35)) {
                val joined = chunk.joinToString(" ")
                RootShell.execSync("for p in $joined; do rm -rf /data/data/\$p/cache/* /data/data/\$p/code_cache/* /sdcard/Android/data/\$p/cache/*; done")
            }
            RootShell.execSync("sync")
            RootShell.postMain {
                if (!RootShell.isUiAlive(this)) return@postMain
                Toast.makeText(this, AexStrings.t("All app caches cleared", "Semua cache aplikasi dibersihkan"), Toast.LENGTH_SHORT).show()
                loadStorageAndCaches()
            }
        }
    }
}
