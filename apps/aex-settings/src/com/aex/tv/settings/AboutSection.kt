package com.aex.tv.settings

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.util.Locale

/** Stitch About Device section: honest 3-segment /proc/meminfo RAM bar + Free Memory CTA + OS & Hardware specs. */
class AboutSection(private val ctx: Context, private val onRefresh: () -> Unit) {

    fun render(container: LinearLayout) {
        container.addView(SettingsTheme.sectionTitle(ctx, AexStrings.t("About Device", "Tentang Perangkat")))
        container.addView(SettingsTheme.sectionSubtitle(ctx, AexStrings.t(
            "System specifications, honest RAM telemetry, storage, and AEX TV OS build details.",
            "Spesifikasi sistem, telemetri RAM akurat, penyimpanan, dan informasi build AEX TV OS."
        )))

        // Card 1: Honest 3-segment RAM Bar + Free Memory CTA (populated off main thread)
        val ramCard = SettingsTheme.cardBox(ctx)
        val ramTop = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        ramTop.addView(TextView(ctx).apply {
            text = AexStrings.t("SYSTEM RAM", "MEMORI RAM")
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.10f
        })
        ramTop.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        val ramAvailTv = TextView(ctx).apply {
            text = "..."
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.MONOSPACE
        }
        ramTop.addView(ramAvailTv)
        ramCard.addView(ramTop)

        // 3-Segment Horizontal Bar: Active (Amber) | Cache (Muted White) | Free (Signal Green)
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = SettingsTheme.panelDrawable(ctx, SettingsTheme.SURFACE_CONTAINER_HIGH, SettingsTheme.SURFACE_CONTAINER_HIGH, 999f, 0f)
        }
        val activeSeg = View(ctx).apply { setBackgroundColor(SettingsTheme.WARNING) }
        val cacheSeg = View(ctx).apply { setBackgroundColor(0x66FFFFFF) }
        val freeSeg = View(ctx).apply { setBackgroundColor(SettingsTheme.PRIMARY) }
        bar.addView(activeSeg, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        bar.addView(cacheSeg, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        bar.addView(freeSeg, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        ramCard.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, SettingsTheme.dp(ctx, 10f)).apply {
            topMargin = SettingsTheme.dp(ctx, 10f)
            bottomMargin = SettingsTheme.dp(ctx, 10f)
        })

        val ramBreakdownTv = TextView(ctx).apply {
            text = AexStrings.t("Reading /proc/meminfo...", "Membaca /proc/meminfo...")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
        }
        ramCard.addView(ramBreakdownTv)

        val cleanRow = SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Free Memory Now", "Bebaskan Memori Sekarang"),
            subtitle = AexStrings.t("Drop kernel page caches to maximize available RAM", "Pangkas cache kernel untuk melegakan RAM"),
            value = AexStrings.t("Run", "Jalankan"),
            valueColor = SettingsTheme.PRIMARY,
            leadingIcon = SettingsIcons.clean(SettingsTheme.PRIMARY)
        ) {
            RootShell.execAsync("sync; echo 3 > /proc/sys/vm/drop_caches") { _, _ ->
                if (!RootShell.isUiAlive(ctx)) return@execAsync
                Toast.makeText(ctx, AexStrings.t("Memory caches cleared", "Cache memori dibersihkan"), Toast.LENGTH_SHORT).show()
                onRefresh()
            }
        }
        (cleanRow.layoutParams as LinearLayout.LayoutParams).apply {
            topMargin = SettingsTheme.dp(ctx, 12f)
            bottomMargin = 0
        }
        ramCard.addView(cleanRow)
        container.addView(ramCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = SettingsTheme.dp(ctx, 14f)
        })

        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("System Update (OTA)", "Update Sistem (OTA)"),
            subtitle = AexStrings.t("Check installed AEX TV OS build, changelog, or install local OTA zip", "Cek versi AEX TV OS, catatan rilis, atau pasang paket OTA lokal"),
            value = "v1.2",
            valueColor = SettingsTheme.PRIMARY,
            showChevron = true,
            leadingIcon = SettingsIcons.info(SettingsTheme.PRIMARY)
        ) {
            ctx.startActivity(android.content.Intent(ctx, OtaUpdateActivity::class.java))
        })

        // Card 2: Hardware & OS Specs
        val specCard = SettingsTheme.cardBox(ctx)
        specCard.addView(TextView(ctx).apply {
            text = AexStrings.t("DEVICE & BUILD", "PERANGKAT & BUILD")
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.10f
        })
        specCard.addView(SettingsTheme.divider(ctx))

        specCard.addView(SettingsTheme.kvRow(ctx, "OS", "AEX TV OS 1.2 (Android ${Build.VERSION.RELEASE})", SettingsTheme.PRIMARY))
        specCard.addView(SettingsTheme.kvRow(ctx, AexStrings.t("Hardware", "Perangkat Keras"), "${Build.MODEL} (${Build.HARDWARE})"))
        val tempRow = SettingsTheme.kvRow(ctx, "SoC Temp", "...")
        val dataRow = SettingsTheme.kvRow(ctx, AexStrings.t("Storage (/data free)", "Penyimpanan (/data bebas)"), "...")
        val sysRow = SettingsTheme.kvRow(ctx, AexStrings.t("System (/system free)", "Sistem (/system bebas)"), "...")
        val macRow = SettingsTheme.kvRow(ctx, "Wi-Fi MAC (wlan0)", "...")
        specCard.addView(tempRow)
        specCard.addView(dataRow)
        specCard.addView(sysRow)
        specCard.addView(macRow)
        specCard.addView(SettingsTheme.kvRow(ctx, "Root Engine", "AEX Native su (aexsud)"))

        container.addView(specCard)

        // Load procfs/sysfs/StatFs off main thread
        RootShell.submitIo {
            val mem = readMemInfo()
            val tempC = readSocTemp()
            val dataFree = formatFreeGb(Environment.getDataDirectory().path)
            val sysFree = formatFreeMb(Environment.getRootDirectory().path)
            val mac = NetworkSection.resolveRealMac(null)
            RootShell.postMain {
                if (!RootShell.isUiAlive(ctx) || !ramCard.isAttachedToWindow) return@postMain
                ramAvailTv.text = "${mem.availMb} / ${mem.totalMb} MB ${AexStrings.t("available", "tersedia")}"
                (activeSeg.layoutParams as LinearLayout.LayoutParams).weight = mem.activeMb.coerceAtLeast(1).toFloat()
                (cacheSeg.layoutParams as LinearLayout.LayoutParams).weight = mem.cacheMb.coerceAtLeast(1).toFloat()
                (freeSeg.layoutParams as LinearLayout.LayoutParams).weight = mem.freeMb.coerceAtLeast(1).toFloat()
                bar.requestLayout()
                ramBreakdownTv.text = AexStrings.t(
                    "Active ${mem.activeMb} MB  •  Cache ${mem.cacheMb} MB  •  Free ${mem.freeMb} MB",
                    "Aktif ${mem.activeMb} MB  •  Cache ${mem.cacheMb} MB  •  Kosong ${mem.freeMb} MB"
                )
                (tempRow.getChildAt(tempRow.childCount - 1) as? TextView)?.apply {
                    text = if (tempC > 0) "${tempC}°C • Normal" else "--"
                    setTextColor(if (tempC in 1..77) SettingsTheme.PRIMARY else SettingsTheme.WARNING)
                }
                (dataRow.getChildAt(dataRow.childCount - 1) as? TextView)?.text = dataFree
                (sysRow.getChildAt(sysRow.childCount - 1) as? TextView)?.text = sysFree
                (macRow.getChildAt(macRow.childCount - 1) as? TextView)?.text = mac
            }
        }
    }

    private data class MemBreakdown(val totalMb: Int, val availMb: Int, val activeMb: Int, val cacheMb: Int, val freeMb: Int)

    private fun readMemInfo(): MemBreakdown {
        var total = 0L; var avail = 0L; var free = 0L; var buffers = 0L; var cached = 0L
        try {
            BufferedReader(FileReader("/proc/meminfo")).use { br ->
                var line = br.readLine()
                while (line != null) {
                    val v = line.trim().split(Regex("\\s+")).getOrNull(1)?.toLongOrNull() ?: 0L
                    when {
                        line.startsWith("MemTotal:") -> total = v
                        line.startsWith("MemAvailable:") -> avail = v
                        line.startsWith("MemFree:") -> free = v
                        line.startsWith("Buffers:") -> buffers = v
                        line.startsWith("Cached:") -> cached = v
                    }
                    line = br.readLine()
                }
            }
        } catch (_: Throwable) {}
        if (avail <= 0L) avail = free + buffers + cached
        val totalMb = (total / 1024L).toInt().coerceAtLeast(1)
        val availMb = (avail / 1024L).toInt().coerceIn(0, totalMb)
        val freeMb = (free / 1024L).toInt().coerceIn(0, totalMb)
        val cacheMb = ((buffers + cached) / 1024L).toInt().coerceIn(0, totalMb)
        val activeMb = (totalMb - availMb).coerceIn(0, totalMb)
        return MemBreakdown(totalMb, availMb, activeMb, cacheMb, freeMb)
    }

    private fun readSocTemp(): Int {
        for (path in arrayOf("/sys/class/thermal/thermal_zone0/temp", "/sys/devices/virtual/thermal/thermal_zone0/temp")) {
            try {
                val raw = File(path).readText().trim().toIntOrNull() ?: continue
                return if (raw > 1000) raw / 1000 else raw
            } catch (_: Throwable) {}
        }
        return -1
    }

    private fun formatFreeGb(path: String): String = try {
        val sf = StatFs(path)
        String.format(Locale.US, "%.2f GB", (sf.availableBlocksLong * sf.blockSizeLong) / (1024.0 * 1024.0 * 1024.0))
    } catch (_: Throwable) { "--" }

    private fun formatFreeMb(path: String): String = try {
        val sf = StatFs(path)
        String.format(Locale.US, "%.1f MB", (sf.availableBlocksLong * sf.blockSizeLong) / (1024.0 * 1024.0))
    } catch (_: Throwable) { "--" }
}
