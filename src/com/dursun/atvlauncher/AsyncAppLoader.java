package com.dursun.atvlauncher;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single-threaded background app loader, TSV metadata/palette cache (app_meta_cache.tsv),
 * and memory-conscious Drawable LruCache with automatic trimMemory eviction for 1GB-2GB TVs.
 */
public final class AsyncAppLoader {

    public interface LoadCallback {
        void onAppsLoaded(Map<String, AppItem> appsMap, boolean changed);
    }

    private static final String CACHE_FILE_NAME = "app_meta_cache_v3.tsv";
    private static final String[] LEGACY_CACHE_FILES = {
            "app_meta_cache.tsv",
            "app_meta_cache_v2.tsv"
    };
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static final LruCache<String, Drawable> DRAWABLE_CACHE = new LruCache<String, Drawable>(96);
    private static volatile boolean metaCacheHydrated = false;

    private AsyncAppLoader() {}

    public static Drawable getCachedDrawable(String key) {
        if (key == null) return null;
        return DRAWABLE_CACHE.get(key);
    }

    public static void putCachedDrawable(String key, Drawable d) {
        if (key != null && d != null) {
            DRAWABLE_CACHE.put(key, d);
        }
    }

    public static Drawable cloneDrawable(Context ctx, Drawable src) {
        if (src == null) return null;
        try {
            Drawable.ConstantState cs = src.getConstantState();
            if (cs != null) {
                Drawable copy = (ctx != null)
                        ? cs.newDrawable(ctx.getResources())
                        : cs.newDrawable();
                return copy.mutate();
            }
        } catch (Exception ignored) {}
        try {
            return src.mutate();
        } catch (Exception ignored) {
            return src;
        }
    }

    public static void removeCachedBanner(String pkg) {
        if (pkg == null) return;
        DRAWABLE_CACHE.remove("b:" + pkg);
    }

    public static void removeCachedPackage(String pkg) {
        if (pkg == null) return;
        DRAWABLE_CACHE.remove("b:" + pkg);
        DRAWABLE_CACHE.remove("i:" + pkg);
        IconQualityInspector.removeCachedPackage(pkg);
    }

    public static void clearDrawableCache() {
        DRAWABLE_CACHE.evictAll();
        IconQualityInspector.clearCache();
    }

    public static void trimMemory(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
                || level == ComponentCallbacks2.TRIM_MEMORY_MODERATE
                || level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            DRAWABLE_CACHE.evictAll();
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            DRAWABLE_CACHE.trimToSize(Math.max(16, DRAWABLE_CACHE.size() / 2));
        }
    }

    public static void hydrateColorCacheIfNeeded(Context ctx) {
        if (metaCacheHydrated || ctx == null) return;
        metaCacheHydrated = true;
        File filesDir = ctx.getApplicationContext().getFilesDir();
        for (String legacyName : LEGACY_CACHE_FILES) {
            File legacy = new File(filesDir, legacyName);
            if (legacy.exists()) {
                //noinspection ResultOfMethodCallIgnored
                legacy.delete();
            }
        }
        File f = new File(filesDir, CACHE_FILE_NAME);
        if (!f.exists() || !f.canRead()) return;

        PackageManager pm = ctx.getApplicationContext().getPackageManager();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("\t", -1);
                if (parts.length < 9) continue;
                String pkg = parts[0];
                long cachedUpdateTime;
                int topColor;
                int botColor;
                int glowColor;
                try {
                    cachedUpdateTime = Long.parseLong(parts[1]);
                    topColor = Integer.parseInt(parts[3]);
                    botColor = Integer.parseInt(parts[4]);
                    glowColor = Integer.parseInt(parts[5]);
                } catch (NumberFormatException ignored) {
                    continue;
                }
                long currentUpdateTime = getLastUpdateTime(pm, pkg);
                if (currentUpdateTime <= 0 || currentUpdateTime != cachedUpdateTime) {
                    continue;
                }
                boolean lightSurface = "1".equals(parts[6]);
                boolean needsPlate = "1".equals(parts[7]);
                String iconFingerprint = parts[8];
                if (iconFingerprint == null || iconFingerprint.isEmpty()) {
                    continue;
                }
                ColorExtractor.putCachedStyle(
                        pkg,
                        new ColorExtractor.TileColorStyle(
                                topColor, botColor, glowColor, lightSurface, needsPlate),
                        iconFingerprint);
            }
        } catch (Exception ignored) {
        } finally {
            if (br != null) {
                try { br.close(); } catch (Exception ignored) {}
            }
        }
    }

    public static void loadAsync(
            final Context ctx,
            final AppRepository repo,
            final TileCustomizationStore customStore,
            final LoadCallback callback) {
        final Context appCtx = ctx.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                hydrateColorCacheIfNeeded(appCtx);
                final Map<String, AppItem> loaded = repo.loadAllAppsMap(customStore);

                // Pre-warm tile colors off the UI thread so first render is 60fps
                for (AppItem item : loaded.values()) {
                    if (item.customColorPreset < 0 && item.customBanner == null && item.banner == null) {
                        Drawable src = (item.icon != null) ? item.icon : item.banner;
                        ColorExtractor.getVibrantTileStyle(item.packageName, src, item.iconFingerprint);
                    }
                }
                persistMetaCache(appCtx, loaded);

                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) {
                            callback.onAppsLoaded(loaded, true);
                        }
                    }
                });
            }
        });
    }

    private static void persistMetaCache(Context ctx, Map<String, AppItem> appsMap) {
        if (ctx == null || appsMap == null || appsMap.isEmpty()) return;
        File targetFile = new File(ctx.getFilesDir(), CACHE_FILE_NAME);
        File tmpFile = new File(ctx.getFilesDir(), CACHE_FILE_NAME + ".tmp");
        PackageManager pm = ctx.getPackageManager();
        Map<String, ColorExtractor.TileColorStyle> styles = ColorExtractor.snapshotStyleCache();
        FileOutputStream fos = null;
        BufferedWriter bw = null;
        try {
            fos = new FileOutputStream(tmpFile);
            bw = new BufferedWriter(new OutputStreamWriter(fos, "UTF-8"));
            for (Map.Entry<String, AppItem> entry : appsMap.entrySet()) {
                String pkg = entry.getKey();
                AppItem item = entry.getValue();
                ColorExtractor.TileColorStyle st = styles.get(pkg);
                if (st == null) continue;
                long upd = getLastUpdateTime(pm, pkg);
                String safeLabel = (item.label != null ? item.label : pkg)
                        .replace('\t', ' ')
                        .replace('\n', ' ')
                        .replace('\r', ' ');
                String fp = (item.iconFingerprint != null && !item.iconFingerprint.isEmpty())
                        ? item.iconFingerprint
                        : ColorExtractor.getCachedFingerprint(pkg);
                if (fp == null) fp = "";
                fp = fp.replace('\t', '_').replace('\n', '_').replace('\r', '_');
                bw.write(pkg);
                bw.write('\t');
                bw.write(Long.toString(upd));
                bw.write('\t');
                bw.write(safeLabel);
                bw.write('\t');
                bw.write(Integer.toString(st.topColor));
                bw.write('\t');
                bw.write(Integer.toString(st.bottomColor));
                bw.write('\t');
                bw.write(Integer.toString(st.glowColor));
                bw.write('\t');
                bw.write(st.lightSurface ? '1' : '0');
                bw.write('\t');
                bw.write(st.needsIconPlate ? '1' : '0');
                bw.write('\t');
                bw.write(fp);
                bw.newLine();
            }
            bw.flush();
            try { fos.getFD().sync(); } catch (Exception ignored) {}
            bw.close();
            bw = null;
            fos = null;
            if (!tmpFile.renameTo(targetFile)) {
                // Fallback if renameTo fails on an exotic filesystem
                //noinspection ResultOfMethodCallIgnored
                targetFile.delete();
                //noinspection ResultOfMethodCallIgnored
                tmpFile.renameTo(targetFile);
            }
        } catch (Exception ignored) {
            //noinspection ResultOfMethodCallIgnored
            tmpFile.delete();
        } finally {
            if (bw != null) {
                try { bw.close(); } catch (Exception ignored) {}
            } else if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static long getLastUpdateTime(PackageManager pm, String pkg) {
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, 0);
            return pi != null ? pi.lastUpdateTime : 0L;
        } catch (Exception ignored) {
            return 0L;
        }
    }
}
