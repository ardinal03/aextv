package com.aex.tv.launcher;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

public final class AexTheme {
    public static final int BG_BASE = 0xFF070A10;
    public static final int ACCENT_BLUE = 0xFF4F8CFF;
    public static final int ACCENT_CYAN = 0xFF38BDF8;
    public static final int TEXT_PRIMARY = 0xFFF8FAFC;
    public static final int TEXT_MUTED = 0x99E2E8F0;
    public static final int STATUS_ONLINE = 0xFF4ADE80;
    public static final int STATUS_OFFLINE = 0x8094A3B8;

    private AexTheme() {}

    public static int dp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable brandBadge(Context ctx) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{ACCENT_BLUE, ACCENT_CYAN});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 5));
        return d;
    }

    public static GradientDrawable headerIconBg(Context ctx, boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 8));
        d.setColor(focused ? 0x33FFFFFF : 0x00000000);
        if (focused) {
            d.setStroke(dp(ctx, 1.5f), 0xCCFFFFFF);
        }
        return d;
    }

    public static GradientDrawable pinBadgeDrawable(Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(0xEEFFFFFF);
        return d;
    }
}
