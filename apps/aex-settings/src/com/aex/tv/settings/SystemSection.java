package com.aex.tv.settings;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;

/**
 * AEX Settings v2.0 — System Section:
 * - Instant live Timezone update (`setprop` + `service call alarm 3` + `TIMEZONE_CHANGED`)
 * - Persistent ADB Wi-Fi visual toggle switch
 * - Live bilingual EN/ID switch, AEX Root policy, Power controls & Legacy fallback
 * - 100% Custom AEX Midnight Modals
 */
public final class SystemSection {
    private final Context ctx;
    private final Runnable onRefresh;
    private final Runnable onLanguageChanged;

    public SystemSection(Context ctx, Runnable onRefresh, Runnable onLanguageChanged) {
        this.ctx = ctx;
        this.onRefresh = onRefresh;
        this.onLanguageChanged = onLanguageChanged;
    }

    public void render(LinearLayout container) {
        container.addView(SettingsTheme.sectionTitle(ctx,
                AexStrings.t("System", "Sistem")));
        container.addView(SettingsTheme.sectionSubtitle(ctx,
                AexStrings.t("Language, timezone, developer ADB, built-in AEX Root, and power controls.",
                        "Bahasa, zona waktu, ADB Wi-Fi, AEX Root bawaan, dan kontrol daya.")));

        final boolean isId = AexStrings.isIndonesian();
        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Language", "Bahasa"),
                AexStrings.t("Applies immediately to AEX Settings and AEX Launcher",
                        "Langsung berlaku ke AEX Settings dan AEX Launcher"),
                isId ? "INDONESIA" : "ENGLISH",
                SettingsTheme.ACCENT_CYAN,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        AexStrings.setLang(ctx, isId ? "en" : "id", onLanguageChanged);
                    }
                }));

        container.addView(SettingsTheme.divider(ctx));

        final String curTz = AexStrings.getSystemProp("persist.sys.timezone");
        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Timezone", "Zona Waktu"),
                AexStrings.t("Updates system clock immediately without reboot",
                        "Memperbarui jam sistem langsung tanpa restart"),
                curTz.isEmpty() ? "Asia/Jakarta" : curTz,
                SettingsTheme.ACCENT_BLUE,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showTimezonePicker(curTz.isEmpty() ? "Asia/Jakarta" : curTz);
                    }
                }));

        container.addView(SettingsTheme.divider(ctx));

        String adbPort = AexStrings.getSystemProp("service.adb.tcp.port");
        final boolean adbOn = "5555".equals(adbPort);
        container.addView(SettingsTheme.toggleRow(
                ctx,
                "ADB Wi-Fi",
                adbOn ? AexStrings.t("Listening on port 5555 for wireless debugging",
                        "Aktif di port 5555 untuk koneksi ADB nirkabel")
                        : AexStrings.t("Disabled", "Nonaktif"),
                adbOn,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        final String nextPort = adbOn ? "-1" : "5555";
                        final String persistFlag = adbOn ? "0" : "1";
                        String cmd = "mkdir -p /data/misc/aexsu"
                                + " && echo " + persistFlag + " > /data/misc/aexsu/adb_wifi"
                                + " && chmod 644 /data/misc/aexsu/adb_wifi"
                                + "; setprop service.adb.tcp.port " + nextPort
                                + "; stop adbd; start adbd";
                        RootShell.execAsync(cmd, new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                if (!RootShell.isUiAlive(ctx)) return;
                                Toast.makeText(ctx,
                                        adbOn ? AexStrings.t("ADB Wi-Fi disabled", "ADB Wi-Fi dimatikan")
                                                : AexStrings.t("ADB Wi-Fi enabled (:5555)", "ADB Wi-Fi aktif (:5555)"),
                                        Toast.LENGTH_SHORT).show();
                                onRefresh.run();
                            }
                        });
                    }
                }));

        container.addView(SettingsTheme.divider(ctx));

        final int policy = readRootPolicy();
        String policyLabel = policy == 2
                ? AexStrings.t("ALL APPS", "SEMUA APP")
                : (policy == 1 ? AexStrings.t("ADB & OS", "ADB & OS") : AexStrings.t("OFF", "NONAKTIF"));
        int policyColor = policy == 2
                ? SettingsTheme.STATUS_WARN
                : (policy == 1 ? SettingsTheme.STATUS_OK : SettingsTheme.TEXT_MUTED);

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("AEX Root Access", "Akses AEX Root"),
                AexStrings.t("Built-in native root daemon policy (zero third-party bloat)",
                        "Kebijakan daemon root bawaan AEX (tanpa aplikasi pihak ketiga)"),
                policyLabel,
                policyColor,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showRootPolicyPicker(policy);
                    }
                }));

        container.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("POWER & MAINTENANCE", "DAYA & PEMELIHARAAN")));

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Power Options", "Kontrol Daya"),
                AexStrings.t("Restart, Shutdown, Recovery, or USB Flash Mode",
                        "Restart, Matikan, Recovery, atau Mode Flash USB"),
                AexStrings.t("OPEN", "BUKA"),
                SettingsTheme.ACCENT_BLUE,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showPowerMenu();
                    }
                }));

        container.addView(SettingsTheme.divider(ctx));

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Legacy Hardware Settings", "Pengaturan Pabrik Bawaan"),
                AexStrings.t("On-demand fallback (0 MB background RAM)",
                        "Cadangan darurat (0 MB RAM saat tidak dibuka)"),
                "FALLBACK",
                SettingsTheme.TEXT_MUTED,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            Intent i = new Intent();
                            i.setComponent(new ComponentName(
                                    "com.zte.iptvclient.android.settings",
                                    "com.zte.iptvclient.android.settings.activity.MainActivity"));
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            ctx.startActivity(i);
                        } catch (Throwable e) {
                            Toast.makeText(ctx, AexStrings.t("Not available", "Tidak tersedia"), Toast.LENGTH_SHORT).show();
                        }
                    }
                }));
    }

    private void showTimezonePicker(String current) {
        final String[] zones = new String[]{"Asia/Jakarta", "Asia/Makassar", "Asia/Jayapura", "UTC"};
        String[] labels = new String[]{
                "WIB — Asia/Jakarta (UTC+7)",
                "WITA — Asia/Makassar (UTC+8)",
                "WIT — Asia/Jayapura (UTC+9)",
                "UTC (UTC+0)"
        };
        int checked = 0;
        for (int i = 0; i < zones.length; i++) {
            if (zones[i].equals(current)) checked = i;
        }
        AexDialog.showPicker(ctx,
                AexStrings.t("Select Timezone", "Pilih Zona Waktu"),
                AexStrings.t("System clock updates immediately.", "Jam sistem langsung menyesuaikan."),
                labels, checked, new AexDialog.OnPickListener() {
                    @Override
                    public void onPick(int which) {
                        final String tz = zones[which];
                        if (!RootShell.isValidTimezone(tz)) return;
                        String cmd = "setprop persist.sys.timezone " + tz
                                + "; service call alarm 3 s16 " + tz + " >/dev/null 2>&1"
                                + "; am broadcast -a android.intent.action.TIMEZONE_CHANGED --es time-zone " + tz + " >/dev/null 2>&1";
                        RootShell.execAsync(cmd, new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                if (!RootShell.isUiAlive(ctx)) return;
                                Toast.makeText(ctx, AexStrings.t("Timezone updated: ", "Zona waktu diperbarui: ") + tz,
                                        Toast.LENGTH_SHORT).show();
                                onRefresh.run();
                            }
                        });
                    }
                });
    }

    private void showRootPolicyPicker(int current) {
        String[] labels = new String[]{
                AexStrings.t("Disabled (AEX OS internal only)", "Nonaktif (Hanya internal AEX OS)"),
                AexStrings.t("ADB & System Only (Recommended)", "ADB & Sistem Saja (Disarankan)"),
                AexStrings.t("All Apps", "Semua Aplikasi")
        };
        AexDialog.showPicker(ctx,
                AexStrings.t("AEX Root Policy", "Kebijakan AEX Root"),
                AexStrings.t("Controls which callers may invoke su via aexsud.",
                        "Mengatur siapa saja yang boleh menjalankan su lewat aexsud."),
                labels, current, new AexDialog.OnPickListener() {
                    @Override
                    public void onPick(int which) {
                        if (which == 2) {
                            AexDialog.showConfirm(
                                    ctx,
                                    AexStrings.t("Allow Root for All Apps?", "Izinkan Root Semua Aplikasi?"),
                                    AexStrings.t(
                                            "Any installed app will be able to run root commands without prompting. Enable only if needed.",
                                            "Semua aplikasi terpasang dapat menjalankan perintah root tanpa konfirmasi. Aktifkan hanya jika perlu."),
                                    AexStrings.t("Enable", "Aktifkan"),
                                    true,
                                    new Runnable() {
                                        @Override public void run() { writeRootPolicy(2); }
                                    });
                        } else {
                            writeRootPolicy(which);
                        }
                    }
                });
    }

    private void writeRootPolicy(int policy) {
        if (policy < 0 || policy > 2) return;
        RootShell.execAsync(
                "mkdir -p /data/misc/aexsu && echo " + policy + " > /data/misc/aexsu/policy && chown 0:0 /data/misc/aexsu/policy && chmod 644 /data/misc/aexsu/policy",
                new RootShell.Callback() {
                    @Override
                    public void onResult(int code, String out) {
                        if (!RootShell.isUiAlive(ctx)) return;
                        Toast.makeText(ctx, AexStrings.t("Root policy updated", "Kebijakan root diperbarui"),
                                Toast.LENGTH_SHORT).show();
                        onRefresh.run();
                    }
                });
    }

    private void showPowerMenu() {
        final String[] labels = new String[]{
                AexStrings.t("Restart STB", "Restart STB"),
                AexStrings.t("Power Off", "Matikan STB"),
                AexStrings.t("Reboot to Recovery", "Masuk Recovery"),
                AexStrings.t("Reboot to USB Flash Mode", "Masuk Mode Flash USB")
        };
        final String[] cmds = new String[]{"reboot", "reboot -p", "reboot recovery", "reboot update"};
        AexDialog.showPicker(ctx,
                AexStrings.t("Power Options", "Kontrol Daya"),
                AexStrings.t("Select a power action.", "Pilih tindakan daya."),
                labels, -1, new AexDialog.OnPickListener() {
                    @Override
                    public void onPick(final int which) {
                        AexDialog.showConfirm(
                                ctx,
                                labels[which] + "?",
                                AexStrings.t("Confirm power action on this STB.",
                                        "Konfirmasi aksi daya pada STB ini."),
                                AexStrings.t("Confirm", "Lanjutkan"),
                                which >= 1,
                                new Runnable() {
                                    @Override
                                    public void run() {
                                        Toast.makeText(ctx, labels[which] + "...", Toast.LENGTH_SHORT).show();
                                        RootShell.execAsync(cmds[which], null);
                                    }
                                });
                    }
                });
    }

    private static int readRootPolicy() {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader("/data/misc/aexsu/policy"));
            String line = br.readLine();
            if (line != null) {
                int v = Integer.parseInt(line.trim());
                if (v >= 0 && v <= 2) return v;
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
        }
        return 1;
    }
}
