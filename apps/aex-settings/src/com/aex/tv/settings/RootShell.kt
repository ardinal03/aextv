package com.aex.tv.settings

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors

/** Hardened non-blocking wrapper around native AEX Root (`su -c`) with strict input validators. */
object RootShell {
    private val MAIN = Handler(Looper.getMainLooper())
    private val IO_EXEC = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "aex-settings-io").apply { isDaemon = true }
    }
    private val PKG_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    private val MODE_REGEX = Regex("^(?:[0-9]{3,4}[ip][0-9]{2}hz(?:420)?|(?:480|576)cvbs)$")
    private val TZ_REGEX = Regex("^[A-Za-z0-9_/+\\-]{2,64}$")
    private val AXIS_REGEX = Regex("^[0-9]{1,4} [0-9]{1,4} [0-9]{1,4} [0-9]{1,4}$")
    private val IPV4_REGEX = Regex("^(?:[0-9]{1,3}\\.){3}[0-9]{1,3}$")

    fun submitIo(block: () -> Unit) {
        IO_EXEC.execute(block)
    }

    fun postMain(block: () -> Unit) {
        MAIN.post(block)
    }

    fun isValidPackageName(pkg: String?): Boolean =
        pkg != null && pkg.length <= 128 && !pkg.contains("..") && PKG_REGEX.matches(pkg)

    fun isValidDisplayMode(mode: String?): Boolean =
        mode != null && MODE_REGEX.matches(mode)

    fun isValidTimezone(tz: String?): Boolean =
        tz != null && !tz.contains("..") && TZ_REGEX.matches(tz)

    fun isValidAxis(axis: String?): Boolean =
        axis != null && AXIS_REGEX.matches(axis)

    fun isValidIpv4(ip: String?): Boolean =
        ip != null && IPV4_REGEX.matches(ip)

    fun isUiAlive(ctx: Context?): Boolean {
        if (ctx is Activity) {
            return !ctx.isFinishing && !ctx.isDestroyed
        }
        return ctx != null
    }

    fun execSync(cmd: String?): String {
        if (cmd.isNullOrEmpty()) return ""
        var p: Process? = null
        return try {
            p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            val out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }
            p.waitFor()
            out.trim()
        } catch (_: Throwable) {
            ""
        } finally {
            p?.destroy()
        }
    }

    fun execAsync(cmd: String?, cb: ((Int, String) -> Unit)? = null) {
        if (cmd.isNullOrEmpty()) {
            cb?.let { MAIN.post { it(-1, "") } }
            return
        }
        IO_EXEC.execute {
            var code = -1
            var out = ""
            var p: Process? = null
            try {
                p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
                out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }.trim()
                code = p.waitFor()
            } catch (_: Throwable) {
            } finally {
                p?.destroy()
            }
            cb?.let { callback -> MAIN.post { callback(code, out) } }
        }
    }
}
