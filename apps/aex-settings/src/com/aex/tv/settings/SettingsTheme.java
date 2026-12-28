package com.aex.tv.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * AEX Settings v2.0 — tvOS Floating Minimalist Design System.
 * Zero stiff boxes on idle rows, crisp Electric Blue focus highlight,
 * visual ON/OFF toggle switches, and zero-allocation cached focus states.
 */
public final class SettingsTheme {
    public static final int BG_BASE = 0xFF070A10;
    public static final int BG_SIDEBAR = 0xD90A101D;
    public static final int BG_MODAL = 0xF50D1526;
    public static final int BG_ROW_IDLE = 0x00000000;
    public static final int BG_ROW_FOCUSED = 0xE61B2C4E;
    public static final int BG_NAV_ACTIVE = 0x4438BDF8;
    public static final int DIVIDER = 0x18FFFFFF;
    public static final int BORDER_SUBTLE = 0x26FFFFFF;
    public static final int ACCENT_BLUE = 0xFF4F8CFF;
    public static final int ACCENT_CYAN = 0xFF38BDF8;
    public static final int TEXT_PRIMARY = 0xFFF8FAFC;
    public static final int TEXT_SECONDARY = 0xFF94A3B8;
    public static final int TEXT_MUTED = 0xFF64748B;
    public static final int STATUS_OK = 0xFF4ADE80;
    public static final int STATUS_WARN = 0xFFF59E0B;
    public static final int STATUS_DANGER = 0xFFEF4444;

    private static final DecelerateInterpolator INTERP = new DecelerateInterpolator();

    private SettingsTheme() {}

    public static int dp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }

    public static Drawable backdropDrawable() {
        return new Drawable() {
            private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
            private final Paint bloomA = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
            private final Paint bloomB = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

            @Override
            protected void onBoundsChange(Rect b) {
                super.onBoundsChange(b);
                if (b.width() <= 0 || b.height() <= 0) return;
                basePaint.setShader(new LinearGradient(
                        0f, 0f, b.width() * 0.45f, b.height(),
                        0xFF0B1224, 0xFF050811, Shader.TileMode.CLAMP));
                bloomA.setShader(new RadialGradient(
                        b.width() * 0.22f, b.height() * 0.14f, b.width() * 0.60f,
                        new int[]{0x424F8CFF, 0x164F8CFF, Color.TRANSPARENT},
                        new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
                bloomB.setShader(new RadialGradient(
                        b.width() * 0.88f, b.height() * 0.88f, b.width() * 0.48f,
                        new int[]{0x2E38BDF8, Color.TRANSPARENT},
                        new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            }

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                canvas.drawRect(b, basePaint);
                canvas.drawRect(b, bloomA);
                canvas.drawRect(b, bloomB);
            }

            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.OPAQUE; }
        };
    }

    public static GradientDrawable floatingRowBg(Context ctx, boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 8));
        if (focused) {
            d.setColor(BG_ROW_FOCUSED);
            d.setStroke(dp(ctx, 1.5f), ACCENT_BLUE);
        } else {
            d.setColor(BG_ROW_IDLE);
        }
        return d;
    }

    public static GradientDrawable surfaceCardBg(Context ctx, boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 8));
        d.setColor(focused ? BG_ROW_FOCUSED : 0x80101828);
        d.setStroke(dp(ctx, focused ? 1.5f : 1.0f), focused ? ACCENT_BLUE : 0x1EFFFFFF);
        return d;
    }

    public static GradientDrawable modalBg(Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 10));
        d.setColor(BG_MODAL);
        d.setStroke(dp(ctx, 1.2f), 0x444F8CFF);
        return d;
    }

    public static GradientDrawable buttonBg(Context ctx, boolean primary, boolean destructive, boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 8));
        int accent = destructive ? STATUS_DANGER : ACCENT_BLUE;
        if (focused) {
            d.setColor(accent);
            d.setStroke(dp(ctx, 1.5f), 0xEEFFFFFF);
        } else if (primary) {
            d.setColor((accent & 0x00FFFFFF) | 0x33000000);
            d.setStroke(dp(ctx, 1.0f), accent);
        } else {
            d.setColor(0x22FFFFFF);
            d.setStroke(dp(ctx, 1.0f), 0x26FFFFFF);
        }
        return d;
    }

    public static GradientDrawable navItemBg(Context ctx, boolean selected, boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 8));
        if (focused) {
            d.setColor(ACCENT_BLUE);
        } else if (selected) {
            d.setColor(0x2838BDF8);
            d.setStroke(dp(ctx, 1.0f), 0x4438BDF8);
        } else {
            d.setColor(Color.TRANSPARENT);
        }
        return d;
    }

    public static GradientDrawable brandBadge(Context ctx) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{ACCENT_BLUE, ACCENT_CYAN});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 5));
        return d;
    }

    public static GradientDrawable barTrack(Context ctx, int fillColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(ctx, 2));
        d.setColor(fillColor);
        return d;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 1)));
        lp.leftMargin = dp(ctx, 16);
        lp.rightMargin = dp(ctx, 16);
        v.setLayoutParams(lp);
        return v;
    }

    public static TextView sectionTitle(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setLetterSpacing(0.01f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(ctx, 16);
        lp.bottomMargin = dp(ctx, 4);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static TextView sectionSubtitle(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(TEXT_SECONDARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(ctx, 16);
        lp.bottomMargin = dp(ctx, 18);
        tv.setLayoutParams(lp);
        return tv;
    }

    public static TextView groupHeader(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(ACCENT_CYAN);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(ctx, 16);
        lp.topMargin = dp(ctx, 16);
        lp.bottomMargin = dp(ctx, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    /** Clean tvOS floating row with optional leading drawable & trailing pill/value. */
    public static LinearLayout actionRow(
            final Context ctx,
            Drawable leadingIcon,
            String title,
            String subtitle,
            String trailing,
            int trailingColor,
            View.OnClickListener onClick) {

        final LinearLayout row = buildBaseRow(ctx, leadingIcon, title, subtitle);

        if (trailing != null && !trailing.isEmpty()) {
            TextView tvTrail = new TextView(ctx);
            tvTrail.setText(trailing);
            tvTrail.setTextColor(trailingColor);
            tvTrail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tvTrail.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.leftMargin = dp(ctx, 14);
            row.addView(tvTrail, tlp);
        }

        if (onClick != null) {
            TextView chev = new TextView(ctx);
            chev.setText("›");
            chev.setTextColor(0x6694A3B8);
            chev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            chev.setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.leftMargin = dp(ctx, 10);
            row.addView(chev, clp);
        }

        attachRowFocusAndClick(ctx, row, onClick);
        return row;
    }

    public static LinearLayout actionRow(
            final Context ctx,
            String title,
            String subtitle,
            String trailing,
            int trailingColor,
            View.OnClickListener onClick) {
        return actionRow(ctx, null, title, subtitle, trailing, trailingColor, onClick);
    }

    /** Modern tvOS floating row with a crisp drawn ON/OFF visual toggle switch. */
    public static LinearLayout toggleRow(
            final Context ctx,
            String title,
            String subtitle,
            final boolean checked,
            View.OnClickListener onClick) {

        final LinearLayout row = buildBaseRow(ctx, null, title, subtitle);

        ImageView sw = new ImageView(ctx);
        sw.setImageDrawable(toggleSwitchDrawable(ctx, checked));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 24));
        slp.leftMargin = dp(ctx, 14);
        row.addView(sw, slp);

        attachRowFocusAndClick(ctx, row, onClick);
        return row;
    }

    private static LinearLayout buildBaseRow(
            Context ctx, Drawable leadingIcon, String title, String subtitle) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setFocusableInTouchMode(false);
        row.setClickable(true);
        row.setPadding(dp(ctx, 16), dp(ctx, 13), dp(ctx, 16), dp(ctx, 13));

        if (leadingIcon != null) {
            ImageView iv = new ImageView(ctx);
            iv.setImageDrawable(leadingIcon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int sz = dp(ctx, 32);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(sz, sz);
            ilp.rightMargin = dp(ctx, 14);
            row.addView(iv, ilp);
        }

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT_PRIMARY);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(ctx);
            tvSub.setText(subtitle);
            tvSub.setTextColor(TEXT_SECONDARY);
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvSub.setMaxLines(2);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(ctx, 2);
            textCol.addView(tvSub, slp);
        }

        row.addView(textCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 4);
        row.setLayoutParams(lp);
        return row;
    }

    private static void attachRowFocusAndClick(
            Context ctx, final LinearLayout row, View.OnClickListener onClick) {
        final Drawable idleBg = floatingRowBg(ctx, false);
        final Drawable focusBg = floatingRowBg(ctx, true);
        row.setBackground(idleBg);
        row.setOnClickListener(onClick);
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                row.setBackground(hasFocus ? focusBg : idleBg);
                v.animate()
                        .scaleX(hasFocus ? 1.015f : 1.0f)
                        .scaleY(hasFocus ? 1.015f : 1.0f)
                        .setDuration(110)
                        .setInterpolator(INTERP)
                        .start();
            }
        });
    }

    public static Drawable toggleSwitchDrawable(final Context ctx, final boolean on) {
        return new Drawable() {
            private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float h = b.height();
                float r = dp(ctx, 5);

                trackPaint.setStyle(Paint.Style.FILL);
                trackPaint.setColor(on ? ACCENT_BLUE : 0xFF131D31);
                c.drawRoundRect(new RectF(b.left, b.top, b.right, b.bottom), r, r, trackPaint);

                trackPaint.setStyle(Paint.Style.STROKE);
                trackPaint.setStrokeWidth(dp(ctx, 1));
                trackPaint.setColor(on ? ACCENT_CYAN : 0x33FFFFFF);
                c.drawRoundRect(new RectF(b.left + 1, b.top + 1, b.right - 1, b.bottom - 1), r, r, trackPaint);

                float pad = h * 0.16f;
                float thumbSz = h - pad * 2f;
                float tr = dp(ctx, 3);
                float left = on ? (b.right - pad - thumbSz) : (b.left + pad);
                thumbPaint.setColor(on ? 0xFFFFFFFF : 0xFF94A3B8);
                c.drawRoundRect(new RectF(left, b.top + pad, left + thumbSz, b.bottom - pad), tr, tr, thumbPaint);
            }

            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** Crisp vector sidebar icons. */
    public static Drawable navIcon(final int index, final int color) {
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float w = b.width();
                float h = b.height();
                c.save();
                c.translate(b.left, b.top);
                p.setColor(color);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);

                if (index == 0) { // Wi-Fi
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(w * 0.09f);
                    float cx = w * 0.5f, cy = h * 0.78f;
                    for (float r : new float[]{w * 0.42f, w * 0.27f, w * 0.14f}) {
                        c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 225f, 90f, false, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx, cy, w * 0.06f, p);
                } else if (index == 1) { // Display TV
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(w * 0.09f);
                    c.drawRoundRect(new RectF(w * 0.12f, h * 0.18f, w * 0.88f, h * 0.70f), w * 0.08f, w * 0.08f, p);
                    c.drawLine(w * 0.34f, h * 0.84f, w * 0.66f, h * 0.84f, p);
                    c.drawLine(w * 0.50f, h * 0.70f, w * 0.50f, h * 0.84f, p);
                } else if (index == 2) { // Apps 2x2 grid
                    p.setStyle(Paint.Style.FILL);
                    float s = w * 0.30f;
                    float r = w * 0.06f;
                    c.drawRoundRect(new RectF(w * 0.15f, h * 0.15f, w * 0.15f + s, h * 0.15f + s), r, r, p);
                    c.drawRoundRect(new RectF(w * 0.55f, h * 0.15f, w * 0.55f + s, h * 0.15f + s), r, r, p);
                    c.drawRoundRect(new RectF(w * 0.15f, h * 0.55f, w * 0.15f + s, h * 0.55f + s), r, r, p);
                    c.drawRoundRect(new RectF(w * 0.55f, h * 0.55f, w * 0.55f + s, h * 0.55f + s), r, r, p);
                } else if (index == 3) { // System sliders
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(w * 0.09f);
                    c.drawLine(w * 0.15f, h * 0.30f, w * 0.85f, h * 0.30f, p);
                    c.drawLine(w * 0.15f, h * 0.70f, w * 0.85f, h * 0.70f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(w * 0.36f, h * 0.30f, w * 0.11f, p);
                    c.drawCircle(w * 0.64f, h * 0.70f, w * 0.11f, p);
                } else { // About info
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(w * 0.09f);
                    c.drawCircle(w * 0.5f, h * 0.5f, w * 0.36f, p);
                    c.drawLine(w * 0.5f, h * 0.46f, w * 0.5f, h * 0.68f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(w * 0.5f, h * 0.32f, w * 0.055f, p);
                }
                c.restore();
            }

            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }
}
