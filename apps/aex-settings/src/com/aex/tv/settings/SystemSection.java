package com.aex.tv.settings;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;

/**
 * Hardened System preferences:
 * - Strict input validation for timezone, ADB port, and root policy
 * - Confirmation dialogs before destructive power actions and All Apps root policy
 * - Live bilingual EN/ID sync across AEX Settings & AEX Launcher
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

        // 1. Language (Primary EN, default ID)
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
                        String next = isId ? "en" : "id";
                        AexStrings.setLang(ctx, next, onLanguageChanged);
                    }
                }));

        // 2. Timezone
        final String curTz = AexStrings.getSystemProp("persist.sys.timezone");
        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Timezone", "Zona Waktu"),
                AexStrings.t("Set local clock region", "Atur wilayah jam lokal"),
                curTz.isEmpty() ? "Asia/Jakarta" : curTz,
                SettingsTheme.ACCENT_BLUE,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showTimezonePicker();
                    }
                }));

        // 3. ADB over Wi-Fi
        String adbPort = AexStrings.getSystemProp("service.adb.tcp.port");
        final boolean adbOn = "5555".equals(adbPort);
        container.addView(SettingsTheme.actionRow(
                ctx,
                "ADB Wi-Fi",
                adbOn ? AexStrings.t("Listening on port 5555 for wireless debugging",
                        "Aktif di port 5555 untuk koneksi ADB nirkabel")
                        : AexStrings.t("Disabled", "Nonaktif"),
                adbOn ? "ON :5555" : "OFF",
                adbOn ? SettingsTheme.STATUS_OK : SettingsTheme.TEXT_MUTED,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        final String nextPort = adbOn ? "-1" : "5555";
                        RootShell.execAsync(
                                "setprop service.adb.tcp.port " + nextPort + "; stop adbd; start adbd",
                                new RootShell.Callback() {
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

        // 4. Built-in AEX Root Access policy (/data/misc/aexsu/policy)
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

        // 5. Power & Maintenance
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

        // 6. Emergency fallback to stock ZTE Settings (hidden utility)
        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Legacy Hardware Settings", "Pengaturan Pabrik Bawaan"),
                AexStrings.t("Fallback for low-level LAN / factory hardware options",
                        "Cadangan darurat untuk pengaturan bawaan perangkat"),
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

    private void showTimezonePicker() {
        final String[] zones = new String[]{"Asia/Jakarta", "Asia/Makassar", "Asia/Jayapura", "UTC"};
        String[] labels = new String[]{
                "WIB — Asia/Jakarta (UTC+7)",
                "WITA — Asia/Makassar (UTC+8)",
                "WIT — Asia/Jayapura (UTC+9)",
                "UTC (UTC+0)"
        };
        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(AexStrings.t("Select Timezone", "Pilih Zona Waktu"))
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String tz = zones[which];
                        if (!RootShell.isValidTimezone(tz)) return;
                        RootShell.execAsync("setprop persist.sys.timezone " + tz, new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                if (!RootShell.isUiAlive(ctx)) return;
                                Toast.makeText(ctx, AexStrings.t("Timezone: ", "Zona waktu: ") + tz, Toast.LENGTH_SHORT).show();
                                onRefresh.run();
                            }
                        });
                    }
                })
                .show();
    }

    private void showRootPolicyPicker(int current) {
        String[] labels = new String[]{
                AexStrings.t("Disabled (AEX OS internal only)", "Nonaktif (Hanya internal AEX OS)") + (current == 0 ? "  ✓" : ""),
                AexStrings.t("ADB & System Only (Recommended)", "ADB & Sistem Saja (Disarankan)") + (current == 1 ? "  ✓" : ""),
                AexStrings.t("All Apps", "Semua Aplikasi") + (current == 2 ? "  ✓" : "")
        };
        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(AexStrings.t("AEX Root Policy", "Kebijakan AEX Root"))
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, final int which) {
                        if (which < 0 || which > 2) return;
                        if (which == 2) {
                            new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                                    .setTitle(AexStrings.t("Allow Root for All Apps?", "Izinkan Root Semua Aplikasi?"))
                                    .setMessage(AexStrings.t(
                                            "Any installed app will be able to run root commands without prompting. Use only if needed.",
                                            "Semua aplikasi terpasang dapat menjalankan perintah root tanpa konfirmasi. Aktifkan hanya jika perlu."))
                                    .setPositiveButton(AexStrings.t("Enable", "Aktifkan"), new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) { writeRootPolicy(2); }
                                    })
                                    .setNegativeButton(AexStrings.t("Cancel", "Batal"), null)
                                    .show();
                        } else {
                            writeRootPolicy(which);
                        }
                    }
                })
                .show();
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
        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(AexStrings.t("Power Options", "Kontrol Daya"))
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, final int which) {
                        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                                .setTitle(labels[which] + "?")
                                .setMessage(AexStrings.t("Confirm power action on this STB.",
                                        "Konfirmasi aksi daya pada STB ini."))
                                .setPositiveButton(AexStrings.t("Confirm", "Lanjutkan"), new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int w) {
                                        Toast.makeText(ctx, labels[which] + "...", Toast.LENGTH_SHORT).show();
                                        RootShell.execAsync(cmds[which], null);
                                    }
                                })
                                .setNegativeButton(AexStrings.t("Cancel", "Batal"), null)
                                .show();
                    }
                })
                .show();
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
