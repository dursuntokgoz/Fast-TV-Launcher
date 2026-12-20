package com.dursun.atvlauncher;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brand-agnostic icon quality inspector and semantic vector override engine.
 *
 * Detects:
 * 1. Exact or pixel-similar copies of the platform default green Android robot icon
 *    (even when OEMs bundle a copy inside their own APK so resId != 0).
 * 2. Broken, blank, transparent, flat-solid-square, or micro (<16px) icons.
 *
 * Replaces broken/robot icons with crisp semantic white vector icons on curated studio
 * surfaces (Settings -> gear on dark slate, Live TV/Tuner -> TV on ocean slate,
 * File/Media Explorer -> folder on emerald teal, others -> clean typographic Monogram badge).
 */
public final class IconQualityInspector {

    public static final class SemanticOverride {
        public final String tag;
        public final Drawable icon; // null => render crisp Monogram badge in PremiumTileView
        public final ColorExtractor.TileColorStyle style;
        public final boolean clearBanner;

        public SemanticOverride(
                String tag,
                Drawable icon,
                ColorExtractor.TileColorStyle style,
                boolean clearBanner) {
            this.tag = tag;
            this.icon = icon;
            this.style = style;
            this.clearBanner = clearBanner;
        }
    }

    private static final int SAMPLE_SIZE = 20;
    private static final int PIXEL_COUNT = SAMPLE_SIZE * SAMPLE_SIZE;

    private static final ColorExtractor.TileColorStyle STYLE_SETTINGS =
            new ColorExtractor.TileColorStyle(0xFF2B3B4E, 0xFF1A2533, 0xFF60A5FA, false, false);
    private static final ColorExtractor.TileColorStyle STYLE_LIVE_TV =
            new ColorExtractor.TileColorStyle(0xFF0E7490, 0xFF0C4A6E, 0xFF38BDF8, false, false);
    private static final ColorExtractor.TileColorStyle STYLE_FILES =
            new ColorExtractor.TileColorStyle(0xFF0F766E, 0xFF115E59, 0xFF2DD4BF, false, false);

    private static final ColorExtractor.TileColorStyle[] MONOGRAM_STYLES = {
            new ColorExtractor.TileColorStyle(0xFF1E3A5F, 0xFF102238, 0xFF60A5FA, false, false), // Deep Sapphire
            new ColorExtractor.TileColorStyle(0xFF312E81, 0xFF1E1B4B, 0xFF818CF8, false, false), // Royal Indigo
            new ColorExtractor.TileColorStyle(0xFF155E75, 0xFF0C3647, 0xFF38BDF8, false, false), // Ocean Teal
            new ColorExtractor.TileColorStyle(0xFF4C1D95, 0xFF2E1065, 0xFFA78BFA, false, false), // Amethyst Plum
            new ColorExtractor.TileColorStyle(0xFF134E4A, 0xFF0A2E2C, 0xFF2DD4BF, false, false), // Deep Teal-Pine
            new ColorExtractor.TileColorStyle(0xFF1E40AF, 0xFF112466, 0xFF60A5FA, false, false), // Midnight Cobalt
            new ColorExtractor.TileColorStyle(0xFF6B1D2F, 0xFF3F0F1B, 0xFFFB7185, false, false), // Crimson Wine
            new ColorExtractor.TileColorStyle(0xFF5C3415, 0xFF361D0A, 0xFFFBBF24, false, false)  // Warm Bronze-Slate
    };

    static int getMonogramStyleCount() {
        return MONOGRAM_STYLES.length;
    }

    static ColorExtractor.TileColorStyle getMonogramStyleAt(int idx) {
        return MONOGRAM_STYLES[idx];
    }

    public static String extractMonogramText(String label) {
        if (label == null) return "?";
        String trimmed = label.trim();
        if (trimmed.isEmpty()) return "?";
        String[] parts = trimmed.split("\\s+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return "" + Character.toUpperCase(parts[0].charAt(0))
                    + Character.toUpperCase(parts[1].charAt(0));
        }
        return String.valueOf(Character.toUpperCase(trimmed.charAt(0)));
    }

    private static volatile int[] cachedDefaultRobotPixels = null;
    private static volatile int[] cachedDefaultRobotFgPixels = null;
    private static final Map<String, Boolean> QUALITY_CACHE = new ConcurrentHashMap<>();

    private IconQualityInspector() {}

    public static void clearCache() {
        cachedDefaultRobotPixels = null;
        cachedDefaultRobotFgPixels = null;
        QUALITY_CACHE.clear();
    }

    public static void removeCachedPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        String prefix = pkg + ":";
        for (String key : QUALITY_CACHE.keySet()) {
            if (key.startsWith(prefix)) {
                QUALITY_CACHE.remove(key);
            }
        }
    }

    public static boolean isGenericOrBrokenIconCached(
            String pkg,
            int iconResId,
            PackageManager pm,
            Drawable candidate,
            Drawable defaultRobot) {
        if (pkg == null || pkg.isEmpty()) {
            return isGenericOrBrokenIcon(pm, candidate, defaultRobot);
        }
        String key = pkg + ":" + iconResId;
        Boolean cached = QUALITY_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        boolean broken = isGenericOrBrokenIcon(pm, candidate, defaultRobot);
        QUALITY_CACHE.put(key, broken);
        return broken;
    }

    /**
     * Returns true if the candidate drawable is null, corrupt, micro (<16px), blank,
     * flat solid-color placeholder, or visually identical/near-identical to the platform
     * default Android robot icon (catching OEM-bundled copies where resId != 0).
     */
    public static boolean isGenericOrBrokenIcon(
            PackageManager pm,
            Drawable candidate,
            Drawable defaultRobot) {
        if (candidate == null) return true;

        int w = candidate.getIntrinsicWidth();
        int h = candidate.getIntrinsicHeight();
        if (w == 0 || h == 0) return true;
        if (w > 0 && h > 0 && (w < 16 || h < 16)) return true;

        if (defaultRobot != null) {
            if (candidate == defaultRobot) return true;
            try {
                Drawable.ConstantState cState = candidate.getConstantState();
                Drawable.ConstantState dState = defaultRobot.getConstantState();
                if (cState != null && cState.equals(dState)) {
                    return true;
                }
            } catch (Exception ignored) {}
        }

        int[] candPixels = rasterizeToSamplePixels(candidate);
        if (candPixels == null) return true;

        if (isBlankOrFlatSolid(candPixels)) {
            return true;
        }

        int[] refPixels = getDefaultRobotPixels(pm, defaultRobot);
        if (refPixels != null && isVisuallySimilarToRobot(candPixels, refPixels)) {
            return true;
        }

        // Catch OEMs that wrap the default green Android robot inside an AdaptiveIconDrawable
        // with a custom solid/tinted background (or leave foreground blank/flat).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && candidate instanceof AdaptiveIconDrawable) {
            try {
                Drawable fg = ((AdaptiveIconDrawable) candidate).getForeground();
                if (fg == null) return true;
                int[] fgPixels = rasterizeToSamplePixels(fg);
                if (fgPixels == null || isBlankOrFlatSolid(fgPixels)) {
                    return true;
                }
                int[] refFgPixels = getDefaultRobotForegroundPixels(pm, defaultRobot);
                if (refFgPixels != null && isVisuallySimilarToRobot(fgPixels, refFgPixels)) {
                    return true;
                }
                if (refPixels != null && isVisuallySimilarToRobot(fgPixels, refPixels)) {
                    return true;
                }
            } catch (Throwable ignored) {}
        }

        return false;
    }

    /**
     * Resolves a semantic vector icon & curated studio color style when an app has a
     * generic/broken icon (or is a known OEM broken-robot settings package like Philips
     * org.droidtv.settings). Returns null when the app's own icon should be kept.
     */
    public static SemanticOverride resolveSemanticSystemOverride(
            Context ctx,
            String pkg,
            ApplicationInfo ai,
            boolean isGenericOrBroken) {
        if (ctx == null || pkg == null) return null;
        String p = pkg.toLowerCase(Locale.US);

        boolean forceKnownPhilipsSettings = "org.droidtv.settings".equals(p);
        if (!isGenericOrBroken && !forceKnownPhilipsSettings) {
            return null;
        }

        if (isSettingsPackage(p)) {
            Drawable gear = loadTintedVector(ctx, R.drawable.ic_settings, 0xFFFFFFFF);
            if (gear != null) {
                return new SemanticOverride("sem:settings", gear, STYLE_SETTINGS, true);
            }
        }

        if (isLiveTvPackage(p)) {
            Drawable tv = loadTintedVector(ctx, R.drawable.ic_live_tv, 0xFFFFFFFF);
            if (tv != null) {
                return new SemanticOverride("sem:livetv", tv, STYLE_LIVE_TV, true);
            }
        }

        if (isFileOrMediaPackage(p)) {
            Drawable folder = loadTintedVector(ctx, R.drawable.ic_folder_media, 0xFFFFFFFF);
            if (folder != null) {
                return new SemanticOverride("sem:files", folder, STYLE_FILES, true);
            }
        }

        // Any other broken / generic-robot icon -> clean typographic Monogram badge on curated dark slate
        int idx = (p.hashCode() & 0x7FFFFFFF) % MONOGRAM_STYLES.length;
        return new SemanticOverride("sem:monogram", null, MONOGRAM_STYLES[idx], true);
    }

    public static boolean isSettingsPackage(String pkgLower) {
        if (pkgLower == null) return false;
        return pkgLower.equals("org.droidtv.settings")
                || pkgLower.equals("com.android.tv.settings")
                || pkgLower.equals("com.android.settings")
                || pkgLower.endsWith(".settings")
                || pkgLower.endsWith(".tvsettings")
                || pkgLower.endsWith(".setting")
                || pkgLower.contains(".tvsettings.")
                || pkgLower.contains("oemsettings");
    }

    public static boolean isLiveTvPackage(String pkgLower) {
        if (pkgLower == null) return false;
        return pkgLower.contains("playtv")
                || pkgLower.contains("livetv")
                || pkgLower.contains("tvcenter")
                || pkgLower.contains("livechannels")
                || pkgLower.endsWith(".dtv")
                || pkgLower.contains(".dtv.")
                || pkgLower.contains("tuner");
    }

    public static boolean isFileOrMediaPackage(String pkgLower) {
        if (pkgLower == null) return false;
        return pkgLower.contains("filemanager")
                || pkgLower.contains("fileexplorer")
                || pkgLower.contains("contentexplorer")
                || pkgLower.contains("mediacenter")
                || pkgLower.contains("mediabrowser")
                || pkgLower.contains("usbmedia")
                || pkgLower.endsWith(".files")
                || pkgLower.endsWith(".explorer");
    }

    private static Drawable loadTintedVector(Context ctx, int resId, int tintColor) {
        try {
            Drawable d = ctx.getDrawable(resId);
            if (d == null) return null;
            Drawable mutated = d.mutate();
            mutated.setTint(tintColor);
            return mutated;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static int[] getDefaultRobotPixels(PackageManager pm, Drawable defaultRobot) {
        int[] cached = cachedDefaultRobotPixels;
        if (cached != null) return cached;

        Drawable ref = defaultRobot;
        if (ref == null && pm != null) {
            try {
                ref = pm.getDefaultActivityIcon();
            } catch (Exception ignored) {}
        }
        if (ref == null) return null;

        int[] pixels = rasterizeToSamplePixels(ref);
        if (pixels != null) {
            cachedDefaultRobotPixels = pixels;
        }
        return pixels;
    }

    private static int[] getDefaultRobotForegroundPixels(PackageManager pm, Drawable defaultRobot) {
        int[] cached = cachedDefaultRobotFgPixels;
        if (cached != null) return cached;

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null;
        Drawable ref = defaultRobot;
        if (ref == null && pm != null) {
            try {
                ref = pm.getDefaultActivityIcon();
            } catch (Exception ignored) {}
        }
        if (!(ref instanceof AdaptiveIconDrawable)) return null;
        try {
            Drawable fg = ((AdaptiveIconDrawable) ref).getForeground();
            if (fg == null) return null;
            int[] pixels = rasterizeToSamplePixels(fg);
            if (pixels != null) {
                cachedDefaultRobotFgPixels = pixels;
            }
            return pixels;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int[] rasterizeToSamplePixels(Drawable d) {
        if (d == null) return null;
        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            Drawable.ConstantState cs = d.getConstantState();
            Drawable target = (cs != null) ? cs.newDrawable() : null;
            if (target != null && target != d) {
                target.setBounds(0, 0, SAMPLE_SIZE, SAMPLE_SIZE);
                target.draw(canvas);
            } else {
                synchronized (d) {
                    Rect oldBounds = new Rect(d.getBounds());
                    d.setBounds(0, 0, SAMPLE_SIZE, SAMPLE_SIZE);
                    d.draw(canvas);
                    d.setBounds(oldBounds);
                }
            }
            int[] pixels = new int[PIXEL_COUNT];
            bmp.getPixels(pixels, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE);
            return pixels;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    private static boolean isBlankOrFlatSolid(int[] pixels) {
        int opaqueCount = 0;
        int minR = 255, maxR = 0;
        int minG = 255, maxG = 0;
        int minB = 255, maxB = 0;

        for (int px : pixels) {
            int a = Color.alpha(px);
            if (a < 40) continue;
            opaqueCount++;
            int r = Color.red(px);
            int g = Color.green(px);
            int b = Color.blue(px);
            if (r < minR) minR = r;
            if (r > maxR) maxR = r;
            if (g < minG) minG = g;
            if (g > maxG) maxG = g;
            if (b < minB) minB = b;
            if (b > maxB) maxB = b;
        }

        // Blank / almost fully transparent icon (<3% coverage)
        if (opaqueCount < 12) return true;

        // Flat single-color opaque square with zero artwork (>90% solid, <8 RGB spread)
        if (opaqueCount >= (int) (PIXEL_COUNT * 0.90f)) {
            int spread = Math.max(maxR - minR, Math.max(maxG - minG, maxB - minB));
            if (spread < 8) return true;
        }
        return false;
    }

    private static boolean isVisuallySimilarToRobot(int[] cand, int[] ref) {
        if (cand == null || ref == null || cand.length != ref.length) return false;

        double totalDiff = 0.0;
        double centerDiff = 0.0;
        int centerCount = 0;
        double refOpaqueDiff = 0.0;
        int refOpaqueCount = 0;

        for (int y = 0; y < SAMPLE_SIZE; y++) {
            for (int x = 0; x < SAMPLE_SIZE; x++) {
                int i = y * SAMPLE_SIZE + x;
                int c = cand[i];
                int r = ref[i];

                int ca = Color.alpha(c);
                int ra = Color.alpha(r);
                double pxDiff;
                if (ca < 32 && ra < 32) {
                    pxDiff = 0.0;
                } else {
                    int da = Math.abs(ca - ra);
                    int dr = Math.abs(Color.red(c) - Color.red(r));
                    int dg = Math.abs(Color.green(c) - Color.green(r));
                    int db = Math.abs(Color.blue(c) - Color.blue(r));
                    pxDiff = (da + dr + dg + db) / (4.0 * 255.0);
                }

                totalDiff += pxDiff;
                if (x >= 4 && x < 16 && y >= 4 && y < 16) {
                    centerDiff += pxDiff;
                    centerCount++;
                }
                if (ra >= 120) {
                    refOpaqueDiff += pxDiff;
                    refOpaqueCount++;
                }
            }
        }

        double fullDiffRatio = totalDiff / PIXEL_COUNT;
        if (fullDiffRatio < 0.14) {
            return true;
        }

        double centerDiffRatio = centerDiff / Math.max(1, centerCount);
        if (centerDiffRatio < 0.10) {
            return true;
        }

        // Foreground silhouette match: catches legacy robot on a differently colored adaptive bg
        return refOpaqueCount >= 40 && (refOpaqueDiff / refOpaqueCount) < 0.11;
    }
}
