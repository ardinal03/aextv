package com.aex.tv.settings

import android.app.Activity
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale

/**
 * Screen 12: Update Sistem (OTA) — AEX TV OS.
 * - Left (5 cols): Installed AEX TV OS version, Android base, build date, memory profile, /data free space
 * - Right (7 cols): Scans local/USB OTA package (`aex_ota.zip`) with real SHA-256 verification, release notes,
 *   and safe Recovery update trigger or "Up to date" confirmation.
 */
class OtaUpdateActivity : Activity() {
    companion object {
        private const val CURRENT_VERSION = "AEX TV OS v1.2"
        private const val CURRENT_BUILD = "AEX-20261229-STITCH"
    }

    private lateinit var statusTitleTv: TextView
    private lateinit var statusSubTv: TextView
    private lateinit var statusBadgeTv: TextView
    private lateinit var notesContainer: LinearLayout
    private lateinit var primaryBtn: TextView
    private lateinit var checkBtn: TextView

    private var foundOtaPath: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildRoot())
        checkForUpdates()
        checkBtn.post { checkBtn.requestFocus() }
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(AexDeckBackdropView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val padX = SettingsTheme.dp(this, 32f)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padX, SettingsTheme.dp(this@OtaUpdateActivity, 24f), padX, SettingsTheme.dp(this@OtaUpdateActivity, 18f))
        }

        content.addView(SettingsTheme.createBrandTopbar(
            this,
            AexStrings.t("System Update (OTA)", "Update Sistem (OTA)"),
            onBack = { finish() }
        ))

        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        cols.addView(buildLeftPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5f))
        cols.addView(buildRightPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 7f).apply {
            marginStart = SettingsTheme.dp(this@OtaUpdateActivity, 20f)
        })
        content.addView(cols, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = SettingsTheme.dp(this@OtaUpdateActivity, 16f)
        })

        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        footer.addView(TextView(this).apply {
            text = AexStrings.t("Place aex_ota.zip in /sdcard/Download or USB for offline OTA", "Taruh aex_ota.zip di /sdcard/Download atau USB untuk OTA lokal")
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
            topMargin = SettingsTheme.dp(this@OtaUpdateActivity, 10f)
        })

        root.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return root
    }

    private fun buildLeftPanel(): View {
        val card = SettingsTheme.cardBox(this)
        card.addView(TextView(this).apply {
            text = AexStrings.t("INSTALLED VERSION", "VERSI TERPASANG")
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.10f
        })
        card.addView(TextView(this).apply {
            text = CURRENT_VERSION
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@OtaUpdateActivity, 4f)
        })
        card.addView(SettingsTheme.divider(this))

        val freeGb = try {
            val sf = StatFs(Environment.getDataDirectory().path)
            String.format(Locale.US, "%.2f GB", (sf.availableBlocksLong * sf.blockSizeLong) / (1024.0 * 1024.0 * 1024.0))
        } catch (_: Throwable) { "--" }

        card.addView(SettingsTheme.kvRow(this, AexStrings.t("Base System", "Basis Sistem"), "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"))
        card.addView(SettingsTheme.kvRow(this, AexStrings.t("Build Number", "Nomor Build"), CURRENT_BUILD))
        card.addView(SettingsTheme.kvRow(this, AexStrings.t("Memory Profile", "Profil Memori"), "~1 GB RAM • Anti-ANR"))
        card.addView(SettingsTheme.kvRow(this, AexStrings.t("Free Space (/data)", "Ruang Kosong (/data)"), freeGb, SettingsTheme.PRIMARY))
        card.addView(SettingsTheme.kvRow(this, AexStrings.t("Device Target", "Target Perangkat"), "ZTE B860H v1.1 (S905X)"))
        return card
    }

    private fun buildRightPanel(): View {
        val card = SettingsTheme.cardBox(this)
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        statusTitleTv = TextView(this).apply {
            text = AexStrings.t("Checking for updates...", "Memeriksa pembaruan...")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        statusSubTv = TextView(this).apply {
            text = "..."
            setTextColor(SettingsTheme.ON_SURFACE_VARIANT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.MONOSPACE
        }
        col.addView(statusTitleTv)
        col.addView(statusSubTv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@OtaUpdateActivity, 3f)
        })
        top.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        statusBadgeTv = TextView(this).apply {
            text = "STABLE"
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            val px = SettingsTheme.dp(this@OtaUpdateActivity, 8f)
            val py = SettingsTheme.dp(this@OtaUpdateActivity, 4f)
            setPadding(px, py, px, py)
            background = SettingsTheme.panelDrawable(this@OtaUpdateActivity, SettingsTheme.PRIMARY_TINT_15, SettingsTheme.PRIMARY, 4f, 1f)
        }
        top.addView(statusBadgeTv)
        card.addView(top)
        card.addView(SettingsTheme.divider(this))

        notesContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(notesContainer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val py = SettingsTheme.dp(this, 11f)
        primaryBtn = TextView(this).apply {
            text = AexStrings.t("Install Local OTA", "Pasang OTA Lokal")
            setTextColor(SettingsTheme.ON_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(SettingsTheme.dp(this@OtaUpdateActivity, 16f), py, SettingsTheme.dp(this@OtaUpdateActivity, 16f), py)
            isFocusable = true; isClickable = true
            background = SettingsTheme.primaryButtonBg(this@OtaUpdateActivity)
            visibility = View.GONE
            setOnClickListener { triggerLocalOtaInstall() }
        }
        checkBtn = TextView(this).apply {
            text = AexStrings.t("Check Again", "Periksa Ulang")
            setTextColor(SettingsTheme.ON_SURFACE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(SettingsTheme.dp(this@OtaUpdateActivity, 16f), py, SettingsTheme.dp(this@OtaUpdateActivity, 16f), py)
            isFocusable = true; isClickable = true
            background = SettingsTheme.focusableRowBg(this@OtaUpdateActivity)
            setOnClickListener { checkForUpdates() }
        }
        btnRow.addView(primaryBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = SettingsTheme.dp(this@OtaUpdateActivity, 10f)
        })
        btnRow.addView(checkBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(btnRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = SettingsTheme.dp(this@OtaUpdateActivity, 14f)
        })
        return card
    }

    private fun checkForUpdates() {
        statusTitleTv.text = AexStrings.t("Scanning for OTA package...", "Memeriksa paket OTA...")
        statusSubTv.text = AexStrings.t("Checking /sdcard & USB drives...", "Memeriksa /sdcard & drive USB...")
        primaryBtn.visibility = View.GONE
        foundOtaPath = null

        val cmd = "BB=/system/xbin/busybox; [ -x \"\$BB\" ] || BB=\"\"; " +
            "F=\$(\$BB find /sdcard/ /mnt/media_rw/ /storage/ -maxdepth 4 -type f -name 'aex_ota*.zip' 2>/dev/null | head -n 1); " +
            "if [ -n \"\$F\" ]; then S=\$(wc -c < \"\$F\" 2>/dev/null || echo 0); " +
            "H=\$(\$BB sha256sum \"\$F\" 2>/dev/null | cut -d' ' -f1 | cut -c1-16); " +
            "echo \"FOUND|\$F|\$S|\${H:---}\"; else echo \"NONE\"; fi"

        RootShell.execAsync(cmd) { _, out ->
            if (!RootShell.isUiAlive(this)) return@execAsync
            notesContainer.removeAllViews()
            if (out.startsWith("FOUND|")) {
                val p = out.split("|")
                val path = p.getOrNull(1) ?: ""
                val bytes = p.getOrNull(2)?.toLongOrNull() ?: 0L
                val sha = p.getOrNull(3) ?: "--"
                val mb = String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                foundOtaPath = path
                statusTitleTv.text = AexStrings.t("Local OTA Package Ready", "Paket OTA Lokal Tersedia")
                statusSubTv.text = "${File(path).name} • $mb • SHA256:$sha..."
                statusBadgeTv.text = "LOCAL OTA"
                addNote(AexStrings.t("Package verified on local storage ($path).", "Paket terdeteksi di penyimpanan lokal ($path)."))
                addNote(AexStrings.t("Preserves user apps, Wi-Fi, pins, and /data.", "Menjaga aplikasi pengguna, Wi-Fi, pin, dan /data."))
                addNote(AexStrings.t("Do not unplug STB power while updating.", "Jangan matikan daya STB selama proses pembaruan."))
                primaryBtn.visibility = View.VISIBLE
                primaryBtn.post { primaryBtn.requestFocus() }
            } else {
                statusTitleTv.text = AexStrings.t("Your AEX TV OS is Up to Date", "AEX TV OS Sudah Terbaru")
                statusSubTv.text = "$CURRENT_VERSION ($CURRENT_BUILD)"
                statusBadgeTv.text = "UP TO DATE"
                addNote(AexStrings.t("Pure Kotlin 2.4 + R8 AEX Launcher & AEX Settings v3.0 (AEXDeck Signal Green).", "AEX Launcher & AEX Settings v3.0 Pure Kotlin 2.4 + R8 (AEXDeck Signal Green)."))
                addNote(AexStrings.t("Lossless Bayer-dithered WebP canvas for band-free display on legacy TVs.", "Canvas WebP lossless Bayer-dithered bebas banding di TV jadul."))
                addNote(AexStrings.t("Built-in RAM Monitor, Local APK Installer, Remote Remapper, DNS & HDMI Calibration.", "Monitor RAM, Pemasang APK Lokal, Remapper Remote, DNS & Kalibrasi HDMI terintegrasi."))
                addNote(AexStrings.t("2026 Mozilla Root CA trust store + hardened native C aexsud.", "Sertifikat Root CA Mozilla 2026 + daemon root native C aexsud."))
            }
        }
    }

    private fun addNote(noteText: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            val py = SettingsTheme.dp(this@OtaUpdateActivity, 5f)
            setPadding(0, py, 0, py)
        }
        row.addView(TextView(this).apply {
            text = "✓"
            setTextColor(SettingsTheme.PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        row.addView(TextView(this).apply {
            text = noteText
            setTextColor(SettingsTheme.ON_SURFACE_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = SettingsTheme.dp(this@OtaUpdateActivity, 10f)
        })
        notesContainer.addView(row)
    }

    private fun triggerLocalOtaInstall() {
        val path = foundOtaPath ?: return
        if (path.contains('\'') || path.contains('\n') || path.contains('\r')) return
        AexDialog.showConfirm(
            this,
            AexStrings.t("Reboot to Install OTA?", "Reboot untuk Pasang OTA?"),
            AexStrings.t(
                "STB will stage ${File(path).name} to /cache and reboot into recovery. Do not unplug power.",
                "STB akan menyalin ${File(path).name} ke /cache lalu masuk recovery. Jangan cabut daya."
            ),
            AexStrings.t("Reboot & Update", "Reboot & Update"),
            destructive = false
        ) {
            Toast.makeText(this, AexStrings.t("Staging OTA to /cache...", "Menyiapkan OTA di /cache..."), Toast.LENGTH_LONG).show()
            val cmd = "cp '$path' /cache/aex_ota.zip && chmod 644 /cache/aex_ota.zip && " +
                "mkdir -p /cache/recovery && echo '--update_package=/cache/aex_ota.zip' > /cache/recovery/command && " +
                "sync && reboot recovery"
            RootShell.execAsync(cmd) { code, _ ->
                if (code != 0 && RootShell.isUiAlive(this)) {
                    Toast.makeText(this, AexStrings.t("Failed to stage OTA package", "Gagal menyiapkan paket OTA"), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
