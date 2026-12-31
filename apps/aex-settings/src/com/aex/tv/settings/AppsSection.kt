package com.aex.tv.settings

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.LinkedHashMap

/** Stitch Apps & Cache section: async package list with real icons, Storage Cleaner link & Stitch action modal. */
class AppsSection(
    private val ctx: Context,
    private val onRefresh: () -> Unit,
    private val host: NetworkSection.Host
) {
    private data class AppItem(
        val pkg: String,
        val label: String,
        val version: String,
        val icon: Drawable,
        val isSystem: Boolean
    )

    private val handler = Handler(Looper.getMainLooper())

    fun render(container: LinearLayout) {
        container.addView(SettingsTheme.sectionTitle(ctx, AexStrings.t("Apps & Cache", "Aplikasi & Cache")))
        container.addView(SettingsTheme.sectionSubtitle(ctx, AexStrings.t(
            "Manage installed TV apps, clear cache, force stop, or uninstall.",
            "Kelola aplikasi TV terpasang, bersihkan cache, hentikan paksa, atau hapus."
        )))

        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Storage & Clear All Cache", "Penyimpanan & Bersihkan Cache"),
            subtitle = AexStrings.t("Inspect eMMC usage and clear temporary cache safely", "Cek ruang eMMC & hapus cache tanpa menghapus login"),
            showChevron = true,
            leadingIcon = SettingsIcons.clean(SettingsTheme.PRIMARY)
        ) {
            ctx.startActivity(Intent(ctx, StorageCacheActivity::class.java))
        })

        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Local APK Installer (Sideload)", "Pemasang APK Lokal (Sideload)"),
            subtitle = AexStrings.t("Install .apk files directly from /sdcard/Download or USB drive", "Pasang berkas .apk langsung dari /sdcard/Download atau flashdisk USB"),
            showChevron = true,
            leadingIcon = SettingsIcons.apps(SettingsTheme.PRIMARY)
        ) {
            try {
                ctx.startActivity(Intent().apply {
                    setClassName("com.aex.tv.launcher", "com.aex.tv.launcher.ApkInstallerActivity")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Throwable) {
                Toast.makeText(ctx, AexStrings.t("APK Installer unavailable", "Pemasang APK tidak tersedia"), Toast.LENGTH_SHORT).show()
            }
        })

        container.addView(SettingsTheme.groupHeader(ctx, AexStrings.t("Installed Apps", "Aplikasi Terpasang")))

        val slot = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        slot.addView(TextView(ctx).apply {
            text = AexStrings.t("Loading apps...", "Memuat daftar aplikasi...")
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setPadding(SettingsTheme.dp(ctx, 4f), SettingsTheme.dp(ctx, 8f), 0, 0)
        })
        container.addView(slot)

        RootShell.submitIo {
            val apps = loadInstalledApps()
            handler.post {
                if (!RootShell.isUiAlive(ctx) || !host.isTabActive() || !slot.isAttachedToWindow) return@post
                host.runFocusSafeSlotUpdate {
                    slot.removeAllViews()
                    for (app in apps) {
                        slot.addView(SettingsTheme.actionRow(
                            ctx = ctx,
                            title = app.label,
                            subtitle = "${app.pkg} • v${app.version}",
                            value = if (app.isSystem) AexStrings.t("System", "Sistem") else null,
                            valueColor = SettingsTheme.ON_SURFACE_VARIANT,
                            leadingIcon = app.icon
                        ) {
                            showAppActions(app)
                        })
                    }
                }
            }
        }
    }

    private fun loadInstalledApps(): List<AppItem> {
        val pm = ctx.packageManager
        val map = LinkedHashMap<String, AppItem>()
        val queries = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )
        for (q in queries) {
            for (ri in pm.queryIntentActivities(q, 0)) {
                val ai = ri.activityInfo ?: continue
                val pkg = ai.packageName
                if (pkg == ctx.packageName || map.containsKey(pkg)) continue
                val label = ri.loadLabel(pm).toString().trim().ifEmpty { pkg }
                val icon = try { ri.loadIcon(pm) } catch (_: Throwable) { pm.defaultActivityIcon }
                val ver = try { pm.getPackageInfo(pkg, 0).versionName ?: "1.0" } catch (_: Throwable) { "1.0" }
                val isSys = (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                map[pkg] = AppItem(pkg, label, ver, icon, isSys)
            }
        }
        return map.values.sortedBy { it.label.lowercase() }
    }

    private fun showAppActions(app: AppItem) {
        val items = ArrayList<String>().apply {
            add(AexStrings.t("Open App", "Buka Aplikasi"))
            add(AexStrings.t("Force Stop", "Paksa Berhenti"))
            add(AexStrings.t("Clear Cache", "Hapus Cache"))
            if (!app.isSystem) add(AexStrings.t("Uninstall App", "Hapus Aplikasi"))
        }
        AexDialog.showPicker(ctx, app.label, "${app.pkg} • v${app.version}", items.toTypedArray(), -1) { which ->
            when (which) {
                0 -> {
                    val launch = ctx.packageManager.getLeanbackLaunchIntentForPackage(app.pkg)
                        ?: ctx.packageManager.getLaunchIntentForPackage(app.pkg)
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(launch)
                    }
                }
                1 -> if (RootShell.isValidPackageName(app.pkg)) {
                    RootShell.execAsync("am force-stop ${app.pkg}") { _, _ ->
                        if (RootShell.isUiAlive(ctx)) Toast.makeText(ctx, AexStrings.t("Stopped", "Dihentikan"), Toast.LENGTH_SHORT).show()
                    }
                }
                2 -> if (RootShell.isValidPackageName(app.pkg)) {
                    RootShell.execAsync("rm -rf /data/data/${app.pkg}/cache/* /data/data/${app.pkg}/code_cache/* /sdcard/Android/data/${app.pkg}/cache/*") { _, _ ->
                        if (RootShell.isUiAlive(ctx)) Toast.makeText(ctx, AexStrings.t("Cache cleared", "Cache dibersihkan"), Toast.LENGTH_SHORT).show()
                    }
                }
                3 -> if (!app.isSystem && RootShell.isValidPackageName(app.pkg)) {
                    AexDialog.showConfirm(
                        ctx,
                        AexStrings.t("Uninstall ${app.label}?", "Hapus ${app.label}?"),
                        AexStrings.t("This permanently deletes the app and its data.", "Aplikasi dan datanya akan dihapus permanen."),
                        AexStrings.t("Uninstall", "Hapus"),
                        destructive = true
                    ) {
                        RootShell.execAsync("pm uninstall ${app.pkg}") { code, _ ->
                            if (!RootShell.isUiAlive(ctx)) return@execAsync
                            Toast.makeText(ctx, if (code == 0) AexStrings.t("Uninstalled", "Terhapus") else AexStrings.t("Failed", "Gagal"), Toast.LENGTH_SHORT).show()
                            onRefresh()
                        }
                    }
                }
            }
        }
    }
}
