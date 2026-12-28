package com.aex.tv.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AppRepository {
    private static final String PREFS = "aex_launcher_prefs";
    private static final String KEY_PINNED = "pinned_pkgs";
    private static final String KEY_HIDDEN = "hidden_pkgs";

    private final Context ctx;
    private final PackageManager pm;
    private final SharedPreferences prefs;

    public AppRepository(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.pm = this.ctx.getPackageManager();
        this.prefs = this.ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public Set<String> getPinned() {
        return new HashSet<String>(prefs.getStringSet(KEY_PINNED, Collections.<String>emptySet()));
    }

    public Set<String> getHidden() {
        return new HashSet<String>(prefs.getStringSet(KEY_HIDDEN, Collections.<String>emptySet()));
    }

    public void togglePin(String pkg) {
        Set<String> set = getPinned();
        if (set.contains(pkg)) {
            set.remove(pkg);
        } else {
            set.add(pkg);
        }
        prefs.edit().putStringSet(KEY_PINNED, set).apply();
    }

    public void hideApp(String pkg) {
        Set<String> set = getHidden();
        set.add(pkg);
        prefs.edit().putStringSet(KEY_HIDDEN, set).apply();
    }

    public void unhideAll() {
        prefs.edit().remove(KEY_HIDDEN).apply();
    }

    public List<AppEntry> loadApps(boolean includeHidden) {
        Set<String> pinned = getPinned();
        Set<String> hidden = getHidden();
        String selfPkg = ctx.getPackageName();

        Map<String, ResolveInfo> merged = new LinkedHashMap<String, ResolveInfo>();
        collectByCategory(Intent.CATEGORY_LEANBACK_LAUNCHER, merged);
        collectByCategory(Intent.CATEGORY_LAUNCHER, merged);

        List<AppEntry> result = new ArrayList<AppEntry>();
        for (Map.Entry<String, ResolveInfo> e : merged.entrySet()) {
            String pkg = e.getKey();
            if (selfPkg.equals(pkg)) continue;
            if (!includeHidden && hidden.contains(pkg)) continue;

            ResolveInfo ri = e.getValue();
            CharSequence rawLabel = ri.loadLabel(pm);
            String label = rawLabel != null ? rawLabel.toString().trim() : pkg;
            if (label.isEmpty()) label = pkg;

            Drawable icon = null;
            try {
                icon = ri.loadIcon(pm);
            } catch (Throwable ignored) {}
            if (icon == null) {
                icon = pm.getDefaultActivityIcon();
            }

            Drawable banner = null;
            try {
                banner = ri.activityInfo.loadBanner(pm);
                if (banner == null) {
                    banner = ri.activityInfo.applicationInfo.loadBanner(pm);
                }
            } catch (Throwable ignored) {}

            ColorExtractor.AppColors colors = ColorExtractor.extract(icon, pkg);
            boolean isSys = (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;

            result.add(new AppEntry(
                    pkg,
                    ri.activityInfo.name,
                    label,
                    icon,
                    banner,
                    colors,
                    isSys,
                    pinned.contains(pkg)));
        }

        Collections.sort(result, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                if (a.isPinned != b.isPinned) {
                    return a.isPinned ? -1 : 1;
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return result;
    }

    private void collectByCategory(String category, Map<String, ResolveInfo> out) {
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(category);
        List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
        if (list == null) return;
        for (ResolveInfo ri : list) {
            if (ri == null || ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (!out.containsKey(pkg)) {
                out.put(pkg, ri);
            }
        }
    }

    public boolean launchApp(AppEntry entry) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(new ComponentName(entry.packageName, entry.activityName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(intent);
            return true;
        } catch (Throwable ignored) {
            try {
                Intent fallback = pm.getLaunchIntentForPackage(entry.packageName);
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(fallback);
                    return true;
                }
            } catch (Throwable ignored2) {}
            return false;
        }
    }

    public void openStbSettings() {
        String[][] targets = new String[][]{
                {"com.aex.tv.settings", "com.aex.tv.settings.SettingsActivity"},
                {"com.zte.iptvclient.android.settings", "com.zte.iptvclient.android.settings.activity.MainActivity"}
        };
        for (String[] t : targets) {
            try {
                Intent i;
                if (t[1] != null) {
                    i = new Intent();
                    i.setComponent(new ComponentName(t[0], t[1]));
                } else {
                    i = pm.getLaunchIntentForPackage(t[0]);
                }
                if (i != null) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    return;
                }
            } catch (Throwable ignored) {}
        }
        try {
            Intent fallback = new Intent(android.provider.Settings.ACTION_SETTINGS);
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(fallback);
        } catch (Throwable ignored) {}
    }
}
