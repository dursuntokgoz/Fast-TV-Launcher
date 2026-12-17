package com.dursun.atvlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Multi-Profile manager supporting Standard Profile and Kids Mode (Çocuk Modu).
 * Stored inside the main launcher SharedPreferences so JSON Backup/Restore preserves it.
 */
public final class ProfileManager {

    private static final String PREFS_NAME = "atv_launcher_prefs";
    private static final String KEY_KIDS_MODE = "ui_kids_mode_enabled_v9";
    private static final String KEY_KIDS_PACKAGES = "ui_kids_allowed_pkgs_v9";

    private final SharedPreferences prefs;

    public ProfileManager(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isKidsMode() {
        return prefs.getBoolean(KEY_KIDS_MODE, false);
    }

    public void setKidsMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_KIDS_MODE, enabled).apply();
    }

    public Set<String> getAllowedKidsPackages() {
        Set<String> raw = prefs.getStringSet(KEY_KIDS_PACKAGES, null);
        return raw != null ? new HashSet<>(raw) : new HashSet<String>();
    }

    public boolean toggleKidsPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        Set<String> set = getAllowedKidsPackages();
        boolean added;
        if (set.contains(pkg)) {
            set.remove(pkg);
            added = false;
        } else {
            set.add(pkg);
            added = true;
        }
        prefs.edit().putStringSet(KEY_KIDS_PACKAGES, set).apply();
        return added;
    }

    public void removePackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        Set<String> set = getAllowedKidsPackages();
        if (set.remove(pkg)) {
            prefs.edit().putStringSet(KEY_KIDS_PACKAGES, set).apply();
        }
    }

    public void ensureDefaultKidsSeed(List<AppItem> fallbackApps) {
        Set<String> set = getAllowedKidsPackages();
        if (!set.isEmpty() || fallbackApps == null || fallbackApps.isEmpty()) return;
        int limit = Math.min(6, fallbackApps.size());
        for (int i = 0; i < limit; i++) {
            set.add(fallbackApps.get(i).packageName);
        }
        prefs.edit().putStringSet(KEY_KIDS_PACKAGES, set).apply();
    }

    public List<AppItem> filterForCurrentProfile(List<AppItem> source) {
        if (!isKidsMode() || source == null) return source;
        Set<String> allowed = getAllowedKidsPackages();
        if (allowed.isEmpty()) return source;
        List<AppItem> out = new ArrayList<>();
        for (AppItem a : source) {
            if (allowed.contains(a.packageName)) {
                out.add(a);
            }
        }
        return out;
    }

    public String getStatusLabel(UiPreferences uiPrefs, Map<String, AppItem> allApps) {
        if (!isKidsMode()) return L10n.t(uiPrefs, "off");
        int count = 0;
        if (allApps != null) {
            Set<String> allowed = getAllowedKidsPackages();
            for (String p : allowed) {
                if (allApps.containsKey(p)) count++;
            }
        }
        return L10n.t(uiPrefs, "on") + (count > 0 ? (" (" + count + ")") : "");
    }
}
