package com.aex.tv.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

/** Amlogic HDMI Display resolution & screen scale (overscan) controls. */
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

    private void showResolutionPicker(final List<String> modes, String current) {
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
                        String cmd = "echo " + selected + " > /sys/class/display/mode"
                                + "; setprop ubootenv.var.outputmode " + selected
                                + "; setprop ubootenv.var.hdmimode " + selected;
                        RootShell.execAsync(cmd, new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                Toast.makeText(ctx,
                                        AexStrings.t("Resolution set to ", "Resolusi diubah ke ") + selected,
                                        Toast.LENGTH_SHORT).show();
                                onRefresh.run();
                            }
                        });
                    }
                })
                .show();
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
                        String cmd = "echo \"" + axis + "\" > /sys/class/graphics/fb0/window_axis"
                                + "; echo 0x10001 > /sys/class/graphics/fb0/free_scale";
                        RootShell.execAsync(cmd, new RootShell.Callback() {
                            @Override
                            public void onResult(int code, String out) {
                                Toast.makeText(ctx,
                                        AexStrings.t("Screen scale applied", "Skala layar diterapkan"),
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
                if (!m.isEmpty() && !list.contains(m)) {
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
