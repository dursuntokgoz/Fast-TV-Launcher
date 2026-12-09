package com.dursun.atvlauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/**
 * Extracts a refined, muted dark brand tint from an app icon/banner
 * so cards look cohesive and editorial instead of muddy or neon.
 */
public final class ColorExtractor {

    private static final int FALLBACK_DARK = 0xFF1E222B;
    private static final Map<String, Integer> CACHE = new HashMap<>();

    private ColorExtractor() {}

    public static int getRefinedCardColor(String pkg, Drawable drawable) {
        Integer cached = CACHE.get(pkg);
        if (cached != null) {
            return cached;
        }

        int color = FALLBACK_DARK;
        if (drawable != null) {
            try {
                int size = 24;
                Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                int oldL = drawable.getBounds().left;
                int oldT = drawable.getBounds().top;
                int oldR = drawable.getBounds().right;
                int oldB = drawable.getBounds().bottom;

                drawable.setBounds(0, 0, size, size);
                drawable.draw(canvas);
                drawable.setBounds(oldL, oldT, oldR, oldB);

                double sumR = 0, sumG = 0, sumB = 0, totalWeight = 0;
                float[] hsv = new float[3];
                for (int y = 0; y < size; y += 2) {
                    for (int x = 0; x < size; x += 2) {
                        int px = bmp.getPixel(x, y);
                        int a = Color.alpha(px);
                        if (a < 140) continue;
                        int r = Color.red(px);
                        int g = Color.green(px);
                        int b = Color.blue(px);
                        if ((r > 235 && g > 235 && b > 235) || (r < 18 && g < 18 && b < 18)) {
                            continue;
                        }
                        Color.RGBToHSV(r, g, b, hsv);
                        double weight = 0.25d + hsv[1];
                        sumR += r * weight;
                        sumG += g * weight;
                        sumB += b * weight;
                        totalWeight += weight;
                    }
                }
                bmp.recycle();

                if (totalWeight > 0) {
                    int avgR = clampByte((int) Math.round(sumR / totalWeight));
                    int avgG = clampByte((int) Math.round(sumG / totalWeight));
                    int avgB = clampByte((int) Math.round(sumB / totalWeight));
                    Color.RGBToHSV(avgR, avgG, avgB, hsv);

                    // Clamp saturation and value into a mature dark TV palette
                    hsv[1] = Math.max(0.18f, Math.min(0.50f, hsv[1] * 0.72f));
                    hsv[2] = Math.max(0.22f, Math.min(0.34f, hsv[2] * 0.58f));
                    color = Color.HSVToColor(hsv);
                }
            } catch (Exception ignored) {
                color = FALLBACK_DARK;
            }
        }

        CACHE.put(pkg, color);
        return color;
    }

    public static int scaleColor(int color, float factor) {
        int r = clampByte(Math.round(Color.red(color) * factor));
        int g = clampByte(Math.round(Color.green(color) * factor));
        int b = clampByte(Math.round(Color.blue(color) * factor));
        return Color.argb(Color.alpha(color), r, g, b);
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int clampByte(int val) {
        return Math.max(0, Math.min(255, val));
    }
}
