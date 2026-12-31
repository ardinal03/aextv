package com.aex.tv.launcher

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.io.InputStreamReader
import java.util.Locale

/** Hardened real-hardware telemetry & AEX Root (aexsu) execution helpers (deadlock-free, strict validation). */
object SystemStats {
    private val SAFE_PKG_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    private const val BUSYBOX = "/system/xbin/busybox"

    data class NetStatus(
        val online: Boolean,
        val isEthernet: Boolean,
        val bars: Int,
        val title: String
    )

    data class RamSnapshot(
        val totalMb: Int,
        val usedMb: Int,
        val availMb: Int,
        val zramUsedMb: Int,
        val zramTotalMb: Int,
        val usedPercent: Int,
        val socTempC: Int
    )

    data class RunningAppProc(
        val packageName: String,
        val label: String,
        val rssMb: Int,
        val isProtected: Boolean
    )

    data class AppStorageInfo(
        val apkMb: Double,
        val dataMb: Double,
        val cacheMb: Double
    ) {
        val totalMb: Double get() = apkMb + dataMb + cacheMb
    }

    fun isSafePackage(pkg: String): Boolean =
        pkg.isNotEmpty() && pkg.length <= 128 && !pkg.contains("..") && SAFE_PKG_REGEX.matches(pkg)

    @Suppress("DEPRECATION")
    fun getNetwork(ctx: Context): NetStatus {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val ni = cm?.activeNetworkInfo
            if (ni != null && ni.isConnected) {
                when (ni.type) {
                    ConnectivityManager.TYPE_WIFI -> {
                        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                        val wi = wm?.connectionInfo
                        val rssi = wi?.rssi ?: -65
                        val level = WifiManager.calculateSignalLevel(rssi, 4) + 1
                        val rawSsid = wi?.ssid?.replace("\"", "")?.trim() ?: ""
                        val name = if (rawSsid.isNotEmpty() && !rawSsid.equals("<unknown ssid>", true)) rawSsid else "Wi-Fi"
                        NetStatus(true, false, level.coerceIn(1, 4), name)
                    }
                    ConnectivityManager.TYPE_ETHERNET -> NetStatus(true, true, 4, "Ethernet")
                    else -> NetStatus(true, false, 4, "Online")
                }
            } else {
                NetStatus(false, false, 0, "Offline")
            }
        } catch (_: Throwable) {
            NetStatus(false, false, 0, "Offline")
        }
    }

    fun readRamSnapshot(ctx: Context): RamSnapshot {
        var totalKb = 0L; var availKb = 0L; var freeKb = 0L; var buffersKb = 0L; var cachedKb = 0L
        var swapTotalKb = 0L; var swapFreeKb = 0L

        try {
            BufferedReader(FileReader("/proc/meminfo")).use { br ->
                var line = br.readLine()
                while (line != null) {
                    when {
                        line.startsWith("MemTotal:") -> totalKb = parseKb(line)
                        line.startsWith("MemAvailable:") -> availKb = parseKb(line)
                        line.startsWith("MemFree:") -> freeKb = parseKb(line)
                        line.startsWith("Buffers:") -> buffersKb = parseKb(line)
                        line.startsWith("Cached:") -> cachedKb = parseKb(line)
                        line.startsWith("SwapTotal:") -> swapTotalKb = parseKb(line)
                        line.startsWith("SwapFree:") -> swapFreeKb = parseKb(line)
                    }
                    line = br.readLine()
                }
            }
        } catch (_: Throwable) {}

        if (totalKb <= 0L) {
            try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(mi)
                totalKb = mi.totalMem / 1024L
                availKb = mi.availMem / 1024L
            } catch (_: Throwable) {}
        }
        if (availKb <= 0L) availKb = freeKb + buffersKb + cachedKb

        val totalMb = Math.max(1, (totalKb / 1024L).toInt())
        val availMb = (availKb / 1024L).toInt().coerceIn(0, totalMb)
        val usedMb = (totalMb - availMb).coerceIn(0, totalMb)
        val pct = ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100)
        val zramTotalMb = (swapTotalKb / 1024L).toInt()
        val zramUsedMb = ((swapTotalKb - swapFreeKb).coerceAtLeast(0L) / 1024L).toInt()

        return RamSnapshot(totalMb, usedMb, availMb, zramUsedMb, zramTotalMb, pct, readSocTempC())
    }

    private fun readSocTempC(): Int {
        for (path in arrayOf("/sys/class/thermal/thermal_zone0/temp", "/sys/devices/virtual/thermal/thermal_zone0/temp")) {
            try {
                val raw = File(path).readText().trim().toIntOrNull() ?: continue
                return if (raw > 1000) raw / 1000 else raw
            } catch (_: Throwable) {}
        }
        return -1
    }

    /** Queries running user apps via `ps` using a lightweight packageName->label map (0 icon decode). */
    fun readRunningApps(ctx: Context, labelMap: Map<String, String>): List<RunningAppProc> {
        val selfPkg = ctx.packageName
        val protectedPkgs = setOf(selfPkg, "com.aex.tv.settings")

        val rssByPkg = LinkedHashMap<String, Int>()
        val out = runSuCapture("ps")
        if (out.isNotEmpty()) {
            for (line in out.lineSequence()) {
                val trimmed = line.trim()
                if (!trimmed.startsWith("u0_a")) continue
                val parts = trimmed.split(Regex("\\s+"))
                if (parts.size >= 9) {
                    val rssKb = parts[4].toLongOrNull() ?: continue
                    val procName = parts.last().substringBefore(":")
                    if (!procName.contains(".")) continue
                    if (procName == selfPkg || labelMap.containsKey(procName)) {
                        val mb = Math.max(1, (rssKb / 1024L).toInt())
                        val prev = rssByPkg[procName] ?: 0
                        if (mb > prev) rssByPkg[procName] = mb
                    }
                }
            }
        }

        if (!rssByPkg.containsKey(selfPkg)) {
            rssByPkg[selfPkg] = readSelfRssMb()
        }

        val killable = ArrayList<RunningAppProc>()
        val protectedList = ArrayList<RunningAppProc>()

        for ((pkg, mb) in rssByPkg) {
            val isProt = protectedPkgs.contains(pkg)
            val label = when (pkg) {
                selfPkg -> "AEX TV Launcher"
                "com.aex.tv.settings" -> "AEX Settings"
                else -> labelMap[pkg] ?: pkg
            }
            val item = RunningAppProc(pkg, label, mb, isProt)
            if (isProt) protectedList.add(item) else killable.add(item)
        }

        killable.sortByDescending { it.rssMb }
        protectedList.sortBy { if (it.packageName == selfPkg) 0 else 1 }
        return killable + protectedList
    }

    private fun readSelfRssMb(): Int {
        return try {
            val parts = File("/proc/self/statm").readText().trim().split(Regex("\\s+"))
            val pages = parts.getOrNull(1)?.toLongOrNull() ?: return 24
            Math.max(1, ((pages * 4L) / 1024L).toInt())
        } catch (_: Throwable) {
            24
        }
    }

    /** Computes APK, Data, and Cache sizes (MB) asynchronously using /system/xbin/busybox awk (Android 6 safe). */
    fun readAppStorage(ctx: Context, pkg: String): AppStorageInfo {
        if (!isSafePackage(pkg)) return AppStorageInfo(0.0, 0.0, 0.0)
        var apkKb = 0L
        try {
            val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
            val f = File(ai.sourceDir)
            if (f.exists()) apkKb = f.length() / 1024L
        } catch (_: Throwable) {}

        val cmd = "AWK=\"$BUSYBOX awk\"; [ -x $BUSYBOX ] || AWK=awk; " +
            "D=\$(du -sk /data/data/$pkg 2>/dev/null | \$AWK '{print \$1}'); " +
            "C=\$(du -sk /data/data/$pkg/cache /data/data/$pkg/code_cache /sdcard/Android/data/$pkg/cache 2>/dev/null | \$AWK '{s+=\$1} END {print s+0}'); " +
            "echo \"\${D:-0} \${C:-0}\""
        val raw = runSuCapture(cmd)
        val nums = raw.trim().split(Regex("\\s+"))
        val totalDataKb = nums.getOrNull(0)?.toLongOrNull() ?: 0L
        val cacheKb = nums.getOrNull(1)?.toLongOrNull() ?: 0L
        val userDataKb = (totalDataKb - cacheKb).coerceAtLeast(0L)

        return AppStorageInfo(apkKb / 1024.0, userDataKb / 1024.0, cacheKb / 1024.0)
    }

    fun formatMb(mb: Double): String = String.format(Locale.US, "%.1f MB", mb)

    fun forceStopApp(pkg: String): Boolean = isSafePackage(pkg) && runSuExitCode("am force-stop $pkg") == 0

    fun clearAppCache(pkg: String): Boolean = isSafePackage(pkg) && runSuExitCode(
        "rm -rf /data/data/$pkg/cache/* /data/data/$pkg/code_cache/* /sdcard/Android/data/$pkg/cache/*"
    ) == 0

    fun uninstallApp(pkg: String): Boolean = isSafePackage(pkg) && runSuExitCode("pm uninstall $pkg") == 0

    fun cleanRamNow(killPackages: List<String>): Int {
        val safeList = killPackages.filter { isSafePackage(it) && it != "com.aex.tv.launcher" && it != "com.aex.tv.settings" }
        val sb = StringBuilder()
        for (pkg in safeList) sb.append("am force-stop ").append(pkg).append("; ")
        sb.append("sync; echo 3 > /proc/sys/vm/drop_caches")
        runSuExitCode(sb.toString())
        return safeList.size
    }

    fun runSuAsync(cmd: String) {
        if (cmd.isEmpty()) return
        AexExecutors.submit(Runnable { runSuExitCode(cmd) })
    }

    /** Deadlock-free su execution: merges stderr into stdout and drains stream completely before waitFor(). */
    fun runSuExitCode(cmd: String): Int {
        var p: Process? = null
        return try {
            p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            BufferedReader(InputStreamReader(p.inputStream)).use { br ->
                while (br.readLine() != null) { /* drain */ }
            }
            p.waitFor()
        } catch (_: Throwable) {
            -1
        } finally {
            p?.destroy()
        }
    }

    fun runSuCapture(cmd: String): String {
        var p: Process? = null
        return try {
            p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            val out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }
            p.waitFor()
            out
        } catch (_: Throwable) {
            ""
        } finally {
            p?.destroy()
        }
    }

    private fun parseKb(line: String): Long =
        line.trim().split(Regex("\\s+")).getOrNull(1)?.toLongOrNull() ?: 0L
}
