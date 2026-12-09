package com.dursun.atvlauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/**
 * Extracts curated luxury studio tones and luminous ambient backlight colors
 * from app artwork while eliminating muddy olive/brown artifacts.
 */
public final class ColorExtractor {

    private static final int FALLBACK_STUDIO_BASE = 0xFF161B26;
    private static final int FALLBACK_GLOW_COLOR = 0xFF4A74B8;

    private static final Map<String, int[]> PALETTE_CACHE = new HashMap<>();

    private ColorExtractor() {}

    /**
     * Returns [studioBaseColor, ambientGlowColor].
     */
    public static int[] getStudioPalette(String pkg, Drawable drawable) {
        int[] cached = PALETTE_CACHE.get(pkg);
        if (cached != null) {
            return cached;
        }

        int studioBase = FALLBACK_STUDIO_BASE;
        int ambientGlow = FALLBACK_GLOW_COLOR;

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
                        if ((r > 236 && g > 236 && b > 236) || (r < 18 && g < 18 && b < 18)) {
                            continue;
                        }
                        Color.RGBToHSV(r, g, b, hsv);
                        double weight = 0.20d + (hsv[1] * 1.35d);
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

                    float hue = hsv[0];
                    float sat = hsv[1];
                    float val = hsv[2];

                    // Eliminate murky olive / khaki / brown tones -> cool obsidian slate
                    if (hue >= 42f && hue <= 85f && sat < 0.65f) {
                        studioBase = FALLBACK_STUDIO_BASE;
                        ambientGlow = FALLBACK_GLOW_COLOR;
                    } else {
                        float[] baseHsv = new float[]{
                                hue,
                                clampFloat(sat * 0.58f, 0.16f, 0.34f),
                                clampFloat(val * 0.42f, 0.13f, 0.21f)
                        };
                        studioBase = Color.HSVToColor(baseHsv);

                        float[] glowHsv = new float[]{
                                hue,
                                clampFloat(sat * 0.92f, 0.42f, 0.72f),
                                clampFloat(Math.max(val, 0.62f), 0.58f, 0.80f)
                        };
                        ambientGlow = Color.HSVToColor(glowHsv);
                    }
                }
            } catch (Exception ignored) {
                studioBase = FALLBACK_STUDIO_BASE;
                ambientGlow = FALLBACK_GLOW_COLOR;
            }
        }

        int[] pair = new int[]{studioBase, ambientGlow};
        PALETTE_CACHE.put(pkg, pair);
        return pair;
    }

    public static int getStudioBaseColor(String pkg, Drawable drawable) {
        return getStudioPalette(pkg, drawable)[0];
    }

    public static int getAmbientGlowColor(String pkg, Drawable drawable) {
        return getStudioPalette(pkg, drawable)[1];
    }

    public static int getRefinedCardColor(String pkg, Drawable drawable) {
        return getStudioBaseColor(pkg, drawable);
    }

    public static int scaleColor(int color, float factor) {
        int r = clampByte(Math.round(Color.red(color) * factor));
        int g = clampByte(Math.round(Color.green(color) * factor));
        int b = clampByte(Math.round(Color.blue(color) * factor));
        return Color.argb(Color.alpha(color), r, g, b);
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(clampByte(alpha), Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int clampByte(int val) {
        return Math.max(0, Math.min(255, val));
    }

    private static float clampFloat(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }
}
