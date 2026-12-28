package com.aex.tv.launcher;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Dynamic tvOS-style atmospheric backdrop that smoothly shifts its color bloom
 * to harmonize with the dominant color of the focused application.
 */
public final class AdaptiveBackdropView extends View {
    private static final int BASE_TOP = 0xFF0A1020;
    private static final int BASE_BOTTOM = 0xFF050811;
    private static final int AEX_ACCENT = 0xFF38BDF8;

    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint primaryBloomPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint secondaryBloomPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint topScrimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();

    private int currentTint = 0xFF4F8CFF;
    private ValueAnimator animator;
    private int cachedW = 0;
    private int cachedH = 0;

    public AdaptiveBackdropView(Context ctx) {
        super(ctx);
    }

    public void setAccentColor(int targetColor, boolean animate) {
        if (targetColor == currentTint) return;
        if (animator != null) animator.cancel();

        if (!animate) {
            currentTint = targetColor;
            rebuildDynamicShader();
            invalidate();
            return;
        }

        final int fromColor = currentTint;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(420);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float f = (Float) animation.getAnimatedValue();
                currentTint = (Integer) argbEvaluator.evaluate(f, fromColor, targetColor);
                rebuildDynamicShader();
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cachedW = w;
        cachedH = h;
        if (w <= 0 || h <= 0) return;

        basePaint.setShader(new LinearGradient(
                0f, 0f, w * 0.4f, h,
                BASE_TOP, BASE_BOTTOM, Shader.TileMode.CLAMP));

        secondaryBloomPaint.setShader(new RadialGradient(
                w * 0.86f, h * 0.88f, Math.max(w, h) * 0.62f,
                new int[]{withAlpha(AEX_ACCENT, 52), withAlpha(0xFF4F8CFF, 22), Color.TRANSPARENT},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));

        topScrimPaint.setShader(new LinearGradient(
                0f, 0f, 0f, h * 0.22f,
                withAlpha(0xFF03050A, 120), Color.TRANSPARENT, Shader.TileMode.CLAMP));

        rebuildDynamicShader();
    }

    private void rebuildDynamicShader() {
        if (cachedW <= 0 || cachedH <= 0) return;
        float r = Math.max(cachedW, cachedH) * 0.72f;
        primaryBloomPaint.setShader(new RadialGradient(
                cachedW * 0.26f, cachedH * 0.22f, r,
                new int[]{withAlpha(currentTint, 98), withAlpha(currentTint, 34), Color.TRANSPARENT},
                new float[]{0f, 0.46f, 1f},
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        canvas.drawRect(0f, 0f, w, h, basePaint);
        canvas.drawRect(0f, 0f, w, h, primaryBloomPaint);
        canvas.drawRect(0f, 0f, w, h, secondaryBloomPaint);
        canvas.drawRect(0f, 0f, w, h, topScrimPaint);
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }
}
