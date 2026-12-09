package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Environment;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Manages built-in 1080p wallpapers, dark solid themes, and user-chosen
 * wallpapers via Android system picker (SAF) or local TV/USB folder browser.
 */
public final class WallpaperManagerHelper {

    public static final int REQ_PICK_WALLPAPER = 4101;

    public static final int[] WALLPAPER_RES = {
            R.drawable.wp_mountains,
            R.drawable.wp_ocean,
            R.drawable.wp_forest,
            R.drawable.wp_waves,
            0, // Obsidyen (Düz Koyu)
            0  // Saf Siyah (OLED)
    };

    public static final int[][] SOLID_THEMES = {
            null,
            null,
            null,
            null,
            {0xFF1A1C22, 0xFF111317, 0xFF0A0B0E},
            {0xFF000000, 0xFF060606, 0xFF000000}
    };

    public static final String[] THEME_NAMES = {
            "Dağ Manzarası (Alacakaranlık)",
            "Okyanus Kıyısı (Gün Batımı)",
            "Sisli Orman",
            "Koyu Mimari Dalgalar",
            "Obsidyen (Düz Koyu)",
            "Saf Siyah (OLED)"
    };

    private WallpaperManagerHelper() {}

    public static void openSystemImagePicker(Activity activity) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            activity.startActivityForResult(intent, REQ_PICK_WALLPAPER);
        } catch (Exception e) {
            Toast.makeText(activity, "Dosya seçici bulunamadı, TV & USB tarayıcıyı deneyin", Toast.LENGTH_SHORT).show();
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
            Toast.makeText(activity, "Özel duvar kağıdı uygulandı", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(activity, "Görsel yüklenemedi", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    public static void showLocalImageBrowser(
            final Activity activity,
            final UiPreferences uiPrefs,
            final Runnable onApplied) {

        final List<File> found = scanLocalImages();
        if (found.isEmpty()) {
            Toast.makeText(
                    activity,
                    "Download / Pictures / USB içinde görsel (.jpg/.png) bulunamadı",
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
                "TV & USB Görselleri",
                found.size() + " görsel bulundu",
                labels,
                new TvDialogHelper.OnItemSelected() {
                    @Override
                    public void onSelect(int index) {
                        File selected = found.get(index);
                        if (saveFileAsWallpaper(selected, uiPrefs)) {
                            Toast.makeText(activity, "Duvar kağıdı ayarlandı: " + selected.getName(), Toast.LENGTH_SHORT).show();
                            if (onApplied != null) onApplied.run();
                        } else {
                            Toast.makeText(activity, "Görsel okunamadı", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    public static void applyBackground(
            FrameLayout rootFrame,
            ImageView wallpaperView,
            View wallpaperScrim,
            AppRepository repository,
            UiPreferences uiPrefs) {

        wallpaperScrim.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                uiPrefs.getScrimColors()));

        // 1. User-picked wallpaper stored in private filesDir
        File savedUserWp = uiPrefs.getCustomWallpaperFile();
        if (uiPrefs.isCustomWallpaperEnabled() && savedUserWp.exists() && savedUserWp.canRead()) {
            Bitmap bmp = decodeScaledFile(savedUserWp.getAbsolutePath());
            if (bmp != null) {
                wallpaperView.setImageBitmap(bmp);
                wallpaperView.setVisibility(View.VISIBLE);
                wallpaperScrim.setVisibility(View.VISIBLE);
                rootFrame.setBackgroundColor(0xFF0A0B0E);
                return;
            }
        }

        // 2. Fallback legacy /sdcard/Download/wallpaper.jpg
        @SuppressWarnings("deprecation")
        File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File legacyJpg = new File(dlDir, "wallpaper.jpg");
        File legacyPng = new File(dlDir, "wallpaper.png");
        File legacy = legacyJpg.exists() ? legacyJpg : (legacyPng.exists() ? legacyPng : null);
        if (uiPrefs.isCustomWallpaperEnabled() && legacy != null && legacy.canRead()) {
            Bitmap bmp = decodeScaledFile(legacy.getAbsolutePath());
            if (bmp != null) {
                wallpaperView.setImageBitmap(bmp);
                wallpaperView.setVisibility(View.VISIBLE);
                wallpaperScrim.setVisibility(View.VISIBLE);
                rootFrame.setBackgroundColor(0xFF0A0B0E);
                return;
            }
        }

        // 3. Built-in 1080p wallpapers or solid themes
        int idx = repository.getThemeIndex();
        if (idx < 0 || idx >= THEME_NAMES.length) idx = 0;

        if (WALLPAPER_RES[idx] != 0) {
            wallpaperView.setImageResource(WALLPAPER_RES[idx]);
            wallpaperView.setVisibility(View.VISIBLE);
            wallpaperScrim.setVisibility(View.VISIBLE);
            rootFrame.setBackgroundColor(0xFF0A0B0E);
        } else {
            wallpaperView.setVisibility(View.GONE);
            wallpaperScrim.setVisibility(View.GONE);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    SOLID_THEMES[idx]);
            rootFrame.setBackground(bg);
        }
    }

    private static boolean saveUriAsWallpaper(Activity activity, Uri uri, UiPreferences uiPrefs) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream is1 = activity.getContentResolver().openInputStream(uri);
            if (is1 == null) return false;
            BitmapFactory.decodeStream(is1, null, bounds);
            is1.close();

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 1920, 1080);
            InputStream is2 = activity.getContentResolver().openInputStream(uri);
            if (is2 == null) return false;
            Bitmap bmp = BitmapFactory.decodeStream(is2, null, opts);
            is2.close();
            return writeWallpaperBitmap(bmp, uiPrefs);
        } catch (Exception e) {
            return false;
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

    private static boolean writeWallpaperBitmap(Bitmap bmp, UiPreferences uiPrefs) {
        if (bmp == null) return false;
        try {
            File out = uiPrefs.getCustomWallpaperFile();
            FileOutputStream fos = new FileOutputStream(out);
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.flush();
            fos.close();
            bmp.recycle();
            uiPrefs.setCustomWallpaperEnabled(true);
            return true;
        } catch (Exception e) {
            return false;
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

    private static int computeSampleSize(int w, int h, int reqW, int reqH) {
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

    @SuppressWarnings("deprecation")
    private static List<File> scanLocalImages() {
        List<File> results = new ArrayList<>();
        List<File> roots = new ArrayList<>();
        roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS));
        roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES));
        roots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM));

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
