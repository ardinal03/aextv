package com.aex.tv.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.Toast
import java.io.BufferedReader
import java.io.FileReader

/** Stitch Display & Sound tab: links to HDMI Calibration sub-screen, Live Overscan, HDMI-CEC & Nav Sounds. */
class DisplaySection(private val ctx: Context, private val onRefresh: () -> Unit) {
    companion object {
        fun readFirstLine(path: String, fallback: String): String {
            return try {
                BufferedReader(FileReader(path)).use { br ->
                    val line = br.readLine()?.trim()
                    if (!line.isNullOrEmpty()) line else fallback
                }
            } catch (_: Throwable) {
                fallback
            }
        }

        fun defaultAxisForMode(mode: String): String = when {
            mode.startsWith("720") -> "0 0 1279 719"
            mode.startsWith("2160") -> "0 0 3839 2159"
            mode.startsWith("576") -> "0 0 719 575"
            mode.startsWith("480") -> "0 0 719 479"
            else -> "0 0 1919 1079"
        }
    }

    fun getSidebarSummary(): String {
        val mode = readFirstLine("/sys/class/display/mode", "1080p60hz").uppercase()
        return "$mode • HDMI"
    }

    fun render(container: LinearLayout) {
        container.addView(SettingsTheme.sectionTitle(ctx, AexStrings.t("Display & Sound", "Tampilan & Suara")))
        container.addView(SettingsTheme.sectionSubtitle(ctx, AexStrings.t(
            "HDMI output resolution, TV overscan calibration, HDMI-CEC, and system sounds.",
            "Resolusi HDMI, kalibrasi tepi layar TV (overscan), kontrol HDMI-CEC, dan suara."
        )))

        val curMode = readFirstLine("/sys/class/display/mode", "1080p60hz")
        val curAxis = readFirstLine("/sys/class/graphics/fb0/window_axis", defaultAxisForMode(curMode))

        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Resolution & Screen Calibration (Overscan)", "Resolusi & Kalibrasi Layar (Overscan)"),
            subtitle = AexStrings.t("Adjust TV safe edges & Amlogic HDMI output mode", "Atur batas tepi TV & resolusi output HDMI"),
            value = curMode.uppercase(),
            valueColor = SettingsTheme.PRIMARY,
            showChevron = true,
            leadingIcon = SettingsIcons.tv(SettingsTheme.PRIMARY)
        ) {
            ctx.startActivity(Intent(ctx, HdmiCalibrationActivity::class.java))
        })

        container.addView(SettingsTheme.actionRow(
            ctx = ctx,
            title = AexStrings.t("Live Full-Screen Overscan Guide", "Skala Layar Penuh Langsung"),
            subtitle = AexStrings.t("Match green corner brackets directly to your TV edges", "Paskan siku hijau langsung ke tepi layar TV") + " • $curAxis",
            showChevron = true
        ) {
            OverscanOverlay.show(ctx, curMode, curAxis, onRefresh)
        })

        container.addView(SettingsTheme.groupHeader(ctx, AexStrings.t("HDMI & Audio", "HDMI & Suara")))

        val cecOn = try {
            Settings.Global.getInt(ctx.contentResolver, "hdmi_control_enabled", 1) == 1
        } catch (_: Throwable) { true }

        container.addView(SettingsTheme.toggleRow(
            ctx,
            "HDMI-CEC",
            AexStrings.t("Auto power TV on/off together with STB", "Nyalakan dan matikan TV otomatis bersama STB"),
            cecOn
        ) {
            val next = if (cecOn) 0 else 1
            RootShell.execAsync("settings put global hdmi_control_enabled $next") { _, _ ->
                if (!RootShell.isUiAlive(ctx)) return@execAsync
                Toast.makeText(ctx, if (next == 1) "HDMI-CEC ON" else "HDMI-CEC OFF", Toast.LENGTH_SHORT).show()
                onRefresh()
            }
        })

        val navSoundOn = try {
            Settings.System.getInt(ctx.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 0) == 1
        } catch (_: Throwable) { false }

        container.addView(SettingsTheme.toggleRow(
            ctx,
            AexStrings.t("System Navigation Sounds", "Suara Navigasi Sistem"),
            AexStrings.t("Subtle click sound when moving D-Pad focus", "Efek bunyi klik saat berpindah fokus D-Pad"),
            navSoundOn
        ) {
            val next = if (navSoundOn) 0 else 1
            RootShell.execAsync("settings put system sound_effects_enabled $next") { _, _ ->
                if (!RootShell.isUiAlive(ctx)) return@execAsync
                onRefresh()
            }
        })
    }
}
