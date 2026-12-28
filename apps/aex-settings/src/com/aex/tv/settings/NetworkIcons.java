package com.aex.tv.settings;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Crisp zero-asset vector Canvas icons for AEX Network Settings:
 * - 4-level curved Wi-Fi signal strength arcs (replaces raw ASCII block bars)
 * - Minimalist padlock icon for WPA/secured networks
 * - Ethernet LAN icon & glowing live status indicator dot
 */
public final class NetworkIcons {
    private NetworkIcons() {}

    /** Level 0..4 Wi-Fi signal strength arcs. */
    public static Drawable wifiSignal(final int level, final int activeColor, final int dimColor) {
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float w = b.width();
                float h = b.height();
                if (w <= 0 || h <= 0) return;

                c.save();
                c.translate(b.left, b.top);
                float cx = w * 0.50f;
                float cy = h * 0.78f;

                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(Math.max(2f, w * 0.095f));

                float[] radii = new float[]{w * 0.16f, w * 0.29f, w * 0.43f};
                for (int i = 0; i < radii.length; i++) {
                    boolean lit = level >= (i + 2);
                    p.setColor(lit ? activeColor : dimColor);
                    float r = radii[i];
                    c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 225f, 90f, false, p);
                }

                p.setStyle(Paint.Style.FILL);
                p.setColor(level >= 1 ? activeColor : dimColor);
                c.drawCircle(cx, cy, Math.max(2f, w * 0.068f), p);
                c.restore();
            }

            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** Crisp padlock icon for secured Wi-Fi networks. */
    public static Drawable padlock(final int color) {
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float w = b.width();
                float h = b.height();
                if (w <= 0 || h <= 0) return;

                c.save();
                c.translate(b.left, b.top);
                p.setColor(color);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1.6f, w * 0.12f));
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);

                // Shackle arch
                c.drawArc(new RectF(w * 0.28f, h * 0.12f, w * 0.72f, h * 0.56f), 180f, 180f, false, p);
                c.drawLine(w * 0.28f, h * 0.34f, w * 0.28f, h * 0.46f, p);
                c.drawLine(w * 0.72f, h * 0.34f, w * 0.72f, h * 0.46f, p);

                // Lock body
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(w * 0.18f, h * 0.44f, w * 0.82f, h * 0.88f),
                        w * 0.12f, w * 0.12f, p);
                c.restore();
            }

            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** Clean RJ45 Ethernet icon. */
    public static Drawable ethernet(final int color) {
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float w = b.width();
                float h = b.height();
                if (w <= 0 || h <= 0) return;

                c.save();
                c.translate(b.left, b.top);
                p.setColor(color);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(2f, w * 0.09f));
                p.setStrokeJoin(Paint.Join.ROUND);

                c.drawRoundRect(new RectF(w * 0.14f, h * 0.18f, w * 0.86f, h * 0.82f),
                        w * 0.10f, w * 0.10f, p);
                // Pins
                float py0 = h * 0.20f;
                float py1 = h * 0.42f;
                c.drawLine(w * 0.32f, py0, w * 0.32f, py1, p);
                c.drawLine(w * 0.50f, py0, w * 0.50f, py1, p);
                c.drawLine(w * 0.68f, py0, w * 0.68f, py1, p);
                c.restore();
            }

            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** Crisp glowing status indicator dot. */
    public static Drawable statusDot(final int color) {
        return new Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float r = Math.min(b.width(), b.height()) * 0.5f;
                if (r <= 0) return;
                p.setStyle(Paint.Style.FILL);
                p.setColor((color & 0x00FFFFFF) | 0x38000000);
                c.drawCircle(b.exactCenterX(), b.exactCenterY(), r, p);
                p.setColor(color);
                c.drawCircle(b.exactCenterX(), b.exactCenterY(), r * 0.52f, p);
            }

            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }
}
