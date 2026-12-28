package com.aex.tv.settings;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Full-screen live interactive HDMI overscan adjuster.
 * Draws 4 bright Cyan corner alignment brackets at exact framebuffer bounds so
 * users can scale 90%–100% live using remote D-pad arrows and press OK to save.
 */
public final class OverscanOverlay {
    private OverscanOverlay() {}

    public static void show(
            final Context ctx,
            final String curMode,
            final String origAxis,
            final Runnable onSaved) {
        if (!RootShell.isUiAlive(ctx)) return;

        final int baseW = curMode.startsWith("720") ? 1280 : (curMode.startsWith("2160") ? 3840 : 1920);
        final int baseH = curMode.startsWith("720") ? 720 : (curMode.startsWith("2160") ? 2160 : 1080);

        final int[] pct = new int[]{estimatePercent(origAxis, baseW)};
        final boolean[] saved = new boolean[]{false};

        final Dialog dlg = new Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0xCC050811));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }

        FrameLayout root = new FrameLayout(ctx);

        // Corner alignment brackets
        View guides = new View(ctx) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas c) {
                float cw = getWidth();
                float ch = getHeight();
                float len = SettingsTheme.dp(ctx, 42);
                float sw = SettingsTheme.dp(ctx, 4);
                float m = sw / 2f;
                p.setColor(SettingsTheme.ACCENT_CYAN);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(sw);
                p.setStrokeCap(Paint.Cap.SQUARE);

                // Top-left
                c.drawLine(m, m, m + len, m, p);
                c.drawLine(m, m, m, m + len, p);
                // Top-right
                c.drawLine(cw - m, m, cw - m - len, m, p);
                c.drawLine(cw - m, m, cw - m, m + len, p);
                // Bottom-left
                c.drawLine(m, ch - m, m + len, ch - m, p);
                c.drawLine(m, ch - m, m, ch - m - len, p);
                // Bottom-right
                c.drawLine(cw - m, ch - m, cw - m - len, ch - m, p);
                c.drawLine(cw - m, ch - m, cw - m, ch - m - len, p);
            }
        };
        root.addView(guides, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Center HUD card
        LinearLayout hud = AexDialog.buildCard(ctx,
                AexStrings.t("Live Screen Scale", "Skala Layar Langsung"),
                AexStrings.t("Match the cyan corners to the edges of your TV screen.",
                        "Paskan garis sudut biru muda ke bingkai layar TV Anda."));
        hud.setGravity(Gravity.CENTER_HORIZONTAL);

        final TextView pctText = new TextView(ctx);
        pctText.setText(pct[0] + "%");
        pctText.setTextColor(SettingsTheme.ACCENT_CYAN);
        pctText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 42);
        pctText.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pctText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = SettingsTheme.dp(ctx, 6);
        plp.bottomMargin = SettingsTheme.dp(ctx, 10);
        hud.addView(pctText, plp);

        TextView hint = new TextView(ctx);
        hint.setText(AexStrings.t(
                "◀ / ▶ or ▲ / ▼  Adjust 90%–100%    •    OK  Save    •    BACK  Cancel",
                "◀ / ▶ atau ▲ / ▼  Atur 90%–100%    •    OK  Simpan    •    BACK  Batal"));
        hint.setTextColor(SettingsTheme.TEXT_SECONDARY);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setGravity(Gravity.CENTER);
        hud.addView(hint);

        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                SettingsTheme.dp(ctx, 460), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(hud, hlp);

        dlg.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    if (pct[0] < 100) {
                        pct[0]++;
                        pctText.setText(pct[0] + "%");
                        applyLiveAxis(computeAxis(baseW, baseH, pct[0]));
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (pct[0] > 90) {
                        pct[0]--;
                        pctText.setText(pct[0] + "%");
                        applyLiveAxis(computeAxis(baseW, baseH, pct[0]));
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
                    saved[0] = true;
                    String axis = computeAxis(baseW, baseH, pct[0]);
                    persistAxis(ctx, axis, onSaved);
                    dlg.dismiss();
                    return true;
                }
                return false;
            }
        });

        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                if (!saved[0] && RootShell.isValidAxis(origAxis)) {
                    applyLiveAxis(origAxis);
                }
            }
        });

        dlg.setContentView(root);
        dlg.show();
    }

    public static String computeAxis(int baseW, int baseH, int pct) {
        int marginX = (baseW * (100 - pct)) / 200;
        int marginY = (baseH * (100 - pct)) / 200;
        int x1 = baseW - 1 - marginX;
        int y1 = baseH - 1 - marginY;
        return marginX + " " + marginY + " " + x1 + " " + y1;
    }

    public static String buildScaleSysfsCmd(String axis) {
        return "echo 1 > /sys/class/graphics/fb0/freescale_mode 2>/dev/null"
                + "; echo \"0 0 1919 1079\" > /sys/class/graphics/fb0/free_scale_axis 2>/dev/null"
                + "; echo \"" + axis + "\" > /sys/class/graphics/fb0/window_axis"
                + "; echo 0x10001 > /sys/class/graphics/fb0/free_scale";
    }

    private static void applyLiveAxis(String axis) {
        if (!RootShell.isValidAxis(axis)) return;
        RootShell.execAsync(buildScaleSysfsCmd(axis), null);
    }

    private static void persistAxis(final Context ctx, final String axis, final Runnable onSaved) {
        if (!RootShell.isValidAxis(axis)) return;
        String cmd = buildScaleSysfsCmd(axis)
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
                if (onSaved != null) onSaved.run();
            }
        });
    }

    private static int estimatePercent(String axis, int baseW) {
        try {
            String[] parts = axis.trim().split("\\s+");
            if (parts.length >= 3) {
                int x0 = Integer.parseInt(parts[0]);
                int x1 = Integer.parseInt(parts[2]);
                int pct = Math.round(((x1 - x0 + 1) * 100f) / baseW);
                return Math.max(90, Math.min(100, pct));
            }
        } catch (Throwable ignored) {}
        return 96;
    }
}
