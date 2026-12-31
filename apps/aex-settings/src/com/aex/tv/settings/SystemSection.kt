package com.aex.tv.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.widget.LinearLayout
import android.widget.Toast
import java.io.BufferedReader
import java.io.FileReader
import java.util.Locale

/** Stitch Device Preferences & System section: Language, Instant Timezone, ADB Wi-Fi, AEX Root, Storage, Power & Legacy fallback. */
class SystemSection(
    private val ctx: Context,
    private val onRefresh: () -> Unit,
    private val onLanguageChanged: () -> Unit
) {
    fun render(container: LinearLayout) {
        container.addView(SettingsTheme.sectionTitle(ctx, AexStrings.t("Device & System", "Preferensi & Sistem")))
        container.addView(SettingsTheme.sectionSubtitle(ctx, AexStrings.t(
            "Language, timezone, storage, developer ADB Wi-Fi, AEX Root policy, and power controls.",
            "Bahasa, zona waktu, penyimpanan, ADB Wi-Fi, AEX Root bawaan, dan kontrol daya."
        )))

        // 1. Live Bilingual Switch
        val isId = AexStrings.isIndonesian()
        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("System Language", "Bahasa Sistem"),
            subtitle = AexStrings.t("Syncs live to AEX Settings and AEX Launcher", "Langsung berlaku ke AEX Settings dan AEX Launcher"),
            value = if (isId) "Indonesia" else "English",
            valueColor = SettingsTheme.PRIMARY
        ) {
            AexStrings.setLang(ctx, if (isId) "en" else "id", onLanguageChanged)
        })

        // 2. Instant Timezone
        val curTz = AexStrings.getSystemProp("persist.sys.timezone").ifEmpty { "Asia/Jakarta" }
        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Timezone", "Zona Waktu"),
            subtitle = AexStrings.t("Updates system clock immediately without reboot", "Memperbarui jam sistem langsung tanpa restart"),
            value = curTz,
            valueColor = SettingsTheme.ON_SURFACE_SOFT
        ) {
            showTimezonePicker(curTz)
        })

        // 3. Storage & Cache Sub-Screen
        val storageVal = formatStorageBrief()
        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Internal Storage & Cache", "Penyimpanan Internal & Cache"),
            subtitle = AexStrings.t("Inspect eMMC space and clean app cache safely", "Cek ruang eMMC dan bersihkan cache aplikasi"),
            value = storageVal,
            valueColor = SettingsTheme.PRIMARY,
            showChevron = true
        ) {
            ctx.startActivity(Intent(ctx, StorageCacheActivity::class.java))
        })

        container.addView(SettingsTheme.groupHeader(ctx, AexStrings.t("Developer & Root", "Pengembang & Root")))

        // 4. Persistent ADB Wi-Fi Toggle
        val adbOn = AexStrings.getSystemProp("service.adb.tcp.port") == "5555"
        container.addView(SettingsTheme.toggleRow(
            ctx,
            "ADB Wi-Fi",
            if (adbOn) AexStrings.t("Listening on port 5555 for wireless debugging", "Aktif di port 5555 untuk koneksi ADB nirkabel")
            else AexStrings.t("Disabled", "Nonaktif"),
            adbOn
        ) {
            val nextPort = if (adbOn) "-1" else "5555"
            val flag = if (adbOn) "0" else "1"
            val cmd = "mkdir -p /data/misc/aexsu && echo $flag > /data/misc/aexsu/adb_wifi && chmod 644 /data/misc/aexsu/adb_wifi" +
                "; setprop service.adb.tcp.port $nextPort; stop adbd; start adbd"
            RootShell.execAsync(cmd) { _, _ ->
                if (!RootShell.isUiAlive(ctx)) return@execAsync
                Toast.makeText(ctx, if (adbOn) AexStrings.t("ADB Wi-Fi disabled", "ADB Wi-Fi dimatikan") else AexStrings.t("ADB Wi-Fi enabled (:5555)", "ADB Wi-Fi aktif (:5555)"), Toast.LENGTH_SHORT).show()
                onRefresh()
            }
        })

        // 5. AEX Root Policy
        val policy = readRootPolicy()
        val policyLabel = when (policy) {
            2 -> AexStrings.t("All Apps", "Semua App")
            1 -> AexStrings.t("ADB & OS", "ADB & OS")
            else -> AexStrings.t("Off", "Nonaktif")
        }
        val policyColor = when (policy) {
            2 -> SettingsTheme.WARNING
            1 -> SettingsTheme.PRIMARY
            else -> SettingsTheme.ON_SURFACE_VARIANT
        }
        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("AEX Root Access", "Akses AEX Root"),
            subtitle = AexStrings.t("Native C root daemon policy (zero third-party bloat)", "Kebijakan daemon root bawaan AEX (tanpa aplikasi pihak ketiga)"),
            value = policyLabel,
            valueColor = policyColor
        ) {
            showRootPolicyPicker(policy)
        })

        container.addView(SettingsTheme.groupHeader(ctx, AexStrings.t("Power & Fallback", "Daya & Pemulihan")))

        // 6. Power Options
        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Power Options", "Kontrol Daya"),
            subtitle = AexStrings.t("Restart, Power Off, Recovery, or USB Flash Mode", "Restart, Matikan, Recovery, atau Mode Flash USB")
        ) {
            showPowerMenu()
        })

        // 7. Legacy Hardware Settings
        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Legacy Hardware Settings", "Pengaturan Pabrik Bawaan"),
            subtitle = AexStrings.t("On-demand ZTE fallback (0 MB idle RAM)", "Cadangan darurat ZTE (0 MB RAM saat tidak dibuka)"),
            showChevron = true
        ) {
            try {
                ctx.startActivity(Intent().apply {
                    component = ComponentName("com.zte.iptvclient.android.settings", "com.zte.iptvclient.android.settings.activity.MainActivity")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Throwable) {
                Toast.makeText(ctx, AexStrings.t("Not available", "Tidak tersedia"), Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun showTimezonePicker(current: String) {
        val zones = arrayOf("Asia/Jakarta", "Asia/Makassar", "Asia/Jayapura", "UTC")
        val labels = arrayOf(
            "WIB — Asia/Jakarta (UTC+7)",
            "WITA — Asia/Makassar (UTC+8)",
            "WIT — Asia/Jayapura (UTC+9)",
            "UTC (UTC+0)"
        )
        val checked = zones.indexOf(current).coerceAtLeast(0)
        AexDialog.showPicker(
            ctx,
            AexStrings.t("Select Timezone", "Pilih Zona Waktu"),
            AexStrings.t("System clock updates immediately.", "Jam sistem langsung menyesuaikan."),
            labels,
            checked
        ) { which ->
            val tz = zones[which]
            if (!RootShell.isValidTimezone(tz)) return@showPicker
            val cmd = "setprop persist.sys.timezone $tz" +
                "; service call alarm 3 s16 $tz >/dev/null 2>&1" +
                "; am broadcast -a android.intent.action.TIMEZONE_CHANGED --es time-zone $tz >/dev/null 2>&1"
            RootShell.execAsync(cmd) { _, _ ->
                if (!RootShell.isUiAlive(ctx)) return@execAsync
                Toast.makeText(ctx, AexStrings.t("Timezone updated: ", "Zona waktu diperbarui: ") + tz, Toast.LENGTH_SHORT).show()
                onRefresh()
            }
        }
    }

    private fun showRootPolicyPicker(current: Int) {
        val labels = arrayOf(
            AexStrings.t("Disabled (AEX OS internal only)", "Nonaktif (Hanya internal AEX OS)"),
            AexStrings.t("ADB & System Only (Recommended)", "ADB & Sistem Saja (Disarankan)"),
            AexStrings.t("All Apps", "Semua Aplikasi")
        )
        AexDialog.showPicker(
            ctx,
            AexStrings.t("AEX Root Policy", "Kebijakan AEX Root"),
            AexStrings.t("Controls which callers may invoke su via aexsud.", "Mengatur siapa saja yang boleh menjalankan su lewat aexsud."),
            labels,
            current
        ) { which ->
            if (which == 2) {
                AexDialog.showConfirm(
                    ctx,
                    AexStrings.t("Allow Root for All Apps?", "Izinkan Root Semua Aplikasi?"),
                    AexStrings.t("Any installed app can run root commands without prompt.", "Semua aplikasi dapat menjalankan perintah root tanpa konfirmasi."),
                    AexStrings.t("Enable", "Aktifkan"),
                    destructive = true
                ) { writeRootPolicy(2) }
            } else {
                writeRootPolicy(which)
            }
        }
    }

    private fun writeRootPolicy(policy: Int) {
        if (policy !in 0..2) return
        val cmd = "mkdir -p /data/misc/aexsu && echo $policy > /data/misc/aexsu/policy && chown 0:0 /data/misc/aexsu/policy && chmod 644 /data/misc/aexsu/policy"
        RootShell.execAsync(cmd) { _, _ ->
            if (!RootShell.isUiAlive(ctx)) return@execAsync
            Toast.makeText(ctx, AexStrings.t("Root policy updated", "Kebijakan root diperbarui"), Toast.LENGTH_SHORT).show()
            onRefresh()
        }
    }

    private fun showPowerMenu() {
        val labels = arrayOf(
            AexStrings.t("Restart STB", "Mulai Ulang STB"),
            AexStrings.t("Power Off", "Matikan STB"),
            AexStrings.t("Reboot to Recovery", "Masuk Recovery"),
            AexStrings.t("Reboot to USB Flash Mode", "Masuk Mode Flash USB")
        )
        val cmds = arrayOf("reboot", "reboot -p", "reboot recovery", "reboot update")
        AexDialog.showPicker(ctx, AexStrings.t("Power Options", "Kontrol Daya"), AexStrings.t("Select a power action.", "Pilih tindakan daya."), labels, -1) { which ->
            AexDialog.showConfirm(
                ctx,
                "${labels[which]}?",
                AexStrings.t("Confirm power action on this STB.", "Konfirmasi aksi daya pada STB ini."),
                AexStrings.t("Confirm", "Lanjutkan"),
                destructive = which >= 1
            ) {
                Toast.makeText(ctx, "${labels[which]}...", Toast.LENGTH_SHORT).show()
                RootShell.execAsync(cmds[which])
            }
        }
    }

    private fun readRootPolicy(): Int {
        return try {
            BufferedReader(FileReader("/data/misc/aexsu/policy")).use { br ->
                br.readLine()?.trim()?.toIntOrNull()?.takeIf { it in 0..2 } ?: 1
            }
        } catch (_: Throwable) {
            1
        }
    }

    private fun formatStorageBrief(): String {
        return try {
            val sf = StatFs(Environment.getDataDirectory().path)
            val total = (sf.blockCountLong * sf.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            val free = (sf.availableBlocksLong * sf.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            String.format(Locale.US, "%.1f / %.1f GB", (total - free).coerceAtLeast(0.0), total)
        } catch (_: Throwable) {
            "--"
        }
    }
}
