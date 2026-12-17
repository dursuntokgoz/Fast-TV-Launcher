package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Dynamic Wallpaper Engine providing:
 * 1. Daily Bing 1080p Cinema Wallpaper (free, zero API key, cached locally as RGB_565 JPEG, max 1 fetch/12h).
 * 2. Time-of-Day Automatic Wallpaper Cycling (Morning Bokeh -> Day Ocean -> Evening Mountains -> Night Waves).
 */
public final class DynamicWallpaperEngine {

    public static final int MODE_STATIC = 0;
    public static final int MODE_BING_DAILY = 1;
    public static final int MODE_TIME_OF_DAY = 2;

    private static final String BING_FILE_NAME = "daily_bing_wp.jpg";
    private static final long BING_REFRESH_MS = 12L * 60L * 60L * 1000L; // 12 hours
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static volatile boolean fetchInFlight = false;

    private DynamicWallpaperEngine() {}

    public static File getDailyBingFile(Context ctx) {
        return new File(ctx.getApplicationContext().getFilesDir(), BING_FILE_NAME);
    }

    /**
     * Resolves built-in theme index based on current local hour of day:
     * 06..11 -> 0 (Işık Buketi), 12..17 -> 2 (Okyanus), 18..21 -> 1 (Dağ Manzarası), 22..05 -> 4 (Koyu Dalgalar).
     */
    public static int resolveTimeOfDayThemeIndex() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour >= 6 && hour < 12) return 0;   // wp_bokeh
        if (hour >= 12 && hour < 18) return 2;  // wp_ocean
        if (hour >= 18 && hour < 22) return 1;  // wp_mountains
        return 4;                               // wp_waves
    }

    public static boolean hasCachedBingWallpaper(Context ctx) {
        File f = getDailyBingFile(ctx);
        return f.exists() && f.length() > 4096 && f.canRead();
    }

    public static void ensureBingWallpaperFresh(
            final Context ctx,
            final UiPreferences uiPrefs,
            final boolean force,
            final Runnable onUpdated) {

        if (uiPrefs.getDynamicWallpaperMode() != MODE_BING_DAILY) return;
        File cached = getDailyBingFile(ctx);
        long age = System.currentTimeMillis() - uiPrefs.getBingLastFetchMs();
        if (!force && cached.exists() && cached.length() > 4096 && age < BING_REFRESH_MS) {
            return;
        }
        if (fetchInFlight) return;
        fetchInFlight = true;

        final Context appCtx = ctx.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                boolean updated = false;
                try {
                    String apiUrl = "https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=en-US";
                    String json = httpGetString(apiUrl, 5000);
                    if (json != null) {
                        JSONObject root = new JSONObject(json);
                        JSONArray images = root.optJSONArray("images");
                        if (images != null && images.length() > 0) {
                            JSONObject first = images.getJSONObject(0);
                            String relUrl = first.optString("url", "");
                            String title = first.optString("title", "");
                            if (!relUrl.isEmpty()) {
                                String imgUrl = relUrl.startsWith("http")
                                        ? relUrl
                                        : ("https://www.bing.com" + relUrl);
                                if (downloadAndSaveRgb565(imgUrl, getDailyBingFile(appCtx))) {
                                    uiPrefs.setBingWallpaperMeta(title, System.currentTimeMillis());
                                    updated = true;
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    fetchInFlight = false;
                }

                if (updated && onUpdated != null) {
                    MAIN_HANDLER.post(onUpdated);
                }
            }
        });
    }

    private static String httpGetString(String urlStr, int timeoutMs) {
        HttpURLConnection conn = null;
        BufferedReader br = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("User-Agent", "AndroidTvLauncher/11.0");
            if (conn.getResponseCode() != 200) return null;
            br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        } catch (Exception ignored) {
            return null;
        } finally {
            if (br != null) {
                try { br.close(); } catch (Exception ignored) {}
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static boolean downloadAndSaveRgb565(String urlStr, File outFile) {
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream fos = null;
        File tmpFile = new File(outFile.getParentFile(), outFile.getName() + ".tmp");
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("User-Agent", "AndroidTvLauncher/11.0");
            if (conn.getResponseCode() != 200) return false;

            in = conn.getInputStream();
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
            if (bmp == null) return false;

            // Clamp to 1920x1080 max for low-RAM TV efficiency
            Bitmap scaled = bmp;
            if (bmp.getWidth() > 1920 || bmp.getHeight() > 1080) {
                float scale = Math.min(1920f / bmp.getWidth(), 1080f / bmp.getHeight());
                int nw = Math.max(1, Math.round(bmp.getWidth() * scale));
                int nh = Math.max(1, Math.round(bmp.getHeight() * scale));
                scaled = Bitmap.createScaledBitmap(bmp, nw, nh, true);
                if (scaled != bmp) bmp.recycle();
            }

            fos = new FileOutputStream(tmpFile);
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.flush();
            fos.close();
            fos = null;
            scaled.recycle();

            if (outFile.exists()) outFile.delete();
            return tmpFile.renameTo(outFile);
        } catch (Exception ignored) {
            if (tmpFile.exists()) tmpFile.delete();
            return false;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
