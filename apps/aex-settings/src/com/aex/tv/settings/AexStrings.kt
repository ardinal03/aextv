package com.aex.tv.settings

import android.content.Context
import android.content.Intent
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Bilingual EN (primary) / ID (default on STB) live-synced via persist.sys.aex_lang. */
object AexStrings {
    const val ACTION_LANG_CHANGED = "com.aex.tv.ACTION_LANGUAGE_CHANGED"
    private var cachedLang: String? = null

    private val sysPropGet: Method? by lazy {
        try {
            Class.forName("android.os.SystemProperties")
                .getMethod("get", String::class.java, String::class.java)
        } catch (_: Throwable) {
            null
        }
    }

    fun refresh() {
        cachedLang = null
    }

    fun getLang(): String {
        cachedLang?.let { return it }
        val prop = getSystemProp("persist.sys.aex_lang")
        val resolved = if (prop.equals("en", ignoreCase = true)) "en" else "id"
        cachedLang = resolved
        return resolved
    }

    fun isIndonesian(): Boolean = getLang() == "id"

    fun setLang(ctx: Context, lang: String, onDone: (() -> Unit)? = null) {
        val shortLang = if (lang.equals("en", ignoreCase = true)) "en" else "id"
        cachedLang = shortLang
        val locale = if (shortLang == "en") "en-US" else "id-ID"
        val country = if (shortLang == "en") "US" else "ID"
        val appCtx = ctx.applicationContext
        val cmd = "setprop persist.sys.aex_lang $shortLang" +
            "; setprop persist.sys.locale $locale" +
            "; setprop persist.sys.language $shortLang" +
            "; setprop persist.sys.country $country"
        RootShell.execAsync(cmd) { _, _ ->
            try {
                appCtx.sendBroadcast(Intent(ACTION_LANG_CHANGED).putExtra("lang", shortLang))
            } catch (_: Throwable) {}
            if (RootShell.isUiAlive(ctx)) onDone?.invoke()
        }
    }

    fun t(en: String, id: String): String = if (isIndonesian()) id else en

    fun formatClock(now: Date = Date()): String = SimpleDateFormat("HH:mm", Locale.US).format(now)

    @Suppress("DEPRECATION")
    fun formatFullDate(now: Date = Date()): String {
        val loc = if (isIndonesian()) Locale("id", "ID") else Locale.US
        val pat = if (isIndonesian()) "EEEE, d MMMM" else "EEEE, MMMM d"
        return SimpleDateFormat(pat, loc).format(now)
    }

    fun getSystemProp(key: String): String {
        sysPropGet?.let { m ->
            try {
                return (m.invoke(null, key, "") as? String)?.trim() ?: ""
            } catch (_: Throwable) {}
        }
        var p: Process? = null
        return try {
            p = ProcessBuilder("getprop", key).redirectErrorStream(true).start()
            val line = BufferedReader(InputStreamReader(p.inputStream)).use { it.readLine() }
            p.waitFor()
            line?.trim() ?: ""
        } catch (_: Throwable) {
            ""
        } finally {
            p?.destroy()
        }
    }
}
