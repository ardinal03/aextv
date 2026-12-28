package com.aex.tv.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Hardened Amlogic HDMI Display resolution & overscan controls:
 * - Strict mode/axis validation against shell injection
 * - 10-second auto-revert confirmation dialog so unsupported TV modes never leave a blank screen
 * - Boot persistence via /data/misc/aexsu/{display_mode,window_axis} + ubootenv properties
 */
public final class DisplaySection {
    private final Context ctx;
    private final Runnable onRefresh;

    public DisplaySection(Context ctx, Runnable onRefresh) {
        this.ctx = ctx;
        this.onRefresh = onRefresh;
    }

    public void render(LinearLayout container) {
        container.addView(SettingsTheme.sectionTitle(ctx,
                AexStrings.t("Display & HDMI", "Tampilan & HDMI")));
        container.addView(SettingsTheme.sectionSubtitle(ctx,
                AexStrings.t("Adjust HDMI output resolution and TV screen fit (overscan).",
                        "Atur resolusi keluaran HDMI dan skala bingkai layar TV.")));

        final String curMode = readFirstLine("/sys/class/display/mode", "1080p60hz");
        final List<String> modes = readDispCaps();

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("HDMI Resolution", "Resolusi HDMI"),
                AexStrings.t("Supported modes detected automatically from your TV EDID",
                        "Mode resolusi otomatis dideteksi dari TV Anda"),
                curMode.toUpperCase(),
                SettingsTheme.ACCENT_CYAN,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showResolutionPicker(modes, curMode);
                    }
                }));

        final String curAxis = readFirstLine("/sys/class/graphics/fb0/window_axis", "0 0 1919 1079");
        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Screen Scale (Overscan)", "Skala Layar (Overscan)"),
                AexStrings.t("Shrink or expand picture if edges are cut off by TV",
                        "Sesuaikan jika tepi layar terpotong oleh bingkai TV") + "  •  " + curAxis,
                AexStrings.t("ADJUST", "ATUR"),
                SettingsTheme.ACCENT_BLUE,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showScalePicker(curMode);
                    }
                }));
    }

    private void showResolutionPicker(final List<String> modes, final String current) {
        if (modes.isEmpty()) {
            modes.add("1080p60hz");
            modes.add("720p60hz");
            modes.add("1080p50hz");
            modes.add("720p50hz");
        }
        String[] labels = new String[modes.size()];
        for (int i = 0; i < modes.size(); i++) {
            String m = modes.get(i);
            labels[i] = m.equals(current) ? (m + "  ✓") : m;
        }
        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(AexStrings.t("Select HDMI Resolution", "Pilih Resolusi HDMI"))
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String selected = modes.get(which);
                        if (selected.equals(current)) return;
                        if (!RootShell.isValidDisplayMode(selected)) {
                            Toast.makeText(ctx, AexStrings.t("Invalid display mode", "Mode tampilan tidak valid"),
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        applyTemporaryMode(selected, current);
                    }
                })
                .show();
    }

    private void applyTemporaryMode(final String newMode, final String prevMode) {
        RootShell.execAsync("echo " + newMode + " > /sys/class/display/mode", new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                if (!RootShell.isUiAlive(ctx)) return;
                showRevertSafetyDialog(newMode, prevMode);
            }
        });
    }

    private void showRevertSafetyDialog(final String newMode, final String prevMode) {
        final boolean[] decided = new boolean[]{false};
        final AlertDialog dlg = new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(AexStrings.t("Keep New Resolution?", "Simpan Resolusi Baru?"))
                .setMessage(AexStrings.t("Switched to " + newMode + ". Reverting automatically in 10s...",
                        "Beralih ke " + newMode + ". Kembali otomatis dalam 10 detik..."))
                .setCancelable(false)
                .setPositiveButton(AexStrings.t("Keep", "Simpan"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        decided[0] = true;
                        persistDisplayMode(newMode);
                    }
                })
                .setNegativeButton(AexStrings.t("Revert", "Kembalikan"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        decided[0] = true;
                        revertDisplayMode(prevMode);
                    }
                })
                .create();

        final CountDownTimer timer = new CountDownTimer(10000, 1000) {
            @Override
            public void onTick(long msLeft) {
                if (decided[0] || !dlg.isShowing()) return;
                long sec = (msLeft + 999) / 1000;
                dlg.setMessage(AexStrings.t(
                        "Switched to " + newMode + ". Reverting automatically in " + sec + "s...",
                        "Beralih ke " + newMode + ". Kembali otomatis dalam " + sec + " detik..."));
            }

            @Override
            public void onFinish() {
                if (decided[0]) return;
                decided[0] = true;
                try { if (dlg.isShowing()) dlg.dismiss(); } catch (Throwable ignored) {}
                revertDisplayMode(prevMode);
            }
        };

        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                timer.cancel();
            }
        });

        dlg.show();
        timer.start();
    }

    private void persistDisplayMode(final String mode) {
        if (!RootShell.isValidDisplayMode(mode)) return;
        String cmd = "mkdir -p /data/misc/aexsu"
                + " && echo " + mode + " > /data/misc/aexsu/display_mode"
                + " && chmod 644 /data/misc/aexsu/display_mode"
                + "; setprop ubootenv.var.outputmode " + mode
                + "; setprop ubootenv.var.hdmimode " + mode;
        RootShell.execAsync(cmd, new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                if (!RootShell.isUiAlive(ctx)) return;
                Toast.makeText(ctx,
                        AexStrings.t("Resolution saved: ", "Resolusi disimpan: ") + mode,
                        Toast.LENGTH_SHORT).show();
                onRefresh.run();
            }
        });
    }

    private void revertDisplayMode(final String prevMode) {
        if (!RootShell.isValidDisplayMode(prevMode)) return;
        RootShell.execAsync("echo " + prevMode + " > /sys/class/display/mode", new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                if (!RootShell.isUiAlive(ctx)) return;
                Toast.makeText(ctx,
                        AexStrings.t("Reverted to ", "Dikembalikan ke ") + prevMode,
                        Toast.LENGTH_SHORT).show();
                onRefresh.run();
            }
        });
    }

    private void showScalePicker(final String curMode) {
        final int[] percents = new int[]{100, 98, 96, 94, 92};
        String[] labels = new String[]{
                "100%  (" + AexStrings.t("Full Screen", "Layar Penuh") + ")",
                "98%   (" + AexStrings.t("Slight Margin", "Margin Tipis") + ")",
                "96%   (" + AexStrings.t("Balanced TV Fit", "Pas TV Standar") + ")",
                "94%   (" + AexStrings.t("Medium Margin", "Margin Sedang") + ")",
                "92%   (" + AexStrings.t("Wide Margin", "Margin Lebar") + ")"
        };

        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(AexStrings.t("Screen Scale", "Skala Layar"))
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int pct = percents[which];
                        int baseW = curMode.startsWith("720") ? 1280 : (curMode.startsWith("2160") ? 3840 : 1920);
                        int baseH = curMode.startsWith("720") ? 720 : (curMode.startsWith("2160") ? 2160 : 1080);
                        int marginX = (baseW * (100 - pct)) / 200;
                        int marginY = (baseH * (100 - pct)) / 200;
                        int x1 = baseW - 1 - marginX;
                        int y1 = baseH - 1 - marginY;
                        String axis = marginX + " " + marginY + " " + x1 + " " + y1;
                        if (!RootShell.isValidAxis(axis)) return;
                        String cmd = "echo \"" + axis + "\" > /sys/class/graphics/fb0/window_axis"
                                + "; echo 0x10001 > /sys/class/graphics/fb0/free_scale"
                                + "; mkdir -p /data/misc/aexsu"
                                + " && echo \"" + axis + "\" > /data/misc/aexsu/window_axis"
                                + " && chmod 644 /data/misc/aexsu/window_axis";
                        RootShell.execAsync(cmd, new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                if (!RootShell.isUiAlive(ctx)) return;
                                Toast.makeText(ctx,
                                        AexStrings.t("Screen scale saved", "Skala layar disimpan"),
                                        Toast.LENGTH_SHORT).show();
                                onRefresh.run();
                            }
                        });
                    }
                })
                .show();
    }

    private static List<String> readDispCaps() {
        List<String> list = new ArrayList<String>();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader("/sys/class/amhdmitx/amhdmitx0/disp_cap"));
            String line;
            while ((line = br.readLine()) != null) {
                String m = line.replace("*", "").trim();
                if (RootShell.isValidDisplayMode(m) && !list.contains(m)) {
                    list.add(m);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
        }
        return list;
    }

    private static String readFirstLine(String path, String fallback) {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader(path));
            String line = br.readLine();
            return (line != null && !line.trim().isEmpty()) ? line.trim() : fallback;
        } catch (Throwable ignored) {
            return fallback;
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
        }
    }
}
