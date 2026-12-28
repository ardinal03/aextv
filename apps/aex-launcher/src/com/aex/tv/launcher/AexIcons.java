package com.aex.tv.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Crisp anti-aliased vector Canvas icons for 10-foot TV UI (0 KB asset footprint). */
public final class AexIcons {
    private AexIcons() {}

    public static Drawable wifi(final int color) {
        return new VectorIcon(color) {
            @Override
            protected void drawIcon(Canvas c, float w, float h, Paint p) {
                float cx = w * 0.5f;
                float cy = h * 0.78f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.SQUARE);
                p.setStrokeWidth(w * 0.09f);

                float[] radii = new float[]{w * 0.42f, w * 0.28f, w * 0.15f};
                for (float r : radii) {
                    RectF rf = new RectF(cx - r, cy - r, cx + r, cy + r);
                    c.drawArc(rf, 225f, 90f, false, p);
                }
                p.setStyle(Paint.Style.FILL);
                float d = w * 0.06f;
                c.drawRect(cx - d, cy - d, cx + d, cy + d, p);
            }
        };
    }

    public static Drawable settings(final int color) {
        return new VectorIcon(color) {
            @Override
            protected void drawIcon(Canvas c, float w, float h, Paint p) {
                float cx = w * 0.5f;
                float cy = h * 0.5f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(w * 0.095f);
                c.drawCircle(cx, cy, w * 0.25f, p);

                p.setStyle(Paint.Style.FILL);
                float toothW = w * 0.11f;
                float toothH = w * 0.12f;
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45f, cx, cy);
                    c.drawRect(cx - toothW / 2f, cy - w * 0.42f, cx + toothW / 2f, cy - w * 0.42f + toothH, p);
                    c.restore();
                }
            }
        };
    }

    public static Drawable memory(final int color) {
        return new VectorIcon(color) {
            @Override
            protected void drawIcon(Canvas c, float w, float h, Paint p) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(w * 0.085f);
                float pad = w * 0.22f;
                c.drawRect(pad, pad, w - pad, h - pad, p);

                p.setStyle(Paint.Style.FILL);
                float inner = w * 0.36f;
                c.drawRect(inner, inner, w - inner, h - inner, p);

                // Crisp chip pins on all 4 sides
                float pinW = w * 0.07f;
                float pinL = w * 0.12f;
                float[] pos = new float[]{0.34f, 0.50f, 0.66f};
                for (float t : pos) {
                    c.drawRect(w * t - pinW / 2f, pad - pinL, w * t + pinW / 2f, pad, p);
                    c.drawRect(w * t - pinW / 2f, h - pad, w * t + pinW / 2f, h - pad + pinL, p);
                    c.drawRect(pad - pinL, h * t - pinW / 2f, pad, h * t + pinW / 2f, p);
                    c.drawRect(w - pad, h * t - pinW / 2f, w - pad + pinL, h * t + pinW / 2f, p);
                }
            }
        };
    }

    public static Drawable power(final int color) {
        return new VectorIcon(color) {
            @Override
            protected void drawIcon(Canvas c, float w, float h, Paint p) {
                float cx = w * 0.5f;
                float cy = h * 0.53f;
                float r = w * 0.30f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.SQUARE);
                p.setStrokeWidth(w * 0.095f);
                RectF rf = new RectF(cx - r, cy - r, cx + r, cy + r);
                c.drawArc(rf, -55f, 290f, false, p);
                c.drawLine(cx, h * 0.16f, cx, h * 0.48f, p);
            }
        };
    }

    private abstract static class VectorIcon extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        VectorIcon(int color) {
            paint.setColor(color);
        }

        protected abstract void drawIcon(Canvas c, float w, float h, Paint p);

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            canvas.save();
            canvas.translate(b.left, b.top);
            drawIcon(canvas, b.width(), b.height(), paint);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
