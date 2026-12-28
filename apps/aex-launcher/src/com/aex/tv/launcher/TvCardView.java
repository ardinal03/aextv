package com.aex.tv.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Full-bleed 16:10 vivid tvOS app tile with:
 * - Official TV banner support (full-bleed) OR vibrant color-extracted gradient surface
 * - Subtle top-left specular glass sheen & depth shading
 * - Crisp luminous rim + smooth 1.08x elevation lift on focus
 * - Floating label cleanly positioned underneath the tile
 */
public final class TvCardView extends LinearLayout {
    public interface OnFocusCallback {
        void onCardFocused(AppEntry entry);
    }

    private final FrameLayout cardSurface;
    private final View focusOverlay;
    private final Drawable idleRim;
    private final Drawable focusedRim;
    private final TextView titleView;
    private final float cornerRadiusPx;
    private boolean isCardFocused = false;

    public TvCardView(
            final Context ctx,
            final AppEntry entry,
            int cardHeightPx,
            final OnFocusCallback focusCallback) {
        super(ctx);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setFocusable(true);
        setFocusableInTouchMode(false);
        setClickable(true);
        setLongClickable(true);
        setClipChildren(false);
        setClipToPadding(false);

        cornerRadiusPx = AexTheme.dp(ctx, 8);

        // Card Surface (16:10 clipped container with native elevation shadow)
        cardSurface = new FrameLayout(ctx);
        cardSurface.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });
        cardSurface.setClipToOutline(true);

        if (entry.banner != null) {
            ImageView bannerView = new ImageView(ctx);
            bannerView.setImageDrawable(entry.banner);
            bannerView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cardSurface.addView(bannerView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            // Vivid full-bleed color surface + subtle tvOS specular sheen
            cardSurface.setBackground(new VividCardBackground(entry.colors.cardStart, entry.colors.cardEnd));

            // Soft luminous radial halo behind icon so any emblem pops cleanly
            View halo = new View(ctx);
            halo.setBackground(new SoftHaloDrawable());
            int haloSize = AexTheme.dp(ctx, 112);
            cardSurface.addView(halo, new FrameLayout.LayoutParams(haloSize, haloSize, Gravity.CENTER));

            // Crisp generous centered app emblem
            ImageView iconView = new ImageView(ctx);
            iconView.setImageDrawable(entry.icon);
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int iconSize = AexTheme.dp(ctx, 68);
            cardSurface.addView(iconView, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        }

        // Subtle pin indicator dot in top-right if pinned
        if (entry.isPinned) {
            View pinDot = new View(ctx);
            pinDot.setBackground(AexTheme.pinBadgeDrawable(ctx));
            int dotSize = AexTheme.dp(ctx, 8);
            FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(dotSize, dotSize, Gravity.TOP | Gravity.END);
            int m = AexTheme.dp(ctx, 10);
            pLp.setMargins(m, m, m, m);
            cardSurface.addView(pinDot, pLp);
        }

        // Rim overlay (cached idle/focused drawables to minimize allocations on D-pad nav)
        idleRim = new RimDrawable(ctx, cornerRadiusPx, false);
        focusedRim = new RimDrawable(ctx, cornerRadiusPx, true);
        focusOverlay = new View(ctx);
        focusOverlay.setBackground(idleRim);
        cardSurface.addView(focusOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        addView(cardSurface, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cardHeightPx));

        // Floating label cleanly OUTSIDE & BELOW the tile
        titleView = new TextView(ctx);
        titleView.setText(entry.label);
        titleView.setTextColor(0x9EE2E8F0);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleView.setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL);
        titleView.setGravity(Gravity.CENTER);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(4f, 0f, 1.5f, 0xAA000000);

        LayoutParams titleLp = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = AexTheme.dp(ctx, 10);
        addView(titleView, titleLp);

        setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                applyFocusState(ctx, hasFocus);
                if (hasFocus && focusCallback != null) {
                    focusCallback.onCardFocused(entry);
                }
            }
        });
    }

    private void applyFocusState(Context ctx, boolean focused) {
        if (isCardFocused == focused) return;
        isCardFocused = focused;

        focusOverlay.setBackground(focused ? focusedRim : idleRim);
        DecelerateInterpolator interp = new DecelerateInterpolator();

        cardSurface.animate()
                .scaleX(focused ? 1.08f : 1.0f)
                .scaleY(focused ? 1.08f : 1.0f)
                .setDuration(150)
                .setInterpolator(interp)
                .start();
        cardSurface.setElevation(focused ? AexTheme.dp(ctx, 18) : AexTheme.dp(ctx, 2));

        titleView.setTextColor(focused ? 0xFFFFFFFF : 0x9EE2E8F0);
        titleView.setTypeface(Typeface.SANS_SERIF, focused ? Typeface.BOLD : Typeface.NORMAL);
        titleView.animate()
                .translationY(focused ? AexTheme.dp(ctx, 5) : 0f)
                .setDuration(150)
                .setInterpolator(interp)
                .start();
    }

    private static final class VividCardBackground extends Drawable {
        private final int startColor;
        private final int endColor;
        private final Paint gradPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Paint shadePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

        VividCardBackground(int startColor, int endColor) {
            this.startColor = startColor;
            this.endColor = endColor;
        }

        @Override
        protected void onBoundsChange(Rect b) {
            super.onBoundsChange(b);
            if (b.width() <= 0 || b.height() <= 0) return;

            gradPaint.setShader(new LinearGradient(
                    0f, 0f, b.width(), b.height(),
                    startColor, endColor, Shader.TileMode.CLAMP));

            sheenPaint.setShader(new RadialGradient(
                    b.width() * 0.22f, b.height() * 0.08f, b.width() * 0.85f,
                    new int[]{0x38FFFFFF, 0x0CFFFFFF, Color.TRANSPARENT},
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP));

            shadePaint.setShader(new LinearGradient(
                    0f, b.height() * 0.55f, 0f, b.height(),
                    Color.TRANSPARENT, 0x44000000, Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            canvas.drawRect(b, gradPaint);
            canvas.drawRect(b, sheenPaint);
            canvas.drawRect(b, shadePaint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    private static final class SoftHaloDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

        @Override
        protected void onBoundsChange(Rect b) {
            super.onBoundsChange(b);
            if (b.width() <= 0 || b.height() <= 0) return;
            paint.setShader(new RadialGradient(
                    b.exactCenterX(), b.exactCenterY(), b.width() * 0.5f,
                    new int[]{0x32FFFFFF, 0x10FFFFFF, Color.TRANSPARENT},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            canvas.drawRect(getBounds(), paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class RimDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius;
        private final float strokeWidth;

        RimDrawable(Context ctx, float radius, boolean focused) {
            this.radius = radius;
            this.strokeWidth = AexTheme.dp(ctx, focused ? 2.5f : 1.0f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeWidth);
            paint.setColor(focused ? 0xF0FFFFFF : 0x24FFFFFF);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float inset = strokeWidth / 2f;
            RectF rf = new RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
            canvas.drawRoundRect(rf, radius, radius, paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
