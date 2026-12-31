package com.aex.tv.launcher

import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Strict bilingual EN (primary) / ID (default on STB) helper using zero-fork SystemProperties reflection. */
object AexLang {
    const val ACTION_LANG_CHANGED = "com.aex.tv.ACTION_LANGUAGE_CHANGED"
    @Volatile
    private var cached: String? = null

    private val sysPropGet by lazy {
        try {
            Class.forName("android.os.SystemProperties")
                .getMethod("get", String::class.java, String::class.java)
        } catch (_: Throwable) {
            null
        }
    }

    fun refresh() {
        cached = null
    }

    fun isIndonesian(): Boolean {
        cached?.let { return it == "id" }
        val prop = readProp("persist.sys.aex_lang")
        val resolved = if (prop.equals("en", ignoreCase = true)) "en" else "id"
        cached = resolved
        return resolved == "id"
    }

    fun t(en: String, id: String): String = if (isIndonesian()) id else en

    @Suppress("DEPRECATION")
    fun locale(): Locale = if (isIndonesian()) Locale("id", "ID") else Locale.US

    fun formatFullDate(now: Date = Date()): String {
        val pattern = if (isIndonesian()) "EEEE, d MMMM" else "EEEE, MMMM d"
        return SimpleDateFormat(pattern, locale()).format(now)
    }

    fun formatClock(now: Date = Date()): String =
        SimpleDateFormat("HH:mm", Locale.US).format(now)

    fun formatDateWithYear(epochMs: Long): String {
        if (epochMs <= 0L) return "--"
        val pattern = if (isIndonesian()) "d MMMM yyyy" else "MMMM d, yyyy"
        return SimpleDateFormat(pattern, locale()).format(Date(epochMs))
    }

    fun formatLastOpened(epochMs: Long): String {
        if (epochMs <= 0L) return t("Not opened yet", "Belum pernah dibuka")
        val calNow = Calendar.getInstance()
        val calThen = Calendar.getInstance().apply { timeInMillis = epochMs }
        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMs))
        val sameYear = calNow.get(Calendar.YEAR) == calThen.get(Calendar.YEAR)
        val dayDiff = calNow.get(Calendar.DAY_OF_YEAR) - calThen.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> t("Last opened: Today, $time", "Terakhir dibuka: Hari ini, $time")
            sameYear && dayDiff == 1 -> t("Last opened: Yesterday, $time", "Terakhir dibuka: Kemarin, $time")
            else -> {
                val datePart = SimpleDateFormat(if (isIndonesian()) "d MMMM" else "MMM d", locale()).format(Date(epochMs))
                t("Last opened: $datePart, $time", "Terakhir dibuka: $datePart, $time")
            }
        }
    }

    private fun readProp(key: String): String {
        val m = sysPropGet
        if (m != null) {
            try {
                val v = m.invoke(null, key, "") as? String
                if (v != null) return v.trim()
            } catch (_: Throwable) {}
        }
        var p: Process? = null
        return try {
            p = ProcessBuilder("getprop", key).redirectErrorStream(true).start()
            BufferedReader(InputStreamReader(p.inputStream)).use { it.readLine()?.trim() ?: "" }
        } catch (_: Throwable) {
            ""
        } finally {
            p?.destroy()
        }
    }
}
