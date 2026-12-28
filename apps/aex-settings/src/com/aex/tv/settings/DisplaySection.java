package com.aex.tv.settings;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

/**
 * AEX Settings v2.0 — Amlogic HDMI Display & Live Overscan Section:
 * - Updates display/mode + freescale_mode + free_scale_axis + window_axis together
 *   so switching 1080p <-> 720p never clips or distorts the OSD
 * - Custom 10s auto-revert modal (Back = immediate safe revert)
 * - Launches Live Interactive OverscanOverlay (90%–100% real-time remote adjust)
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
        final String curAxis = readFirstLine("/sys/class/graphics/fb0/window_axis", "0 0 1919 1079");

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
                        showResolutionPicker(modes, curMode, curAxis);
                    }
                }));

        container.addView(SettingsTheme.divider(ctx));

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Live Screen Scale (Overscan)", "Skala Layar Langsung (Overscan)"),
                AexStrings.t("Use remote arrows to align cyan corners with TV frame",
                        "Gunakan tombol arah remote untuk mengepaskan sudut ke tepi TV") + "  •  " + curAxis,
                AexStrings.t("ADJUST", "ATUR"),
                SettingsTheme.ACCENT_BLUE,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        OverscanOverlay.show(ctx, curMode, curAxis, onRefresh);
                    }
                }));
    }

    private void showResolutionPicker(final List<String> modes, final String current, final String prevAxis) {
        if (modes.isEmpty()) {
            modes.add("1080p60hz");
            modes.add("720p60hz");
            modes.add("1080p50hz");
            modes.add("720p50hz");
        }
        String[] labels = new String[modes.size()];
        int checked = -1;
        for (int i = 0; i < modes.size(); i++) {
            String m = modes.get(i);
            labels[i] = m.toUpperCase();
            if (m.equals(current)) checked = i;
        }
        AexDialog.showPicker(
                ctx,
                AexStrings.t("Select HDMI Resolution", "Pilih Resolusi HDMI"),
                AexStrings.t("Automatically reverts in 10 seconds if your TV shows no signal.",
                        "Otomatis kembali dalam 10 detik jika TV tidak menampilkan gambar."),
                labels,
                checked,
                new AexDialog.OnPickListener() {
                    @Override
                    public void onPick(int which) {
                        final String selected = modes.get(which);
                        if (selected.equals(current)) return;
                        if (!RootShell.isValidDisplayMode(selected)) return;
                        applyTemporaryMode(selected, current, prevAxis);
                    }
                });
    }

    private static String defaultAxisForMode(String mode) {
        if (mode.startsWith("720")) return "0 0 1279 719";
        if (mode.startsWith("2160")) return "0 0 3839 2159";
        if (mode.startsWith("576")) return "0 0 719 575";
        if (mode.startsWith("480")) return "0 0 719 479";
        return "0 0 1919 1079";
    }

    private static String buildModeSwitchCmd(String mode, String axis) {
        return "echo " + mode + " > /sys/class/display/mode"
                + "; " + OverscanOverlay.buildScaleSysfsCmd(axis);
    }

    private void applyTemporaryMode(final String newMode, final String prevMode, final String prevAxis) {
        final String newAxis = defaultAxisForMode(newMode);
        RootShell.execAsync(buildModeSwitchCmd(newMode, newAxis), new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                if (!RootShell.isUiAlive(ctx)) return;
                AexDialog.showCountdownRevert(
                        ctx,
                        AexStrings.t("Keep New Resolution?", "Simpan Resolusi Baru?"),
                        AexStrings.t("Keep", "Simpan"),
                        AexStrings.t("Revert", "Kembalikan"),
                        10,
                        new AexDialog.MessageFormatter() {
                            @Override
                            public String format(long sec) {
                                return AexStrings.t(
                                        "Switched to " + newMode.toUpperCase() + ". Reverting automatically in " + sec + "s...",
                                        "Beralih ke " + newMode.toUpperCase() + ". Kembali otomatis dalam " + sec + " detik...");
                            }
                        },
                        new Runnable() {
                            @Override public void run() { persistDisplayMode(newMode, newAxis); }
                        },
                        new Runnable() {
                            @Override public void run() { revertDisplayMode(prevMode, prevAxis); }
                        });
            }
        });
    }

    private void persistDisplayMode(final String mode, final String axis) {
        if (!RootShell.isValidDisplayMode(mode) || !RootShell.isValidAxis(axis)) return;
        String cmd = "mkdir -p /data/misc/aexsu"
                + " && echo " + mode + " > /data/misc/aexsu/display_mode"
                + " && echo \"" + axis + "\" > /data/misc/aexsu/window_axis"
                + " && chmod 644 /data/misc/aexsu/display_mode /data/misc/aexsu/window_axis"
                + "; setprop ubootenv.var.outputmode " + mode
                + "; setprop ubootenv.var.hdmimode " + mode;
        RootShell.execAsync(cmd, new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                if (!RootShell.isUiAlive(ctx)) return;
                Toast.makeText(ctx,
                        AexStrings.t("Resolution saved: ", "Resolusi disimpan: ") + mode.toUpperCase(),
                        Toast.LENGTH_SHORT).show();
                onRefresh.run();
            }
        });
    }

    private void revertDisplayMode(final String prevMode, final String prevAxis) {
        if (!RootShell.isValidDisplayMode(prevMode)) return;
        String safeAxis = RootShell.isValidAxis(prevAxis) ? prevAxis : defaultAxisForMode(prevMode);
        RootShell.execAsync(buildModeSwitchCmd(prevMode, safeAxis), new RootShell.Callback() {
            @Override
            public void onResult(int code, String out) {
                if (!RootShell.isUiAlive(ctx)) return;
                Toast.makeText(ctx,
                        AexStrings.t("Reverted to ", "Dikembalikan ke ") + prevMode.toUpperCase(),
                        Toast.LENGTH_SHORT).show();
                onRefresh.run();
            }
        });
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
