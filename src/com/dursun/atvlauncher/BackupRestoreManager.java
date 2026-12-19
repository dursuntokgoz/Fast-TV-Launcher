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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Full JSON Backup & Restore manager for transferring launcher layout, favorites,
 * hidden apps, custom tile names/colors, and appearance settings across TVs.
 * Backward-compatible with v6+ JSON backups; validates entire payload in memory
 * before modifying SharedPreferences so corrupt/empty JSON never wipes user settings.
 */
public final class BackupRestoreManager {

    public static final int REQ_EXPORT_BACKUP = 4103;
    public static final int REQ_IMPORT_BACKUP = 4104;
    public static final String BACKUP_FILE_NAME = "android_tv_launcher_backup.json";
    private static final String MAIN_PREFS_NAME = "atv_launcher_prefs";
    static final int MAX_BACKUP_BYTES = 2 * 1024 * 1024; // 2 MB cap to prevent OOM

    private BackupRestoreManager() {}

    public static String buildBackupJson(Context ctx, TileCustomizationStore customStore) throws Exception {
        SharedPreferences prefs = ctx.getApplicationContext()
                .getSharedPreferences(MAIN_PREFS_NAME, Context.MODE_PRIVATE);

        JSONObject root = new JSONObject();
        root.put("app", "Fast TV Launcher");
        root.put("version", 11);
        root.put("timestamp", System.currentTimeMillis());

        JSONObject prefsObj = new JSONObject();
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (UiPreferences.KEY_PIN_CODE.equals(key)) continue; // Never export local device PIN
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

    /**
     * Parses and validates backup JSON into an in-memory map before touching SharedPreferences.
     * Returns null if JSON is malformed, missing "prefs", or has zero valid preference entries.
     */
    static Map<String, Object> parseValidatedPrefs(String jsonText) {
        if (jsonText == null || jsonText.trim().isEmpty()) return null;
        if (jsonText.length() > MAX_BACKUP_BYTES) return null;
        try {
            JSONObject root = new JSONObject(jsonText);
            JSONObject prefsObj = root.optJSONObject("prefs");
            if (prefsObj == null) return null;

            Map<String, Object> parsed = new LinkedHashMap<>();
            Iterator<String> keys = prefsObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                if (k == null || k.isEmpty() || UiPreferences.KEY_PIN_CODE.equals(k)) continue;
                JSONObject item = prefsObj.optJSONObject(k);
                if (item == null || !item.has("t") || !item.has("v")) continue;
                String t = item.optString("t", "");
                if ("B".equals(t)) {
                    parsed.put(k, Boolean.valueOf(item.optBoolean("v", false)));
                } else if ("I".equals(t)) {
                    parsed.put(k, Integer.valueOf(item.optInt("v", 0)));
                } else if ("L".equals(t)) {
                    parsed.put(k, Long.valueOf(item.optLong("v", 0L)));
                } else if ("F".equals(t)) {
                    parsed.put(k, Float.valueOf((float) item.optDouble("v", 0.0)));
                } else if ("S".equals(t)) {
                    parsed.put(k, item.optString("v", ""));
                } else if ("SS".equals(t)) {
                    JSONArray arr = item.optJSONArray("v");
                    if (arr == null) continue;
                    Set<String> set = new HashSet<>();
                    for (int i = 0; i < arr.length(); i++) {
                        set.add(arr.optString(i, ""));
                    }
                    parsed.put(k, set);
                }
            }
            return parsed.isEmpty() ? null : parsed;
        } catch (Exception ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static boolean restoreFromJson(
            Context ctx,
            String jsonText,
            TileCustomizationStore customStore) {
        Map<String, Object> validated = parseValidatedPrefs(jsonText);
        if (validated == null) return false;

        try {
            JSONObject root = new JSONObject(jsonText);
            SharedPreferences prefs = ctx.getApplicationContext()
                    .getSharedPreferences(MAIN_PREFS_NAME, Context.MODE_PRIVATE);
            // Preserve local device PIN lock across backup restores (PIN is never exported/imported)
            String existingPin = prefs.getString(UiPreferences.KEY_PIN_CODE, null);
            SharedPreferences.Editor ed = prefs.edit();
            ed.clear();
            if (existingPin != null && !existingPin.isEmpty()) {
                ed.putString(UiPreferences.KEY_PIN_CODE, existingPin);
            }

            for (Map.Entry<String, Object> entry : validated.entrySet()) {
                String k = entry.getKey();
                Object v = entry.getValue();
                if (v instanceof Boolean) {
                    ed.putBoolean(k, ((Boolean) v).booleanValue());
                } else if (v instanceof Integer) {
                    ed.putInt(k, ((Integer) v).intValue());
                } else if (v instanceof Long) {
                    ed.putLong(k, ((Long) v).longValue());
                } else if (v instanceof Float) {
                    ed.putFloat(k, ((Float) v).floatValue());
                } else if (v instanceof String) {
                    ed.putString(k, (String) v);
                } else if (v instanceof Set) {
                    ed.putStringSet(k, (Set<String>) v);
                }
            }
            ed.commit();

            if (customStore != null && root.has("tile_customizations")) {
                JSONObject customObj = root.optJSONObject("tile_customizations");
                if (customObj != null) {
                    customStore.importFromJson(customObj);
                }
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
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(f);
            String json = readAllUtf8(fis);
            fis = null;
            return restoreFromJson(ctx, json, customStore);
        } catch (Exception e) {
            return false;
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Exception ignored) {}
            }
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
            Toast.makeText(activity,
                    L10n.t(new UiPreferences(activity), "saf_export_missing"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    public static void openSafImportPicker(Activity activity) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            activity.startActivityForResult(intent, REQ_IMPORT_BACKUP);
        } catch (Exception e) {
            Toast.makeText(activity,
                    L10n.t(new UiPreferences(activity), "saf_import_missing"),
                    Toast.LENGTH_SHORT).show();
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
        UiPreferences prefs = new UiPreferences(activity);
        if (requestCode == REQ_EXPORT_BACKUP) {
            OutputStream os = null;
            try {
                String json = buildBackupJson(activity, customStore);
                os = activity.getContentResolver().openOutputStream(uri);
                if (os != null) {
                    os.write(json.getBytes("UTF-8"));
                    os.flush();
                    Toast.makeText(activity, L10n.t(prefs, "backup_file_saved"), Toast.LENGTH_SHORT).show();
                    return true;
                }
            } catch (Exception ignored) {
            } finally {
                if (os != null) {
                    try { os.close(); } catch (Exception ignored) {}
                }
            }
            Toast.makeText(activity, L10n.t(prefs, "backup_save_failed"), Toast.LENGTH_SHORT).show();
            return true;
        } else {
            InputStream is = null;
            try {
                is = activity.getContentResolver().openInputStream(uri);
                if (is != null) {
                    String json = readAllUtf8(is);
                    is = null;
                    if (restoreFromJson(activity, json, customStore)) {
                        Toast.makeText(activity, L10n.t(prefs, "backup_restored_ok"), Toast.LENGTH_SHORT).show();
                        if (onRestored != null) onRestored.run();
                        return true;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (is != null) {
                    try { is.close(); } catch (Exception ignored) {}
                }
            }
            Toast.makeText(activity, L10n.t(prefs, "backup_invalid"), Toast.LENGTH_SHORT).show();
            return true;
        }
    }

    private static boolean tryWriteBytes(File target, byte[] bytes) {
        FileOutputStream fos = null;
        File parent = target.getParentFile();
        File tmpFile = new File(parent, target.getName() + ".tmp");
        try {
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            fos = new FileOutputStream(tmpFile);
            fos.write(bytes);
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
        } catch (Exception ignored) {
            //noinspection ResultOfMethodCallIgnored
            tmpFile.delete();
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
        }
    }

    static String readAllUtf8(InputStream is) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        try {
            int n;
            while ((n = is.read(buf)) != -1) {
                total += n;
                if (total > MAX_BACKUP_BYTES) {
                    return null;
                }
                baos.write(buf, 0, n);
            }
        } finally {
            try { is.close(); } catch (Exception ignored) {}
        }
        return new String(baos.toByteArray(), "UTF-8");
    }
}
