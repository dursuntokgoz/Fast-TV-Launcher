package com.dursun.atvlauncher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Manages built-in 1080p wallpapers (defaulting to Luminous Bokeh matching the reference
 * aesthetic), dark solid themes, user-chosen wallpapers via SAF or TV/USB browser,
 * precomputed frosted-glass blur cache, light luminous scrim, and optional focus aura.
 */
public final class WallpaperManagerHelper {

    public static final int REQ_PICK_WALLPAPER = 4101;

    public static final int[] WALLPAPER_RES = {
            R.drawable.wp_bokeh,
            R.drawable.wp_mountains,
            R.drawable.wp_ocean,
            R.drawable.wp_forest,
            R.drawable.wp_waves,
            0, // Obsidyen (Düz Koyu)
            0, // Gece Arduvazı (Koyu Mavi-Gri)
            0  // Saf Siyah (OLED)
    };

    public static final int[][] SOLID_THEMES = {
            null,
            null,
            null,
            null,
            null,
            {0xFF161B26, 0xFF0E121B, 0xFF07090E},
            {0xFF141C2B, 0xFF0C1018, 0xFF080A10},
            {0xFF000000, 0xFF050608, 0xFF000000}
    };

    private static final String[] THEME_KEYS = {
            "wp_bokeh",
            "wp_mountains",
            "wp_ocean",
            "wp_forest",
            "wp_waves",
            "wp_obsidian",
            "wp_midnight_slate",
            "wp_oled"
    };

    public static String getThemeName(UiPreferences prefs, int idx) {
        int safe = (idx < 0 || idx >= THEME_KEYS.length) ? 0 : idx;
        return L10n.t(prefs, THEME_KEYS[safe]);
    }

    private static final ExecutorService WP_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER;
    static {
        Handler h = null;
        try {
            h = new Handler(Looper.getMainLooper());
        } catch (Throwable ignored) {}
        MAIN_HANDLER = h;
    }
    private static final AtomicInteger WP_GENERATION = new AtomicInteger(0);
    private static String cachedWpKey = null;
    private static Bitmap cachedWpBitmap = null;

    private WallpaperManagerHelper() {}

    public static void clearWallpaperCache() {
        cachedWpKey = null;
        cachedWpBitmap = null;
    }

    public static void openSystemImagePicker(Activity activity) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            activity.startActivityForResult(intent, REQ_PICK_WALLPAPER);
        } catch (Exception e) {
            Toast.makeText(activity,
                    L10n.t(new UiPreferences(activity), "file_picker_missing"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    public static boolean handleActivityResult(
            Activity activity,
            int requestCode,
            int resultCode,
            Intent data,
            UiPreferences uiPrefs) {

        if (requestCode != REQ_PICK_WALLPAPER) return false;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return true;
        }
        Uri uri = data.getData();
        if (saveUriAsWallpaper(activity, uri, uiPrefs)) {
            Toast.makeText(activity, L10n.t(uiPrefs, "wp_custom_applied"), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(activity, L10n.t(uiPrefs, "img_load_failed"), Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    public static void showLocalImageBrowser(
            final Activity activity,
            final UiPreferences uiPrefs,
            final Runnable onApplied) {

        final List<File> found = scanLocalImages(activity);
        if (found.isEmpty()) {
            Toast.makeText(
                    activity,
                    L10n.t(uiPrefs, "no_local_images"),
                    Toast.LENGTH_LONG).show();
            return;
        }

        List<String> labels = new ArrayList<>();
        for (File f : found) {
            String parent = f.getParentFile() != null ? f.getParentFile().getName() : "";
            labels.add(f.getName() + "  (" + parent + ")");
        }

        TvDialogHelper.showListDialog(
                activity,
                L10n.t(uiPrefs, "tv_usb_images"),
                found.size() + L10n.t(uiPrefs, "images_found_suffix"),
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        File selected = found.get(index);
                        if (saveFileAsWallpaper(selected, uiPrefs)) {
                            Toast.makeText(activity,
                                    L10n.t(uiPrefs, "wp_set_prefix") + selected.getName(),
                                    Toast.LENGTH_SHORT).show();
                            if (onApplied != null) onApplied.run();
                        } else {
                            Toast.makeText(activity, L10n.t(uiPrefs, "img_read_failed"), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    public static void applyBackground(
            FrameLayout rootFrame,
            ImageView wallpaperView,
            ImageView blurredWallpaperView,
            View wallpaperScrim,
            AppRepository repository,
            UiPreferences uiPrefs) {
        applyBackground(rootFrame, wallpaperView, blurredWallpaperView, wallpaperScrim,
                repository, uiPrefs, null);
    }

    public static void applyBackground(
            final FrameLayout rootFrame,
            final ImageView wallpaperView,
            final ImageView blurredWallpaperView,
            final View wallpaperScrim,
            AppRepository repository,
            UiPreferences uiPrefs,
            final Runnable onBlurReady) {

        wallpaperScrim.setBackground(new CinematicScrimDrawable(uiPrefs.getScrimAlphaMultiplier()));

        final Runnable blurCallback = new Runnable() {
            @Override
            public void run() {
                if (blurredWallpaperView != null) {
                    Bitmap blurred = WallpaperBlurEngine.getBlurredBitmap();
                    if (blurred != null && !blurred.isRecycled()) {
                        blurredWallpaperView.setImageBitmap(blurred);
                    }
                }
                if (onBlurReady != null) {
                    onBlurReady.run();
                }
            }
        };

        // 0. Dynamic Bing Daily Wallpaper (if selected and cached locally)
        int dynMode = uiPrefs.getDynamicWallpaperMode();
        if (dynMode == DynamicWallpaperEngine.MODE_BING_DAILY) {
            File bingFile = DynamicWallpaperEngine.getDailyBingFile(rootFrame.getContext());
            if (bingFile.exists() && bingFile.length() > 4096 && bingFile.canRead()) {
                final String wpPath = bingFile.getAbsolutePath();
                final String key = "bing:" + bingFile.lastModified();
                bindImageAsync(rootFrame, wallpaperView, blurredWallpaperView, wallpaperScrim,
                        key, wpPath, 0, uiPrefs.isTurboActive(), blurCallback);
                WallpaperBlurEngine.prepareFromFileAsync(wpPath, blurCallback);
                return;
            }
        }

        // 1. User-picked wallpaper stored in private filesDir
        File savedUserWp = uiPrefs.getCustomWallpaperFile();
        if (dynMode == DynamicWallpaperEngine.MODE_STATIC
                && uiPrefs.isCustomWallpaperEnabled() && savedUserWp.exists() && savedUserWp.canRead()) {
            final String wpPath = savedUserWp.getAbsolutePath();
            final String key = "file:" + wpPath + ":" + savedUserWp.lastModified();
            bindImageAsync(rootFrame, wallpaperView, blurredWallpaperView, wallpaperScrim,
                    key, wpPath, 0, uiPrefs.isTurboActive(), blurCallback);
            WallpaperBlurEngine.prepareFromFileAsync(wpPath, blurCallback);
            return;
        }

        // 2. Fallback legacy /sdcard/Download/wallpaper.jpg
        @SuppressWarnings("deprecation")
        File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File legacyJpg = new File(dlDir, "wallpaper.jpg");
        File legacyPng = new File(dlDir, "wallpaper.png");
        File legacy = legacyJpg.exists() ? legacyJpg : (legacyPng.exists() ? legacyPng : null);
        if (dynMode == DynamicWallpaperEngine.MODE_STATIC
                && uiPrefs.isCustomWallpaperEnabled() && legacy != null && legacy.canRead()) {
            final String wpPath = legacy.getAbsolutePath();
            final String key = "file:" + wpPath + ":" + legacy.lastModified();
            bindImageAsync(rootFrame, wallpaperView, blurredWallpaperView, wallpaperScrim,
                    key, wpPath, 0, uiPrefs.isTurboActive(), blurCallback);
            WallpaperBlurEngine.prepareFromFileAsync(wpPath, blurCallback);
            return;
        }

        // 3. Built-in 1080p wallpapers (or Time-of-Day auto selection) or solid themes
        int idx = (dynMode == DynamicWallpaperEngine.MODE_TIME_OF_DAY)
                ? DynamicWallpaperEngine.resolveTimeOfDayThemeIndex()
                : repository.getThemeIndex();
        if (idx < 0 || idx >= WALLPAPER_RES.length) idx = 0;

        if (WALLPAPER_RES[idx] != 0) {
            final int resId = WALLPAPER_RES[idx];
            final String key = "res:" + resId;
            bindImageAsync(rootFrame, wallpaperView, blurredWallpaperView, wallpaperScrim,
                    key, null, resId, uiPrefs.isTurboActive(), blurCallback);
            WallpaperBlurEngine.prepareFromResourceAsync(rootFrame.getContext(), resId, blurCallback);
        } else {
            WP_GENERATION.incrementAndGet();
            WallpaperBlurEngine.clear();
            wallpaperView.setVisibility(View.GONE);
            if (blurredWallpaperView != null) {
                blurredWallpaperView.setImageDrawable(null);
                blurredWallpaperView.setVisibility(View.GONE);
            }
            wallpaperScrim.setVisibility(View.GONE);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    SOLID_THEMES[idx]);
            rootFrame.setBackground(bg);
            if (onBlurReady != null) {
                onBlurReady.run();
            }
        }
    }

    private static void bindImageAsync(
            final FrameLayout rootFrame,
            final ImageView wallpaperView,
            final ImageView blurredWallpaperView,
            final View wallpaperScrim,
            final String key,
            final String filePath,
            final int resId,
            final boolean turboMode,
            final Runnable blurCallback) {

        wallpaperView.setVisibility(View.VISIBLE);
        wallpaperScrim.setVisibility(View.VISIBLE);
        rootFrame.setBackgroundColor(0xFF0A1622);

        if (key.equals(cachedWpKey) && cachedWpBitmap != null && !cachedWpBitmap.isRecycled()) {
            wallpaperView.setImageBitmap(cachedWpBitmap);
            if (blurredWallpaperView != null) {
                Bitmap blurred = WallpaperBlurEngine.getBlurredBitmap();
                if (blurred != null && !blurred.isRecycled()) {
                    blurredWallpaperView.setImageBitmap(blurred);
                }
            }
            return;
        }

        final boolean hadPrevious = (cachedWpKey != null && !key.equals(cachedWpKey));
        final int gen = WP_GENERATION.incrementAndGet();
        final Context appCtx = rootFrame.getContext().getApplicationContext();
        DisplayMetrics dm = appCtx.getResources().getDisplayMetrics();
        final int targetW = Math.max(1280, Math.min(1920, dm.widthPixels));
        final int targetH = Math.max(720, Math.min(1080, dm.heightPixels));

        WP_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap decoded = (filePath != null)
                        ? decodeScaledFileRgb565(filePath, targetW, targetH)
                        : decodeScaledResourceRgb565(appCtx, resId, targetW, targetH);
                if (decoded == null) return;
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != WP_GENERATION.get()) return;
                        cachedWpKey = key;
                        cachedWpBitmap = decoded;
                        if (hadPrevious && !turboMode) {
                            wallpaperView.animate().cancel();
                            wallpaperView.setAlpha(0.35f);
                            wallpaperView.setImageBitmap(decoded);
                            wallpaperView.animate().alpha(1f).setDuration(380).start();
                        } else {
                            wallpaperView.setAlpha(1f);
                            wallpaperView.setImageBitmap(decoded);
                        }
                        if (blurredWallpaperView != null) {
                            Bitmap blurred = WallpaperBlurEngine.getBlurredBitmap();
                            if (blurred != null && !blurred.isRecycled()) {
                                blurredWallpaperView.setImageBitmap(blurred);
                            }
                        }
                    }
                });
            }
        });
    }

    private static Bitmap decodeScaledFileRgb565(String path, int reqW, int reqH) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap decodeScaledResourceRgb565(Context ctx, int resId, int reqW, int reqH) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(ctx.getResources(), resId, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeResource(ctx.getResources(), resId, opts);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Feather-light edge scrim keeping the luminous wallpaper bright and clean by default
     * while scaling gracefully when users pick darker scrim levels for bright custom photos.
     */
    private static final class CinematicScrimDrawable extends Drawable {

        private final float multiplier;
        private final Paint verticalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint weatherFeatherPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int cachedW = -1;
        private int cachedH = -1;

        CinematicScrimDrawable(float multiplier) {
            this.multiplier = multiplier;
        }

        private int argb(int baseAlpha, int rgb) {
            int a = Math.max(0, Math.min(235, Math.round(baseAlpha * multiplier)));
            return (a << 24) | (rgb & 0x00FFFFFF);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) return;

            if (w != cachedW || h != cachedH) {
                cachedW = w;
                cachedH = h;
                int ink = 0x061018;
                verticalPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, h,
                        new int[]{
                                argb(0x46, ink),
                                0x00061018,
                                argb(0x08, ink),
                                argb(0x48, ink),
                                argb(0x88, ink)
                        },
                        new float[]{0.00f, 0.14f, 0.48f, 0.78f, 1.00f},
                        Shader.TileMode.CLAMP));

                weatherFeatherPaint.setShader(new RadialGradient(
                        w * 0.80f, h * 0.34f, Math.max(24f, h * 0.38f),
                        new int[]{argb(0x36, ink), 0x00061018},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP));
            }

            canvas.drawRect(b, verticalPaint);
            canvas.drawRect(b, weatherFeatherPaint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Optional subtle dynamic ambient aura tinted smoothly to the focused app's brand color.
     */
    public static final class AmbientAuraDrawable extends Drawable {

        private static final DecelerateInterpolator AURA_INTERP = new DecelerateInterpolator(1.5f);

        private int fromColor = 0xFF4A74B8;
        private int currentColor = 0xFF4A74B8;
        private int targetColor = 0xFF4A74B8;
        private float blendProgress = 1f;
        private boolean enabled = false;
        private ValueAnimator colorAnim;

        private final Paint bottomFromPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint topFromPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bottomToPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint topToPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int cachedW = -1;
        private int cachedH = -1;

        public AmbientAuraDrawable() {
            applyFromFilter(fromColor);
            applyToFilter(targetColor);
        }

        public void setEnabled(boolean enabled) {
            if (this.enabled != enabled) {
                this.enabled = enabled;
                if (!enabled) {
                    cancel();
                }
                invalidateSelf();
            }
        }

        public void cancel() {
            if (colorAnim != null) {
                colorAnim.cancel();
                colorAnim = null;
            }
        }

        private void applyToFilter(int color) {
            ColorFilter cf = (color == 0)
                    ? null
                    : new PorterDuffColorFilter(0xFF000000 | (color & 0x00FFFFFF), PorterDuff.Mode.SRC_IN);
            bottomToPaint.setColorFilter(cf);
            topToPaint.setColorFilter(cf);
        }

        private void applyFromFilter(int color) {
            ColorFilter cf = (color == 0)
                    ? null
                    : new PorterDuffColorFilter(0xFF000000 | (color & 0x00FFFFFF), PorterDuff.Mode.SRC_IN);
            bottomFromPaint.setColorFilter(cf);
            topFromPaint.setColorFilter(cf);
        }

        private static int blendRgb(int c1, int c2, float f) {
            int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
            int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
            int r = Math.round(r1 + (r2 - r1) * f);
            int g = Math.round(g1 + (g2 - g1) * f);
            int b = Math.round(b1 + (b2 - b1) * f);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }

        public void animateToColor(int newColor) {
            if (!enabled || newColor == 0 || newColor == targetColor) return;
            cancel();
            fromColor = (currentColor != 0) ? currentColor : newColor;
            targetColor = newColor;
            applyFromFilter(fromColor);
            applyToFilter(targetColor);
            if (fromColor == targetColor) {
                currentColor = targetColor;
                blendProgress = 1f;
                invalidateSelf();
                return;
            }
            blendProgress = 0f;
            colorAnim = ValueAnimator.ofFloat(0f, 1f);
            colorAnim.setDuration(340);
            colorAnim.setInterpolator(AURA_INTERP);
            colorAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    blendProgress = animation.getAnimatedFraction();
                    currentColor = blendRgb(fromColor, targetColor, blendProgress);
                    invalidateSelf();
                }
            });
            colorAnim.start();
        }

        @Override
        public void draw(Canvas canvas) {
            if (!enabled || (targetColor == 0 && fromColor == 0)) return;
            Rect b = getBounds();
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) return;

            if (w != cachedW || h != cachedH) {
                cachedW = w;
                cachedH = h;
                RadialGradient bottomShader = new RadialGradient(
                        w * 0.50f, h * 0.94f, Math.max(40f, w * 0.65f),
                        new int[]{0x32FFFFFF, 0x10FFFFFF, Color.TRANSPARENT},
                        new float[]{0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP);
                RadialGradient topShader = new RadialGradient(
                        w * 0.16f, h * 0.16f, Math.max(30f, w * 0.42f),
                        new int[]{0x14FFFFFF, Color.TRANSPARENT},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP);
                bottomFromPaint.setShader(bottomShader);
                bottomToPaint.setShader(bottomShader);
                topFromPaint.setShader(topShader);
                topToPaint.setShader(topShader);
            }

            if (blendProgress >= 0.999f) {
                if (targetColor != 0) {
                    bottomToPaint.setAlpha(255);
                    topToPaint.setAlpha(255);
                    canvas.drawRect(b, bottomToPaint);
                    canvas.drawRect(b, topToPaint);
                }
            } else {
                int toAlpha = Math.round(255f * blendProgress);
                int fromAlpha = 255 - toAlpha;
                if (fromAlpha > 0 && fromColor != 0) {
                    bottomFromPaint.setAlpha(fromAlpha);
                    topFromPaint.setAlpha(fromAlpha);
                    canvas.drawRect(b, bottomFromPaint);
                    canvas.drawRect(b, topFromPaint);
                }
                if (toAlpha > 0 && targetColor != 0) {
                    bottomToPaint.setAlpha(toAlpha);
                    topToPaint.setAlpha(toAlpha);
                    canvas.drawRect(b, bottomToPaint);
                    canvas.drawRect(b, topToPaint);
                }
            }
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static boolean saveUriAsWallpaper(Activity activity, Uri uri, UiPreferences uiPrefs) {
        InputStream is1 = null;
        InputStream is2 = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            is1 = activity.getContentResolver().openInputStream(uri);
            if (is1 == null) return false;
            BitmapFactory.decodeStream(is1, null, bounds);
            is1.close();
            is1 = null;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 1920, 1080);
            is2 = activity.getContentResolver().openInputStream(uri);
            if (is2 == null) return false;
            Bitmap bmp = BitmapFactory.decodeStream(is2, null, opts);
            is2.close();
            is2 = null;
            return writeWallpaperBitmap(bmp, uiPrefs);
        } catch (Exception e) {
            return false;
        } finally {
            if (is1 != null) {
                try { is1.close(); } catch (Exception ignored) {}
            }
            if (is2 != null) {
                try { is2.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static boolean saveFileAsWallpaper(File file, UiPreferences uiPrefs) {
        try {
            Bitmap bmp = decodeScaledFile(file.getAbsolutePath());
            return writeWallpaperBitmap(bmp, uiPrefs);
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean saveBytesAsWallpaper(byte[] data, UiPreferences uiPrefs) {
        if (data == null || data.length == 0 || uiPrefs == null) return false;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 1920, 1080);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            return writeWallpaperBitmap(bmp, uiPrefs);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean writeWallpaperBitmap(Bitmap bmp, UiPreferences uiPrefs) {
        if (bmp == null) return false;
        File out = uiPrefs.getCustomWallpaperFile();
        File tmpFile = new File(out.getParentFile(), out.getName() + ".tmp");
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmpFile);
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.flush();
            try { fos.getFD().sync(); } catch (Exception ignored) {}
            fos.close();
            fos = null;
            if (!tmpFile.renameTo(out)) {
                //noinspection ResultOfMethodCallIgnored
                out.delete();
                if (!tmpFile.renameTo(out)) {
                    //noinspection ResultOfMethodCallIgnored
                    tmpFile.delete();
                    return false;
                }
            }
            uiPrefs.setCustomWallpaperEnabled(true);
            return true;
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            tmpFile.delete();
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
            if (!bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    private static Bitmap decodeScaledFile(String path) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 1920, 1080);
            return BitmapFactory.decodeFile(path, opts);
        } catch (Exception e) {
            return null;
        }
    }

    static int computeSampleSize(int w, int h, int reqW, int reqH) {
        int inSample = 1;
        if (h > reqH || w > reqW) {
            int halfH = h / 2;
            int halfW = w / 2;
            while ((halfH / inSample) >= reqH && (halfW / inSample) >= reqW) {
                inSample *= 2;
            }
        }
        return inSample;
    }

    public static List<File> scanLocalImages() {
        return scanLocalImages(null);
    }

    @SuppressWarnings("deprecation")
    public static List<File> scanLocalImages(Context ctx) {
        List<File> results = new ArrayList<>();
        List<File> roots = new ArrayList<>();
        roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS));
        roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES));
        roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM));
        if (ctx != null) {
            File extFiles = ctx.getExternalFilesDir(null);
            if (extFiles != null) roots.add(extFiles);
        }

        File storageDir = new File("/storage");
        File[] mounts = storageDir.listFiles();
        if (mounts != null) {
            for (File m : mounts) {
                String n = m.getName();
                if (!n.equals("emulated") && !n.equals("self")) {
                    roots.add(m);
                }
            }
        }

        for (File r : roots) {
            collectImages(r, 0, results);
        }
        return results;
    }

    private static void collectImages(File dir, int depth, List<File> out) {
        if (dir == null || !dir.exists() || !dir.isDirectory() || depth > 2 || out.size() >= 40) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (out.size() >= 40) break;
            if (f.isDirectory()) {
                collectImages(f, depth + 1, out);
            } else {
                String lower = f.getName().toLowerCase(Locale.US);
                if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                        || lower.endsWith(".png") || lower.endsWith(".webp")) {
                    out.add(f);
                }
            }
        }
    }
}
