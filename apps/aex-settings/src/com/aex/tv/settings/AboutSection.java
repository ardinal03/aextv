package com.aex.tv.settings;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Locale;

/**
 * AEX Settings v2.0 — About & Honest Memory Monitor:
 * - Reads /proc/meminfo for true Active Used vs Page Cache vs Free breakdown
 * - Includes optional "Free Memory Now" action (trims background apps & page cache)
 * - Clean D-pad scrollable info & storage meters
 */
public final class AboutSection {
    private static final class RamBreakdown {
        final long totalMb;
        final long activeUsedMb;
        final long cacheMb;
        final long availableMb;

        RamBreakdown(long totalMb, long activeUsedMb, long cacheMb, long availableMb) {
            this.totalMb = totalMb;
            this.activeUsedMb = activeUsedMb;
            this.cacheMb = cacheMb;
            this.availableMb = availableMb;
        }
    }

    private final Context ctx;
    private final Runnable onRefresh;

    public AboutSection(Context ctx, Runnable onRefresh) {
        this.ctx = ctx;
        this.onRefresh = onRefresh;
    }

    public void render(LinearLayout container) {
        container.addView(SettingsTheme.sectionTitle(ctx,
                AexStrings.t("About AEX TV OS", "Tentang AEX TV OS")));
        container.addView(SettingsTheme.sectionSubtitle(ctx,
                AexStrings.t("Clean, lightweight custom Android TV OS built for legacy set-top boxes.",
                        "OS Android TV kustom yang bersih dan ringan untuk perangkat STB lawas.")));

        // Resources first so user immediately sees honest RAM + Free Memory action
        container.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("MEMORY & STORAGE", "MEMORI & PENYIMPANAN")));

        final RamBreakdown ram = readRamBreakdown();
        String ramSummary = AexStrings.t(
                "Active " + ram.activeUsedMb + " MB  •  Cache " + ram.cacheMb + " MB  •  Available " + ram.availableMb + " / " + ram.totalMb + " MB",
                "Aktif " + ram.activeUsedMb + " MB  •  Cache " + ram.cacheMb + " MB  •  Tersedia " + ram.availableMb + " / " + ram.totalMb + " MB");
        float activeRatio = ram.totalMb > 0 ? (float) ram.activeUsedMb / ram.totalMb : 0.25f;
        float cacheRatio = ram.totalMb > 0 ? (float) ram.cacheMb / ram.totalMb : 0.25f;

        addRamMeterCard(container, AexStrings.t("Memory (RAM)", "Memori (RAM)"), ramSummary, activeRatio, cacheRatio);

        container.addView(SettingsTheme.actionRow(
                ctx,
                AexStrings.t("Free Memory Now", "Bersihkan Memori"),
                AexStrings.t("Close idle background apps and flush system file cache",
                        "Tutup aplikasi background menganggur & bersihkan cache sistem"),
                AexStrings.t("CLEAN", "BERSIHKAN"),
                SettingsTheme.ACCENT_CYAN,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        RootShell.execAsync("am kill-all; sync; echo 3 > /proc/sys/vm/drop_caches",
                                new RootShell.Callback() {
                                    @Override
                                    public void onResult(int code, String out) {
                                        if (!RootShell.isUiAlive(ctx)) return;
                                        RamBreakdown after = readRamBreakdown();
                                        Toast.makeText(ctx,
                                                AexStrings.t("Memory cleaned — Available: ", "Memori dibersihkan — Tersedia: ")
                                                        + after.availableMb + " MB",
                                                Toast.LENGTH_SHORT).show();
                                        onRefresh.run();
                                    }
                                });
                    }
                }));

        container.addView(SettingsTheme.divider(ctx));

        StorageData st = getStorageInfo();
        addStorageMeterCard(container, AexStrings.t("Internal Storage", "Penyimpanan Internal"), st.summary, st.usedRatio);

        container.addView(SettingsTheme.groupHeader(ctx,
                AexStrings.t("SYSTEM DETAILS", "DETAIL SISTEM")));

        addInfoRow(container, AexStrings.t("OS Build", "Versi OS"), "AEX TV OS 1.0  (Settings v2.1)");
        container.addView(SettingsTheme.divider(ctx));
        String model = (Build.MODEL == null || Build.MODEL.trim().isEmpty() || "unknown".equalsIgnoreCase(Build.MODEL.trim()))
                ? "AEX TV" : Build.MODEL.trim();
        addInfoRow(container, AexStrings.t("Device", "Perangkat"),
                model + "  (" + Build.DEVICE + " / " + Build.BOARD + ")");
        container.addView(SettingsTheme.divider(ctx));
        addInfoRow(container, "Android", "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        container.addView(SettingsTheme.divider(ctx));

        File caDir = new File("/system/etc/security/cacerts");
        int caCount = (caDir.exists() && caDir.list() != null) ? caDir.list().length : 0;
        addInfoRow(container, AexStrings.t("HTTPS Root Certificates", "Sertifikat HTTPS"),
                "2026 Mozilla Bundle (" + caCount + " CAs)");
        container.addView(SettingsTheme.divider(ctx));
        addInfoRow(container, AexStrings.t("Root Subsystem", "Subsistem Root"), "AEX Root 1.0 (Native Static C)");
    }

    private void addInfoRow(LinearLayout container, String label, String value) {
        container.addView(SettingsTheme.actionRow(
                ctx, label, value, null, SettingsTheme.ACCENT_CYAN, null));
    }

    private void addRamMeterCard(
            LinearLayout container, String title, String summary, float activeRatio, float cacheRatio) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(SettingsTheme.surfaceCardBg(ctx, false));
        card.setPadding(SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14),
                SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14));

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(SettingsTheme.TEXT_PRIMARY);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        card.addView(tvTitle);

        TextView tvStat = new TextView(ctx);
        tvStat.setText(summary);
        tvStat.setTextColor(SettingsTheme.TEXT_SECONDARY);
        tvStat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = SettingsTheme.dp(ctx, 3);
        card.addView(tvStat, slp);

        // 3-segment visual bar: Active (Electric Blue) + Cache (Muted Slate) + Free (Dark Track)
        float a = Math.max(0.05f, Math.min(0.90f, activeRatio));
        float c = Math.max(0.02f, Math.min(1f - a, cacheRatio));
        float f = Math.max(0.01f, 1f - a - c);

        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(SettingsTheme.pillBadge(ctx, 0xFF131D31));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SettingsTheme.dp(ctx, 8));
        trackLp.topMargin = SettingsTheme.dp(ctx, 10);

        View activeBar = new View(ctx);
        activeBar.setBackground(SettingsTheme.brandBadge(ctx));
        track.addView(activeBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, a));

        View cacheBar = new View(ctx);
        cacheBar.setBackgroundColor(0x5538BDF8);
        track.addView(cacheBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, c));

        View freeBar = new View(ctx);
        track.addView(freeBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, f));

        card.addView(track, trackLp);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = SettingsTheme.dp(ctx, 16);
        clp.rightMargin = SettingsTheme.dp(ctx, 16);
        clp.bottomMargin = SettingsTheme.dp(ctx, 10);
        container.addView(card, clp);
    }

    private void addStorageMeterCard(LinearLayout container, String title, String summary, float usedRatio) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(SettingsTheme.surfaceCardBg(ctx, false));
        card.setPadding(SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14),
                SettingsTheme.dp(ctx, 18), SettingsTheme.dp(ctx, 14));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(SettingsTheme.TEXT_PRIMARY);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        top.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvStat = new TextView(ctx);
        tvStat.setText(summary);
        tvStat.setTextColor(SettingsTheme.TEXT_SECONDARY);
        tvStat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        top.addView(tvStat);
        card.addView(top);

        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(SettingsTheme.pillBadge(ctx, 0xFF131D31));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, SettingsTheme.dp(ctx, 8));
        trackLp.topMargin = SettingsTheme.dp(ctx, 10);

        float used = Math.max(0.05f, Math.min(1f, usedRatio));
        View fill = new View(ctx);
        fill.setBackground(SettingsTheme.brandBadge(ctx));
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, used));
        View rest = new View(ctx);
        track.addView(rest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f - used));

        card.addView(track, trackLp);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = SettingsTheme.dp(ctx, 16);
        clp.rightMargin = SettingsTheme.dp(ctx, 16);
        clp.topMargin = SettingsTheme.dp(ctx, 8);
        clp.bottomMargin = SettingsTheme.dp(ctx, 8);
        container.addView(card, clp);
    }

    private static RamBreakdown readRamBreakdown() {
        long totalKb = 0;
        long freeKb = 0;
        long availKb = 0;
        long buffersKb = 0;
        long cachedKb = 0;
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader("/proc/meminfo"));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("MemTotal:")) totalKb = parseKb(line);
                else if (line.startsWith("MemFree:")) freeKb = parseKb(line);
                else if (line.startsWith("MemAvailable:")) availKb = parseKb(line);
                else if (line.startsWith("Buffers:")) buffersKb = parseKb(line);
                else if (line.startsWith("Cached:")) cachedKb = parseKb(line);
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
        }
        long cacheTotalKb = buffersKb + cachedKb;
        if (availKb <= 0) availKb = freeKb + cacheTotalKb;
        long activeUsedKb = Math.max(0, totalKb - freeKb - cacheTotalKb);
        return new RamBreakdown(
                totalKb / 1024L,
                activeUsedKb / 1024L,
                cacheTotalKb / 1024L,
                availKb / 1024L);
    }

    private static long parseKb(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length >= 2) {
            try { return Long.parseLong(parts[1]); } catch (Throwable ignored) {}
        }
        return 0;
    }

    private static final class StorageData {
        final String summary;
        final float usedRatio;
        StorageData(String summary, float usedRatio) {
            this.summary = summary;
            this.usedRatio = usedRatio;
        }
    }

    private StorageData getStorageInfo() {
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            double totalGb = (sf.getBlockCountLong() * sf.getBlockSizeLong()) / (1024.0 * 1024.0 * 1024.0);
            double availGb = (sf.getAvailableBlocksLong() * sf.getBlockSizeLong()) / (1024.0 * 1024.0 * 1024.0);
            float ratio = totalGb > 0 ? (float) ((totalGb - availGb) / totalGb) : 0f;
            return new StorageData(
                    String.format(Locale.US, "%.1f GB %s %.1f GB",
                            availGb, AexStrings.t("free of", "bebas dari"), totalGb),
                    ratio);
        } catch (Throwable ignored) {
            return new StorageData("--", 0.5f);
        }
    }
}
