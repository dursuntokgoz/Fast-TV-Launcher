package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Map;

/**
 * Per-app Tile Customization Studio store:
 * - Custom display label
 * - Custom matte/vibrant studio color preset (8 curated ATV presets or Auto)
 * - Custom 16:9 banner image scaled to max 640x360 JPEG (88%) for low-RAM TV devices
 */
public final class TileCustomizationStore {

    public static final int REQ_PICK_TILE_BANNER = 4102;
    private static final String PREFS_NAME = "atv_launcher_tile_custom";
    private static final String KEY_LABEL_PREFIX = "lbl_";
    private static final String KEY_COLOR_PREFIX = "col_";
    private static final int MAX_BANNER_W = 640;
    private static final int MAX_BANNER_H = 360;

    private static final String[] COLOR_PRESET_KEYS = {
            "preset_pearl",
            "preset_emerald",
            "preset_ruby",
            "preset_ocean",
            "preset_amber",
            "preset_purple",
            "preset_anthracite",
            "preset_teal"
    };

    public static int getColorPresetCount() {
        return COLOR_PRESET_KEYS.length;
    }

    public static String getColorPresetName(UiPreferences prefs, int idx) {
        if (idx < 0 || idx >= COLOR_PRESET_KEYS.length) return "";
        return L10n.t(prefs, COLOR_PRESET_KEYS[idx]);
    }

    private static final int[] PRESET_TOP_COLORS = {
            0xFFECEFF4, // Saf İnci
            0xFF2E7D32, // Zümrüt
            0xFFC62828, // Yakut
            0xFF0277BD, // Okyanus
            0xFFEF6C00, // Kehribar
            0xFF6A1B9A, // Mor
            0xFF1E293B, // Antrasit
            0xFF00695C  // Petrol
    };

    private static final int[] PRESET_BOT_COLORS = {
            0xFFDCE3EC, // Saf İnci
            0xFF1B5E20, // Zümrüt
            0xFF8E1B1B, // Yakut
            0xFF015284, // Okyanus
            0xFFBF5200, // Kehribar
            0xFF4A116E, // Mor
            0xFF0F172A, // Antrasit
            0xFF00463D  // Petrol
    };

    private static final int[] PRESET_GLOW_COLORS = {
            0xFF64748B, // Saf İnci
            0xFF4CAF50, // Zümrüt
            0xFFEF5350, // Yakut
            0xFF29B6F6, // Okyanus
            0xFFFF9800, // Kehribar
            0xFFAB47BC, // Mor
            0xFF475569, // Antrasit
            0xFF26A69A  // Petrol
    };

    private final Context appContext;
    private final SharedPreferences prefs;

    public TileCustomizationStore(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = this.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static ColorExtractor.TileColorStyle getColorStyleForPreset(int presetIndex) {
        if (presetIndex < 0 || presetIndex >= PRESET_TOP_COLORS.length) {
            return null;
        }
        boolean light = (presetIndex == 0);
        return new ColorExtractor.TileColorStyle(
                PRESET_TOP_COLORS[presetIndex],
                PRESET_BOT_COLORS[presetIndex],
                PRESET_GLOW_COLORS[presetIndex],
                light,
                false);
    }

    public String getCustomLabel(String pkg) {
        if (pkg == null) return null;
        String v = prefs.getString(KEY_LABEL_PREFIX + pkg, null);
        return (v != null && !v.trim().isEmpty()) ? v.trim() : null;
    }

    public void setCustomLabel(String pkg, String label) {
        if (pkg == null) return;
        SharedPreferences.Editor ed = prefs.edit();
        if (label == null || label.trim().isEmpty()) {
            ed.remove(KEY_LABEL_PREFIX + pkg);
        } else {
            ed.putString(KEY_LABEL_PREFIX + pkg, label.trim());
        }
        ed.apply();
    }

    public int getCustomColorPreset(String pkg) {
        if (pkg == null) return -1;
        int val = prefs.getInt(KEY_COLOR_PREFIX + pkg, -1);
        if (val < 0 || val >= PRESET_TOP_COLORS.length) return -1;
        return val;
    }

    public void setCustomColorPreset(String pkg, int presetIndex) {
        if (pkg == null) return;
        SharedPreferences.Editor ed = prefs.edit();
        if (presetIndex < 0 || presetIndex >= PRESET_TOP_COLORS.length) {
            ed.remove(KEY_COLOR_PREFIX + pkg);
        } else {
            ed.putInt(KEY_COLOR_PREFIX + pkg, presetIndex);
        }
        ed.apply();
    }

    public File getBannerFile(Context ctx, String pkg) {
        Context c = (ctx != null) ? ctx.getApplicationContext() : appContext;
        File dir = new File(c.getFilesDir(), "custom_banners");
        String safe = sanitizePkg(pkg);
        File candidate = new File(dir, safe + ".jpg");
        try {
            String dirCanon = dir.getCanonicalPath();
            String candCanon = candidate.getCanonicalPath();
            if (!candCanon.startsWith(dirCanon + File.separator)) {
                return new File(dir, "unknown.jpg");
            }
        } catch (Exception ignored) {
            return new File(dir, "unknown.jpg");
        }
        return candidate;
    }

    public Drawable loadCustomBanner(Context ctx, String pkg) {
        if (pkg == null) return null;
        File f = getBannerFile(ctx, pkg);
        if (!f.exists() || !f.canRead()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            if (bmp == null) return null;
            Context c = (ctx != null) ? ctx : appContext;
            return new BitmapDrawable(c.getResources(), bmp);
        } catch (Exception ignored) {
            return null;
        }
    }

    public boolean saveCustomBannerFromUri(Context ctx, String pkg, Uri uri) {
        if (pkg == null || uri == null) return false;
        Context c = (ctx != null) ? ctx : appContext;
        InputStream is1 = null;
        InputStream is2 = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            is1 = c.getContentResolver().openInputStream(uri);
            if (is1 == null) return false;
            BitmapFactory.decodeStream(is1, null, bounds);
            is1.close();
            is1 = null;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = WallpaperManagerHelper.computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_BANNER_W, MAX_BANNER_H);
            is2 = c.getContentResolver().openInputStream(uri);
            if (is2 == null) return false;
            Bitmap raw = BitmapFactory.decodeStream(is2, null, opts);
            is2.close();
            is2 = null;
            return writeScaledBanner(c, pkg, raw);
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

    public boolean saveCustomBannerFromFile(String pkg, File file) {
        if (pkg == null || file == null || !file.exists()) return false;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = WallpaperManagerHelper.computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_BANNER_W, MAX_BANNER_H);
            Bitmap raw = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            return writeScaledBanner(appContext, pkg, raw);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean saveCustomBannerFromBytes(String pkg, byte[] data) {
        if (pkg == null || data == null || data.length == 0) return false;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = WallpaperManagerHelper.computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_BANNER_W, MAX_BANNER_H);
            Bitmap raw = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            return writeScaledBanner(appContext, pkg, raw);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean writeScaledBanner(Context ctx, String pkg, Bitmap raw) {
        if (raw == null) return false;
        Bitmap out = null;
        FileOutputStream fos = null;
        File target = getBannerFile(ctx, pkg);
        File tmpFile = new File(target.getParentFile(), target.getName() + ".tmp");
        try {
            int sw = raw.getWidth();
            int sh = raw.getHeight();
            if (sw <= 0 || sh <= 0) {
                return false;
            }
            out = Bitmap.createBitmap(MAX_BANNER_W, MAX_BANNER_H, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            float scale = Math.max((float) MAX_BANNER_W / sw, (float) MAX_BANNER_H / sh);
            float dx = (MAX_BANNER_W - sw * scale) * 0.5f;
            float dy = (MAX_BANNER_H - sh * scale) * 0.5f;
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(dx, dy);
            canvas.drawBitmap(raw, m, paint);
            raw.recycle();

            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            fos = new FileOutputStream(tmpFile);
            out.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.flush();
            try { fos.getFD().sync(); } catch (Exception ignored) {}
            fos.close();
            fos = null;
            if (!tmpFile.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                target.delete();
                if (!tmpFile.renameTo(target)) {
                    //noinspection ResultOfMethodCallIgnored
                    tmpFile.delete();
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            tmpFile.delete();
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
            if (!raw.isRecycled()) raw.recycle();
            if (out != null && !out.isRecycled()) out.recycle();
        }
    }

    public void resetCustomization(Context ctx, String pkg) {
        if (pkg == null) return;
        prefs.edit()
                .remove(KEY_LABEL_PREFIX + pkg)
                .remove(KEY_COLOR_PREFIX + pkg)
                .apply();
        File f = getBannerFile(ctx, pkg);
        if (f.exists()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    public boolean hasCustomization(Context ctx, String pkg) {
        if (pkg == null) return false;
        if (getCustomLabel(pkg) != null) return true;
        if (getCustomColorPreset(pkg) >= 0) return true;
        return getBannerFile(ctx, pkg).exists();
    }

    public static void openSystemBannerPicker(Activity activity) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            activity.startActivityForResult(intent, REQ_PICK_TILE_BANNER);
        } catch (Exception e) {
            Toast.makeText(activity,
                    L10n.t(new UiPreferences(activity), "file_picker_missing"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    public JSONObject exportToJson() {
        JSONObject root = new JSONObject();
        try {
            JSONObject labels = new JSONObject();
            JSONObject colors = new JSONObject();
            Map<String, ?> all = prefs.getAll();
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                String k = entry.getKey();
                Object v = entry.getValue();
                if (k.startsWith(KEY_LABEL_PREFIX) && v instanceof String) {
                    labels.put(k.substring(KEY_LABEL_PREFIX.length()), v);
                } else if (k.startsWith(KEY_COLOR_PREFIX) && v instanceof Integer) {
                    colors.put(k.substring(KEY_COLOR_PREFIX.length()), v);
                }
            }
            root.put("labels", labels);
            root.put("colors", colors);
        } catch (Exception ignored) {}
        return root;
    }

    public void importFromJson(JSONObject root) {
        if (root == null) return;
        SharedPreferences.Editor ed = prefs.edit();
        ed.clear();
        try {
            JSONObject labels = root.optJSONObject("labels");
            if (labels != null) {
                Iterator<String> it = labels.keys();
                while (it.hasNext()) {
                    String pkg = it.next();
                    String lbl = labels.optString(pkg, "");
                    if (!lbl.trim().isEmpty()) {
                        ed.putString(KEY_LABEL_PREFIX + pkg, lbl.trim());
                    }
                }
            }
            JSONObject colors = root.optJSONObject("colors");
            if (colors != null) {
                Iterator<String> it = colors.keys();
                while (it.hasNext()) {
                    String pkg = it.next();
                    int idx = colors.optInt(pkg, -1);
                    if (idx >= 0 && idx < PRESET_TOP_COLORS.length) {
                        ed.putInt(KEY_COLOR_PREFIX + pkg, idx);
                    }
                }
            }
        } catch (Exception ignored) {}
        ed.commit();
    }

    static String sanitizePkg(String pkg) {
        if (pkg == null || pkg.isEmpty()) return "unknown";
        String s = pkg.replaceAll("[^a-zA-Z0-9._-]", "_");
        while (s.contains("..")) {
            s = s.replace("..", "_");
        }
        while (s.startsWith(".")) {
            s = "_" + s.substring(1);
        }
        return s.isEmpty() ? "unknown" : s;
    }
}
