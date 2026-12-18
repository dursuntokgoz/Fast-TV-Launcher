package com.dursun.atvlauncher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extracts vibrant, architectural TV-banner color palettes and clean pearl-silver studio
 * surfaces for icon-only apps so every tile looks cohesive, luminous, and high-contrast
 * (zero murky black boxes).
 */
public final class ColorExtractor {

    public static final int STYLE_SCHEMA_VERSION = 3;

    public static final class TileColorStyle {
        public final int topColor;
        public final int bottomColor;
        public final int glowColor;
        public final boolean lightSurface;
        public final boolean needsIconPlate;

        public TileColorStyle(
                int topColor,
                int bottomColor,
                int glowColor,
                boolean lightSurface,
                boolean needsIconPlate) {
            this.topColor = topColor;
            this.bottomColor = bottomColor;
            this.glowColor = glowColor;
            this.lightSurface = lightSurface;
            this.needsIconPlate = needsIconPlate;
        }
    }

    private static final int FALLBACK_STUDIO_BASE = 0xFF1F3A56;
    private static final int FALLBACK_GLOW_COLOR = 0xFF4A86C8;

    private static final int PEARL_TOP = 0xFFF0F3F7;
    private static final int PEARL_BOT = 0xFFDCE3EC;

    private static final int DARK_SLATE_TOP = 0xFF2B3B4E;
    private static final int DARK_SLATE_BOT = 0xFF1A2533;
    private static final int DARK_SLATE_GLOW = 0xFF60A5FA;

    private static final int MAX_CACHE_ENTRIES = 256;

    private static final class CachedEntry {
        final TileColorStyle style;
        final String fingerprint;
        final int[] studioPalette;

        CachedEntry(TileColorStyle style, String fingerprint) {
            this.style = style;
            this.fingerprint = (fingerprint != null && !fingerprint.isEmpty()) ? fingerprint : null;
            int studioBase = style.lightSurface ? FALLBACK_STUDIO_BASE : style.bottomColor;
            this.studioPalette = new int[]{studioBase, style.glowColor};
        }
    }

    private static final ConcurrentHashMap<String, CachedEntry> CACHE = new ConcurrentHashMap<>();

    private ColorExtractor() {}

    private static void putEntryBounded(String pkg, CachedEntry entry) {
        if (CACHE.size() >= MAX_CACHE_ENTRIES && !CACHE.containsKey(pkg)) {
            CACHE.clear();
        }
        CACHE.put(pkg, entry);
    }

    public static void putCachedStyle(String pkg, TileColorStyle style) {
        putCachedStyle(pkg, style, null);
    }

    public static void putCachedStyle(String pkg, TileColorStyle style, String iconFingerprint) {
        if (pkg != null && style != null) {
            String fp = iconFingerprint;
            if (fp == null || fp.isEmpty()) {
                CachedEntry prev = CACHE.get(pkg);
                if (prev != null) fp = prev.fingerprint;
            }
            putEntryBounded(pkg, new CachedEntry(style, fp));
        }
    }

    public static String getCachedFingerprint(String pkg) {
        if (pkg == null) return null;
        CachedEntry entry = CACHE.get(pkg);
        return (entry != null) ? entry.fingerprint : null;
    }

    public static void invalidateIfFingerprintChanged(String pkg, String expectedFingerprint) {
        if (pkg == null || expectedFingerprint == null || expectedFingerprint.isEmpty()) return;
        CachedEntry entry = CACHE.get(pkg);
        if (entry != null && (entry.fingerprint == null || !expectedFingerprint.equals(entry.fingerprint))) {
            CACHE.remove(pkg);
        }
    }

    public static void removeCachedPackage(String pkg) {
        if (pkg == null) return;
        CACHE.remove(pkg);
    }

    public static void clearAllCaches() {
        CACHE.clear();
    }

    public static Map<String, TileColorStyle> snapshotStyleCache() {
        Map<String, TileColorStyle> out = new HashMap<>();
        for (Map.Entry<String, CachedEntry> e : CACHE.entrySet()) {
            out.put(e.getKey(), e.getValue().style);
        }
        return out;
    }

    public static TileColorStyle getVibrantTileStyle(String pkg, Drawable drawable) {
        return getVibrantTileStyle(pkg, drawable, null);
    }

    public static TileColorStyle getVibrantTileStyle(
            String pkg,
            Drawable drawable,
            String iconFingerprint) {
        if (pkg != null) {
            CachedEntry entry = CACHE.get(pkg);
            if (entry != null) {
                if (iconFingerprint != null && !iconFingerprint.isEmpty()
                        && (entry.fingerprint == null || !iconFingerprint.equals(entry.fingerprint))) {
                    CACHE.remove(pkg);
                } else {
                    return entry.style;
                }
            }
        }

        TileColorStyle style = computeVibrantTileStyle(pkg, drawable);
        if (pkg != null) {
            putEntryBounded(pkg, new CachedEntry(style, iconFingerprint));
        }
        return style;
    }

    private static TileColorStyle computeVibrantTileStyle(String pkg, Drawable drawable) {
        if (drawable == null) {
            return new TileColorStyle(DARK_SLATE_TOP, DARK_SLATE_BOT, DARK_SLATE_GLOW, false, false);
        }

        Bitmap bmp = null;
        try {
            int size = 28;
            bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            Drawable.ConstantState cs = drawable.getConstantState();
            Drawable target = (cs != null) ? cs.newDrawable() : null;
            if (target != null && target != drawable) {
                target.setBounds(0, 0, size, size);
                target.draw(canvas);
            } else {
                synchronized (drawable) {
                    int oldL = drawable.getBounds().left;
                    int oldT = drawable.getBounds().top;
                    int oldR = drawable.getBounds().right;
                    int oldB = drawable.getBounds().bottom;
                    drawable.setBounds(0, 0, size, size);
                    drawable.draw(canvas);
                    drawable.setBounds(oldL, oldT, oldR, oldB);
                }
            }

            double sumR = 0, sumG = 0, sumB = 0, colorWeight = 0;
            double sumLum = 0;
            int opaquePixels = 0;
            int colorfulPixels = 0;
            int whitePixels = 0;
            int darkPixels = 0;
            float[] hsv = new float[3];

            for (int y = 0; y < size; y += 2) {
                for (int x = 0; x < size; x += 2) {
                    int px = bmp.getPixel(x, y);
                    int a = Color.alpha(px);
                    if (a < 140) continue;
                    opaquePixels++;

                    int r = Color.red(px);
                    int g = Color.green(px);
                    int b = Color.blue(px);
                    sumLum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
                    Color.RGBToHSV(r, g, b, hsv);

                    if (hsv[2] > 0.88f && hsv[1] < 0.14f) {
                        whitePixels++;
                        continue;
                    }
                    if (hsv[2] < 0.16f) {
                        darkPixels++;
                        continue;
                    }
                    if (hsv[1] >= 0.22f) {
                        colorfulPixels++;
                    }
                    double weight = 0.15d + (hsv[1] * 1.60d);
                    sumR += r * weight;
                    sumG += g * weight;
                    sumB += b * weight;
                    colorWeight += weight;
                }
            }
            bmp.recycle();

            double avgLum = (opaquePixels > 0) ? (sumLum / opaquePixels) : 0.0;
            boolean isLightMonochrome = (whitePixels > darkPixels) || (avgLum >= 0.62);

            if (opaquePixels == 0) {
                return new TileColorStyle(DARK_SLATE_TOP, DARK_SLATE_BOT, DARK_SLATE_GLOW, false, false);
            }

            if (colorWeight <= 0) {
                if (isLightMonochrome) {
                    return new TileColorStyle(DARK_SLATE_TOP, DARK_SLATE_BOT, DARK_SLATE_GLOW, false, false);
                }
                return new TileColorStyle(PEARL_TOP, PEARL_BOT, FALLBACK_GLOW_COLOR, true, false);
            }

            int avgR = clampByte((int) Math.round(sumR / colorWeight));
            int avgG = clampByte((int) Math.round(sumG / colorWeight));
            int avgB = clampByte((int) Math.round(sumB / colorWeight));
            Color.RGBToHSV(avgR, avgG, avgB, hsv);
            float hue = hsv[0];
            float sat = hsv[1];
            float val = hsv[2];

            float colorfulRatio = (float) colorfulPixels / Math.max(1, opaquePixels);
            float neutralRatio = (float) (whitePixels + darkPixels) / Math.max(1, opaquePixels);

            // White / light monochrome icons (e.g., Android TV Settings gear, white OEM icons)
            // MUST sit on a rich dark slate surface so they never vanish on pearl-silver.
            // Dark monochrome / metallic icons (Clock, Search, etc.) stay ultra-crisp on pearl-silver.
            if (sat < 0.24f || colorfulRatio < 0.16f) {
                if (isLightMonochrome) {
                    int subtleGlow = sat < 0.12f ? DARK_SLATE_GLOW : Color.HSVToColor(new float[]{hue, 0.55f, 0.78f});
                    return new TileColorStyle(DARK_SLATE_TOP, DARK_SLATE_BOT, subtleGlow, false, false);
                }
                int subtleGlow = sat < 0.12f ? FALLBACK_GLOW_COLOR : Color.HSVToColor(new float[]{hue, 0.55f, 0.72f});
                return new TileColorStyle(PEARL_TOP, PEARL_BOT, subtleGlow, true, false);
            }

            // Curated vibrant architectural TV brand gradients (matching reference tile vibrancy)
            int topColor;
            int botColor;
            if (hue < 16f || hue >= 342f) {
                // Cinema crimson-red
                topColor = 0xFFC93026;
                botColor = 0xFF9C1F18;
            } else if (hue < 44f) {
                // Warm rich tangerine-orange
                topColor = 0xFFD96408;
                botColor = 0xFFAE4902;
            } else if (hue < 56f) {
                // Warm amber-gold
                topColor = 0xFFC87D0A;
                botColor = 0xFF995B04;
            } else if (hue < 152f) {
                // Rich vibrant emerald-forest green (covers lime/calendar/messaging greens too)
                topColor = 0xFF47892B;
                botColor = 0xFF31661C;
            } else if (hue < 194f) {
                // Deep studio ocean-teal
                topColor = 0xFF0E7C7B;
                botColor = 0xFF08575A;
            } else if (hue < 226f) {
                // Crisp cobalt-azure blue (subtle deterministic distinction for blue system apps)
                int variant = ((pkg != null ? pkg.hashCode() : 0) & 0x7FFFFFFF) % 3;
                if (variant == 0 && !isLightMonochrome) {
                    // Clean luminous pearl-silver breaks up consecutive blue tiles nicely
                    return new TileColorStyle(PEARL_TOP, PEARL_BOT, 0xFF3B82F6, true, false);
                } else if (variant == 1) {
                    topColor = 0xFF2B7AC9;
                    botColor = 0xFF1B5596;
                } else {
                    topColor = 0xFF28558A;
                    botColor = 0xFF1B3A63;
                }
            } else if (hue < 268f) {
                // Royal indigo
                topColor = 0xFF4448B3;
                botColor = 0xFF2C2E80;
            } else if (hue < 308f) {
                // Vibrant studio violet-purple
                topColor = 0xFF6B3FA0;
                botColor = 0xFF4A2875;
            } else {
                // Rich berry-magenta
                topColor = 0xFFB02E6A;
                botColor = 0xFF821C4B;
            }

            float[] glowHsv = new float[]{
                    hue,
                    clampFloat(sat * 0.90f, 0.48f, 0.78f),
                    clampFloat(Math.max(val, 0.65f), 0.60f, 0.84f)
            };
            int glowColor = Color.HSVToColor(glowHsv);

            // If the icon's own color is very close to the tile background, give it a crisp translucent plate
            // so the icon never visually disappears into the card surface.
            double dist = colorDistance(avgR, avgG, avgB,
                    Color.red(topColor), Color.green(topColor), Color.blue(topColor));
            boolean needsPlate = (dist < 88.0 && neutralRatio < 0.35f);

            return new TileColorStyle(topColor, botColor, glowColor, false, needsPlate);
        } catch (Exception ignored) {
            return new TileColorStyle(DARK_SLATE_TOP, DARK_SLATE_BOT, DARK_SLATE_GLOW, false, false);
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    private static double colorDistance(int r1, int g1, int b1, int r2, int g2, int b2) {
        int dr = r1 - r2;
        int dg = g1 - g2;
        int db = b1 - b2;
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    public static int[] getStudioPalette(String pkg, Drawable drawable) {
        if (pkg != null) {
            CachedEntry entry = CACHE.get(pkg);
            if (entry != null) return entry.studioPalette;
        }

        TileColorStyle vibrant = getVibrantTileStyle(pkg, drawable);
        if (pkg != null) {
            CachedEntry entry = CACHE.get(pkg);
            if (entry != null) return entry.studioPalette;
        }
        int studioBase = vibrant.lightSurface ? FALLBACK_STUDIO_BASE : vibrant.bottomColor;
        return new int[]{studioBase, vibrant.glowColor};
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
