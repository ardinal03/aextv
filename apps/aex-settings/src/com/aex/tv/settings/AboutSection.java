package com.aex.tv.settings;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.Locale;

/** About AEX TV OS section with clean hardware, memory, storage, and security summary. */
public final class AboutSection {
    private final Context ctx;

    public AboutSection(Context ctx) {
        this.ctx = ctx;
    }

    public void render(LinearLayout container) {
        container.addView(SettingsTheme.sectionTitle(ctx,
                AexStrings.t("About AEX TV OS", "Tentang AEX TV OS")));
        container.addView(SettingsTheme.sectionSubtitle(ctx,
                AexStrings.t("Clean, lightweight custom Android TV OS built for legacy set-top boxes.",
                        "OS Android TV kustom yang bersih dan ringan untuk perangkat STB lawas.")));

        addInfoRow(container, AexStrings.t("OS Build", "Versi OS"), "AEX TV OS 1.0");
        addInfoRow(container, AexStrings.t("Device", "Perangkat"),
                Build.MODEL + "  (" + Build.DEVICE + " / " + Build.BOARD + ")");
        addInfoRow(container, "Android", "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");

        File caDir = new File("/system/etc/security/cacerts");
        int caCount = (caDir.exists() && caDir.list() != null) ? caDir.list().length : 0;
        addInfoRow(container, AexStrings.t("HTTPS Root Certificates", "Sertifikat HTTPS"),
                "2026 Bundle (" + caCount + " CAs)");
        addInfoRow(container, AexStrings.t("Root Subsystem", "Subsistem Root"), "AEX Root 1.0 (Native)");

        // Memory & Storage visual meters
        container.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("RESOURCES", "SUMBER DAYA")));

        addMeterCard(container, AexStrings.t("Memory (RAM)", "Memori (RAM)"), getRamInfo());
        addMeterCard(container, AexStrings.t("Internal Storage", "Penyimpanan Internal"), getStorageInfo());
    }

    private void addInfoRow(LinearLayout container, String label, String value) {
        container.addView(SettingsTheme.actionRow(
                ctx, label, value, null, SettingsTheme.ACCENT_CYAN,
                new View.OnClickListener() { @Override public void onClick(View v) {} }));
    }

    private void addMeterCard(LinearLayout container, String title, MeterData data) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(SettingsTheme.cardBg(ctx, false));
        card.setPadding(SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14),
                SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(SettingsTheme.TEXT_PRIMARY);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvTitle.setTypeface(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD);
        top.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvStat = new TextView(ctx);
        tvStat.setText(data.summary);
        tvStat.setTextColor(SettingsTheme.TEXT_SECONDARY);
        tvStat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        top.addView(tvStat);
        card.addView(top);

        // Progress bar track
        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(SettingsTheme.pillBadge(ctx, 0xFF1E293B));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SettingsTheme.dp(ctx, 7));
        trackLp.topMargin = SettingsTheme.dp(ctx, 10);

        float usedRatio = Math.max(0.05f, Math.min(1f, data.usedRatio));
        View fill = new View(ctx);
        fill.setBackground(SettingsTheme.brandBadge(ctx));
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, usedRatio));
        View rest = new View(ctx);
        track.addView(rest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f - usedRatio));

        card.addView(track, trackLp);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = SettingsTheme.dp(ctx, 10);
        container.addView(card, clp);
    }

    private static final class MeterData {
        final String summary;
        final float usedRatio;
        MeterData(String summary, float usedRatio) {
            this.summary = summary;
            this.usedRatio = usedRatio;
        }
    }

    private MeterData getRamInfo() {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long totalMb = mi.totalMem / (1024L * 1024L);
            long availMb = mi.availMem / (1024L * 1024L);
            long usedMb = Math.max(0, totalMb - availMb);
            float ratio = totalMb > 0 ? ((float) usedMb / totalMb) : 0f;
            return new MeterData(
                    availMb + " MB " + AexStrings.t("free of ", "bebas dari ") + totalMb + " MB",
                    ratio);
        } catch (Throwable ignored) {
            return new MeterData("--", 0.5f);
        }
    }

    private MeterData getStorageInfo() {
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            double totalGb = (sf.getBlockCountLong() * sf.getBlockSizeLong()) / (1024.0 * 1024.0 * 1024.0);
            double availGb = (sf.getAvailableBlocksLong() * sf.getBlockSizeLong()) / (1024.0 * 1024.0 * 1024.0);
            float ratio = totalGb > 0 ? (float) ((totalGb - availGb) / totalGb) : 0f;
            return new MeterData(
                    String.format(Locale.US, "%.1f GB %s %.1f GB",
                            availGb, AexStrings.t("free of", "bebas dari"), totalGb),
                    ratio);
        } catch (Throwable ignored) {
            return new MeterData("--", 0.5f);
        }
    }
}
