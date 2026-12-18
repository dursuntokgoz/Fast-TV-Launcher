package com.dursun.atvlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight custom app folders stored inside the main launcher SharedPreferences
 * (so JSON Backup & Restore automatically preserves all user folders).
 * Uses an in-memory cache keyed by the raw JSON string to avoid repeated JSON parsing.
 */
public final class FolderManager {

    private static final String PREFS_NAME = "atv_launcher_prefs";
    private static final String KEY_FOLDERS_JSON = "ui_custom_folders_v8";

    private final SharedPreferences prefs;
    private String cachedRawJson = null;
    private Map<String, List<String>> cachedFolders = null;

    public FolderManager(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public synchronized void invalidateCache() {
        cachedRawJson = null;
        cachedFolders = null;
    }

    private synchronized Map<String, List<String>> getCachedFoldersInternal() {
        String raw = prefs.getString(KEY_FOLDERS_JSON, "");
        if (raw == null) raw = "";
        if (cachedFolders != null && raw.equals(cachedRawJson)) {
            return cachedFolders;
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        if (!raw.isEmpty()) {
            try {
                JSONObject obj = new JSONObject(raw);
                Iterator<String> it = obj.keys();
                while (it.hasNext()) {
                    String name = it.next();
                    JSONArray arr = obj.optJSONArray(name);
                    List<String> pkgs = new ArrayList<>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            String p = arr.optString(i, "");
                            if (!p.isEmpty() && !pkgs.contains(p)) {
                                pkgs.add(p);
                            }
                        }
                    }
                    out.put(name, pkgs);
                }
            } catch (Exception ignored) {}
        }
        cachedRawJson = raw;
        cachedFolders = out;
        return out;
    }

    public synchronized Map<String, List<String>> loadFolders() {
        Map<String, List<String>> src = getCachedFoldersInternal();
        Map<String, List<String>> copy = new LinkedHashMap<>(src.size());
        for (Map.Entry<String, List<String>> e : src.entrySet()) {
            copy.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        return copy;
    }

    private synchronized void saveFolders(Map<String, List<String>> map) {
        try {
            JSONObject obj = new JSONObject();
            for (Map.Entry<String, List<String>> e : map.entrySet()) {
                JSONArray arr = new JSONArray();
                for (String p : e.getValue()) {
                    arr.put(p);
                }
                obj.put(e.getKey(), arr);
            }
            String raw = obj.toString();
            prefs.edit().putString(KEY_FOLDERS_JSON, raw).apply();
            cachedRawJson = raw;
            cachedFolders = map;
        } catch (Exception ignored) {}
    }

    public synchronized List<String> getFolderNames() {
        return new ArrayList<>(getCachedFoldersInternal().keySet());
    }

    public synchronized int getFolderCount() {
        return getCachedFoldersInternal().size();
    }

    public boolean createFolder(String rawName) {
        if (rawName == null) return false;
        String name = rawName.trim();
        if (name.isEmpty()) return false;
        Map<String, List<String>> map = loadFolders();
        if (!map.containsKey(name)) {
            map.put(name, new ArrayList<String>());
            saveFolders(map);
            return true;
        }
        return false;
    }

    public void deleteFolder(String name) {
        if (name == null) return;
        Map<String, List<String>> map = loadFolders();
        if (map.remove(name) != null) {
            saveFolders(map);
        }
    }

    public boolean togglePackageInFolder(String folderName, String pkg) {
        if (folderName == null || pkg == null || pkg.isEmpty()) return false;
        Map<String, List<String>> map = loadFolders();
        List<String> list = map.get(folderName);
        if (list == null) {
            list = new ArrayList<>();
            map.put(folderName, list);
        }
        boolean added;
        if (list.contains(pkg)) {
            list.remove(pkg);
            added = false;
        } else {
            list.add(pkg);
            added = true;
        }
        saveFolders(map);
        return added;
    }

    public synchronized List<AppItem> getFolderAppItems(String folderName, Map<String, AppItem> allApps) {
        List<AppItem> items = new ArrayList<>();
        if (folderName == null || allApps == null) return items;
        List<String> pkgs = getCachedFoldersInternal().get(folderName);
        if (pkgs == null) return items;
        for (String p : pkgs) {
            AppItem a = allApps.get(p);
            if (a != null) {
                items.add(a);
            }
        }
        return items;
    }

    public void removePackageFromAllFolders(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        Map<String, List<String>> map = loadFolders();
        boolean changed = false;
        for (List<String> list : map.values()) {
            if (list.remove(pkg)) {
                changed = true;
            }
        }
        if (changed) {
            saveFolders(map);
        }
    }
}
