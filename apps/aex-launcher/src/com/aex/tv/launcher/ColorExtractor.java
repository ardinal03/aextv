package com.aex.tv.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

/**
 * Lightweight pure-Java vibrant palette extractor for full-bleed tvOS tiles
 * and dynamic adaptive backdrops (zero external dependencies).
 */
public final class ColorExtractor {
    public static final class AppColors {
        public final int cardStart;
        public final int cardEnd;
        public final int backdropTint;

        public AppColors(int cardStart, int cardEnd, int backdropTint) {
            this.cardStart = cardStart;
            this.cardEnd = cardEnd;
            this.backdropTint = backdropTint;
        }
    }

    // Modern curated fallback hues when an app icon is monochrome
    private static final int[] FALLBACK_HUES = new int[]{
            0xFF2563EB, // AEX Electric Blue
            0xFF0EA5E9, // AEX Cyan
            0xFF6366F1, // Indigo
            0xFF8B5CF6, // Violet
            0xFF14B8A6, // Teal
            0xFFEC4899  // Rose
    };

    private ColorExtractor() {}

    public static AppColors extract(Drawable icon, String seedKey) {
        int vibrant = sampleDominantVibrant(icon);
        if (vibrant == 0) {
            int idx = Math.abs((seedKey != null ? seedKey.hashCode() : 0)) % FALLBACK_HUES.length;
            vibrant = FALLBACK_HUES[idx];
        }

        float[] hsv = new float[3];
        Color.colorToHSV(vibrant, hsv);
        float hue = hsv[0];
        float sat = Math.max(0.55f, Math.min(0.88f, hsv[1]));

        // Rich luminous top-left -> deeper analogous bottom-right (classic tvOS card richness)
        float[] startHsv = new float[]{hue, sat * 0.85f, 0.56f};
        float[] endHsv = new float[]{(hue + 18f) % 360f, Math.min(0.95f, sat * 1.05f), 0.24f};
        float[] bgHsv = new float[]{hue, Math.min(0.90f, sat * 0.95f), 0.68f};

        return new AppColors(
                Color.HSVToColor(255, startHsv),
                Color.HSVToColor(255, endHsv),
                Color.HSVToColor(255, bgHsv)
        );
    }

    private static int sampleDominantVibrant(Drawable drawable) {
        if (drawable == null) return 0;
        Bitmap bmp = null;
        try {
            int size = 24;
            bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(c);

            int buckets = 24;
            float[] score = new float[buckets];
            float[] sumR = new float[buckets];
            float[] sumG = new float[buckets];
            float[] sumB = new float[buckets];
            float[] hsv = new float[3];

            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int px = bmp.getPixel(x, y);
                    int a = Color.alpha(px);
                    if (a < 180) continue;

                    Color.colorToHSV(px, hsv);
                    float s = hsv[1];
                    float v = hsv[2];
                    if (s < 0.22f || v < 0.18f) continue;

                    int b = ((int) (hsv[0] / 15f)) % buckets;
                    float weight = (s * s) * (0.4f + 0.6f * v);
                    score[b] += weight;
                    sumR[b] += Color.red(px) * weight;
                    sumG[b] += Color.green(px) * weight;
                    sumB[b] += Color.blue(px) * weight;
                }
            }

            int best = -1;
            float bestScore = 0.8f;
            for (int i = 0; i < buckets; i++) {
                if (score[i] > bestScore) {
                    bestScore = score[i];
                    best = i;
                }
            }
            if (best < 0) return 0;

            int r = Math.min(255, Math.round(sumR[best] / score[best]));
            int g = Math.min(255, Math.round(sumG[best] / score[best]));
            int bl = Math.min(255, Math.round(sumB[best] / score[best]));
            return Color.rgb(r, g, bl);
        } catch (Throwable ignored) {
            return 0;
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }
}
