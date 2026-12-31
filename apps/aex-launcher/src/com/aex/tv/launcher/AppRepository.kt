package com.aex.tv.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import java.util.LinkedHashMap

/** Local PackageManager metadata discovery + pin, last-opened, auto-boot & auto-trim persistence. */
class AppRepository(ctx: Context) {
    companion object {
        private const val PREFS = "aex_launcher_prefs"
        private const val KEY_PINNED = "pinned_pkgs"
        private const val KEY_HIDDEN = "hidden_pkgs"
        private const val KEY_LAST_OPEN_PREFIX = "last_open_"
        private const val KEY_AUTO_BOOT_PKG = "auto_boot_pkg"
        private const val KEY_AUTO_TRIM_RAM = "auto_trim_ram"
        @Volatile
        private var sessionBootHandled = false
    }

    private val ctx: Context = ctx.applicationContext
    private val pm: PackageManager = this.ctx.packageManager
    private val prefs: SharedPreferences = this.ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getPinned(): MutableSet<String> =
        HashSet(prefs.getStringSet(KEY_PINNED, emptySet()) ?: emptySet())

    fun getHidden(): MutableSet<String> =
        HashSet(prefs.getStringSet(KEY_HIDDEN, emptySet()) ?: emptySet())

    fun isPinned(pkg: String): Boolean = getPinned().contains(pkg)

    fun setPinned(pkg: String, pinned: Boolean) {
        val set = getPinned()
        if (pinned) set.add(pkg) else set.remove(pkg)
        prefs.edit().putStringSet(KEY_PINNED, set).apply()
    }

    fun togglePin(pkg: String): Boolean {
        val next = !isPinned(pkg)
        setPinned(pkg, next)
        return next
    }

    fun hideApp(pkg: String) {
        val set = getHidden()
        set.add(pkg)
        prefs.edit().putStringSet(KEY_HIDDEN, set).apply()
    }

    fun unhideAll() {
        prefs.edit().remove(KEY_HIDDEN).apply()
    }

    fun getLastOpened(pkg: String): Long = prefs.getLong(KEY_LAST_OPEN_PREFIX + pkg, 0L)

    fun recordOpened(pkg: String) {
        prefs.edit().putLong(KEY_LAST_OPEN_PREFIX + pkg, System.currentTimeMillis()).apply()
    }

    fun getAutoBootPackage(): String = prefs.getString(KEY_AUTO_BOOT_PKG, "") ?: ""

    fun isAutoBoot(pkg: String): Boolean = getAutoBootPackage() == pkg

    fun setAutoBoot(pkg: String, enabled: Boolean) {
        val target = if (enabled) pkg else if (isAutoBoot(pkg)) "" else getAutoBootPackage()
        prefs.edit().putString(KEY_AUTO_BOOT_PKG, target).apply()
    }

    fun isAutoTrimEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_TRIM_RAM, true)

    fun setAutoTrimEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_TRIM_RAM, enabled).apply()
    }

    fun consumeAutoBootPackageIfReady(): String? {
        if (sessionBootHandled) return null
        sessionBootHandled = true
        val pkg = getAutoBootPackage()
        return if (pkg.isNotEmpty()) pkg else null
    }

    /** Ultra-lightweight packageName -> label map (zero icon/banner decode, for RAM Monitor). */
    fun loadAppLabels(): Map<String, String> {
        val merged = LinkedHashMap<String, ResolveInfo>()
        collectByCategory(Intent.CATEGORY_LEANBACK_LAUNCHER, merged)
        collectByCategory(Intent.CATEGORY_LAUNCHER, merged)
        val labels = HashMap<String, String>(merged.size)
        for ((pkg, ri) in merged) {
            val raw = try { ri.loadLabel(pm).toString().trim() } catch (_: Throwable) { "" }
            labels[pkg] = if (raw.isNotEmpty()) raw else pkg
        }
        return labels
    }

    fun loadApps(includeHidden: Boolean = false): List<AppEntry> {
        val pinned = getPinned()
        val hidden = getHidden()
        val selfPkg = ctx.packageName

        val merged = LinkedHashMap<String, ResolveInfo>()
        collectByCategory(Intent.CATEGORY_LEANBACK_LAUNCHER, merged)
        collectByCategory(Intent.CATEGORY_LAUNCHER, merged)

        val result = ArrayList<AppEntry>(merged.size)
        for ((pkg, ri) in merged) {
            if (pkg == selfPkg) continue
            if (!includeHidden && hidden.contains(pkg)) continue
            result.add(buildEntry(pkg, ri, pinned.contains(pkg)))
        }

        result.sortWith(Comparator { a, b ->
            if (a.isPinned != b.isPinned) if (a.isPinned) -1 else 1
            else a.label.compareTo(b.label, ignoreCase = true)
        })
        return result
    }

    fun loadSingleApp(pkg: String): AppEntry? {
        val merged = LinkedHashMap<String, ResolveInfo>()
        collectByCategory(Intent.CATEGORY_LEANBACK_LAUNCHER, merged)
        collectByCategory(Intent.CATEGORY_LAUNCHER, merged)
        val ri = merged[pkg] ?: return null
        return buildEntry(pkg, ri, isPinned(pkg))
    }

    @Suppress("DEPRECATION")
    private fun buildEntry(pkg: String, ri: ResolveInfo, pinned: Boolean): AppEntry {
        val rawLabel = try { ri.loadLabel(pm).toString().trim() } catch (_: Throwable) { "" }
        val label = if (rawLabel.isNotEmpty()) rawLabel else pkg

        var version = "1.0"
        var versionCode = 0L
        var updated = 0L
        try {
            val pi = pm.getPackageInfo(pkg, 0)
            val vn = pi.versionName
            if (!vn.isNullOrEmpty()) version = vn
            versionCode = pi.versionCode.toLong()
            updated = pi.lastUpdateTime
        } catch (_: Throwable) {}

        val isSys = (ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val category = inferCategory(pkg, label, isSys)
        val source = if (isSys) {
            AexLang.t("System Pre-installed", "Aplikasi Sistem")
        } else {
            val installer = try { pm.getInstallerPackageName(pkg) } catch (_: Throwable) { null }
            if (installer.isNullOrEmpty()) AexLang.t("Local Sideload (APK)", "Sideload Lokal (APK)")
            else installer
        }

        return AppEntry(
            packageName = pkg,
            activityName = ri.activityInfo.name,
            label = label,
            versionName = version,
            versionCode = versionCode,
            lastUpdateTime = updated,
            lastOpenedTime = getLastOpened(pkg),
            categoryLabel = category,
            sourceLabel = source,
            isSystemApp = isSys,
            isPinned = pinned
        )
    }

    private fun inferCategory(pkg: String, label: String, isSys: Boolean): String {
        val hay = "$pkg $label".lowercase()
        return when {
            hay.contains("youtube") || hay.contains("tube") || hay.contains("smarttube") ->
                AexLang.t("Video & Streaming", "Video & Streaming")
            hay.contains("iptv") || hay.contains("tivimate") || hay.contains("kltra") || hay.contains("ott") ->
                AexLang.t("IPTV & Live TV", "IPTV & Siaran Langsung")
            hay.contains("browser") || hay.contains("tvbro") || hay.contains("chrome") ->
                AexLang.t("TV Web Browser", "Browser Web TV")
            hay.contains("vlc") || hay.contains("kodi") || hay.contains("mxtech") || hay.contains("player") ->
                AexLang.t("Media Player", "Pemutar Media")
            hay.contains("settings") ->
                AexLang.t("System Configuration", "Pengaturan Sistem")
            hay.contains("file") || hay.contains("send") || hay.contains("transfer") ->
                AexLang.t("Local Utility", "Utilitas Lokal")
            isSys -> AexLang.t("System App", "Aplikasi Sistem")
            else -> AexLang.t("TV Application", "Aplikasi TV")
        }
    }

    private fun collectByCategory(category: String, out: MutableMap<String, ResolveInfo>) {
        val q = Intent(Intent.ACTION_MAIN).apply { addCategory(category) }
        val list = pm.queryIntentActivities(q, 0)
        for (ri in list) {
            val ai = ri?.activityInfo ?: continue
            if (!out.containsKey(ai.packageName)) {
                out[ai.packageName] = ri
            }
        }
    }

    fun launchApp(entry: AppEntry): Boolean {
        val ok = launchPackage(entry.packageName, entry.activityName)
        if (ok) recordOpened(entry.packageName)
        return ok
    }

    fun launchPackage(pkg: String, activityName: String? = null): Boolean {
        if (!activityName.isNullOrEmpty()) {
            try {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    component = ComponentName(pkg, activityName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
                ctx.startActivity(intent)
                recordOpened(pkg)
                return true
            } catch (_: Throwable) {}
        }
        return try {
            val fallback = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(fallback)
                recordOpened(pkg)
                true
            } else false
        } catch (_: Throwable) {
            false
        }
    }

    fun openStbSettings() {
        val targets = arrayOf(
            arrayOf("com.aex.tv.settings", "com.aex.tv.settings.SettingsActivity"),
            arrayOf("com.zte.iptvclient.android.settings", "com.zte.iptvclient.android.settings.activity.MainActivity")
        )
        for (t in targets) {
            try {
                val i = Intent().apply {
                    component = ComponentName(t[0], t[1])
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(i)
                return
            } catch (_: Throwable) {}
        }
        try {
            ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Throwable) {}
    }
}
