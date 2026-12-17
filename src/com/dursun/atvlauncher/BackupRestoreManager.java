package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Full JSON Backup & Restore manager for transferring launcher layout, favorites,
 * hidden apps, custom tile names/colors, and appearance settings across TVs.
 */
public final class BackupRestoreManager {

    public static final int REQ_EXPORT_BACKUP = 4103;
    public static final int REQ_IMPORT_BACKUP = 4104;
    public static final String BACKUP_FILE_NAME = "android_tv_launcher_backup.json";
    private static final String MAIN_PREFS_NAME = "atv_launcher_prefs";

    private BackupRestoreManager() {}

    public static String buildBackupJson(Context ctx, TileCustomizationStore customStore) throws Exception {
        SharedPreferences prefs = ctx.getApplicationContext()
                .getSharedPreferences(MAIN_PREFS_NAME, Context.MODE_PRIVATE);

        JSONObject root = new JSONObject();
        root.put("app", "Android Tv Launcher");
        root.put("version", 10);
        root.put("timestamp", System.currentTimeMillis());

        JSONObject prefsObj = new JSONObject();
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            Object val = entry.getValue();
            if (val == null) continue;
            JSONObject item = new JSONObject();
            if (val instanceof Boolean) {
                item.put("t", "B");
                item.put("v", val);
            } else if (val instanceof Integer) {
                item.put("t", "I");
                item.put("v", val);
            } else if (val instanceof Long) {
                item.put("t", "L");
                item.put("v", val);
            } else if (val instanceof Float) {
                item.put("t", "F");
                item.put("v", ((Float) val).doubleValue());
            } else if (val instanceof String) {
                item.put("t", "S");
                item.put("v", val);
            } else if (val instanceof Set) {
                item.put("t", "SS");
                JSONArray arr = new JSONArray();
                for (Object elem : (Set<?>) val) {
                    if (elem != null) arr.put(elem.toString());
                }
                item.put("v", arr);
            } else {
                continue;
            }
            prefsObj.put(key, item);
        }
        root.put("prefs", prefsObj);

        if (customStore != null) {
            root.put("tile_customizations", customStore.exportToJson());
        }

        return root.toString(2);
    }

    public static boolean restoreFromJson(
            Context ctx,
            String jsonText,
            TileCustomizationStore customStore) {
        if (jsonText == null || jsonText.trim().isEmpty()) return false;
        try {
            JSONObject root = new JSONObject(jsonText);
            JSONObject prefsObj = root.optJSONObject("prefs");
            if (prefsObj == null) return false;

            SharedPreferences prefs = ctx.getApplicationContext()
                    .getSharedPreferences(MAIN_PREFS_NAME, Context.MODE_PRIVATE);
            SharedPreferences.Editor ed = prefs.edit();
            ed.clear();

            Iterator<String> keys = prefsObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONObject item = prefsObj.optJSONObject(k);
                if (item == null) continue;
                String t = item.optString("t", "");
                if ("B".equals(t)) {
                    ed.putBoolean(k, item.optBoolean("v", false));
                } else if ("I".equals(t)) {
                    ed.putInt(k, item.optInt("v", 0));
                } else if ("L".equals(t)) {
                    ed.putLong(k, item.optLong("v", 0L));
                } else if ("F".equals(t)) {
                    ed.putFloat(k, (float) item.optDouble("v", 0.0));
                } else if ("S".equals(t)) {
                    ed.putString(k, item.optString("v", ""));
                } else if ("SS".equals(t)) {
                    JSONArray arr = item.optJSONArray("v");
                    Set<String> set = new HashSet<>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            set.add(arr.optString(i, ""));
                        }
                    }
                    ed.putStringSet(k, set);
                }
            }
            ed.commit();

            if (customStore != null && root.has("tile_customizations")) {
                customStore.importFromJson(root.optJSONObject("tile_customizations"));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    public static File exportBackupToDefaultFile(Context ctx, TileCustomizationStore customStore) {
        try {
            String json = buildBackupJson(ctx, customStore);
            byte[] bytes = json.getBytes("UTF-8");

            // 1. Try public Download folder first (easy TV/USB access)
            File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File publicFile = new File(dlDir, BACKUP_FILE_NAME);
            if (tryWriteBytes(publicFile, bytes)) {
                return publicFile;
            }

            // 2. Fallback to app external files directory (works cleanly under Android 11+ Scoped Storage)
            File extDir = ctx.getExternalFilesDir(null);
            if (extDir != null) {
                File extFile = new File(extDir, BACKUP_FILE_NAME);
                if (tryWriteBytes(extFile, bytes)) {
                    return extFile;
                }
            }

            // 3. Final fallback to private filesDir
            File privFile = new File(ctx.getFilesDir(), BACKUP_FILE_NAME);
            if (tryWriteBytes(privFile, bytes)) {
                return privFile;
            }
        } catch (Exception ignored) {}
        return null;
    }

    @SuppressWarnings("deprecation")
    public static File findLatestLocalBackup(Context ctx) {
        File[] candidates = {
                new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), BACKUP_FILE_NAME),
                ctx.getExternalFilesDir(null) != null ? new File(ctx.getExternalFilesDir(null), BACKUP_FILE_NAME) : null,
                new File(ctx.getFilesDir(), BACKUP_FILE_NAME)
        };
        File best = null;
        for (File f : candidates) {
            if (f != null && f.exists() && f.canRead() && f.length() > 0) {
                if (best == null || f.lastModified() >= best.lastModified()) {
                    best = f;
                }
            }
        }
        return best;
    }

    public static boolean importBackupFromLocalFile(Context ctx, TileCustomizationStore customStore) {
        File f = findLatestLocalBackup(ctx);
        if (f == null) return false;
        try {
            String json = readAllUtf8(new FileInputStream(f));
            return restoreFromJson(ctx, json, customStore);
        } catch (Exception e) {
            return false;
        }
    }

    public static void openSafExportPicker(Activity activity) {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, BACKUP_FILE_NAME);
            activity.startActivityForResult(intent, REQ_EXPORT_BACKUP);
        } catch (Exception e) {
            Toast.makeText(activity, "Sistem dosya seçici bulunamadı, yerel yedek kullanın", Toast.LENGTH_SHORT).show();
        }
    }

    public static void openSafImportPicker(Activity activity) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            activity.startActivityForResult(intent, REQ_IMPORT_BACKUP);
        } catch (Exception e) {
            Toast.makeText(activity, "Sistem dosya seçici bulunamadı, yerel yedeği deneyin", Toast.LENGTH_SHORT).show();
        }
    }

    public static boolean handleActivityResult(
            Activity activity,
            int requestCode,
            int resultCode,
            Intent data,
            TileCustomizationStore customStore,
            Runnable onRestored) {
        if (requestCode != REQ_EXPORT_BACKUP && requestCode != REQ_IMPORT_BACKUP) {
            return false;
        }
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return true;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT_BACKUP) {
            try {
                String json = buildBackupJson(activity, customStore);
                OutputStream os = activity.getContentResolver().openOutputStream(uri);
                if (os != null) {
                    os.write(json.getBytes("UTF-8"));
                    os.flush();
                    os.close();
                    Toast.makeText(activity, "Yedek dosyası kaydedildi", Toast.LENGTH_SHORT).show();
                    return true;
                }
            } catch (Exception ignored) {}
            Toast.makeText(activity, "Yedek kaydedilemedi", Toast.LENGTH_SHORT).show();
            return true;
        } else {
            try {
                InputStream is = activity.getContentResolver().openInputStream(uri);
                if (is != null) {
                    String json = readAllUtf8(is);
                    if (restoreFromJson(activity, json, customStore)) {
                        Toast.makeText(activity, "Yedek başarıyla geri yüklendi", Toast.LENGTH_SHORT).show();
                        if (onRestored != null) onRestored.run();
                        return true;
                    }
                }
            } catch (Exception ignored) {}
            Toast.makeText(activity, "Geçersiz yedek dosyası", Toast.LENGTH_SHORT).show();
            return true;
        }
    }

    private static boolean tryWriteBytes(File target, byte[] bytes) {
        FileOutputStream fos = null;
        try {
            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            fos = new FileOutputStream(target);
            fos.write(bytes);
            fos.flush();
            return true;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static String readAllUtf8(InputStream is) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        try {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } finally {
            br.close();
        }
        return sb.toString();
    }
}
