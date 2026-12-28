package com.aex.tv.launcher;

import android.graphics.drawable.Drawable;

public final class AppEntry {
    public final String packageName;
    public final String activityName;
    public final String label;
    public final Drawable icon;
    public final Drawable banner;
    public final ColorExtractor.AppColors colors;
    public final boolean isSystemApp;
    public final boolean isPinned;

    public AppEntry(
            String packageName,
            String activityName,
            String label,
            Drawable icon,
            Drawable banner,
            ColorExtractor.AppColors colors,
            boolean isSystemApp,
            boolean isPinned) {
        this.packageName = packageName;
        this.activityName = activityName;
        this.label = label;
        this.icon = icon;
        this.banner = banner;
        this.colors = colors;
        this.isSystemApp = isSystemApp;
        this.isPinned = isPinned;
    }
}
