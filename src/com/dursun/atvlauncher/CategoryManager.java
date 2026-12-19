package com.dursun.atvlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Smart app categorization (API 26+ ApplicationInfo.category + package heuristics)
 * and customizable Home screen sections (primary header title & optional 2nd custom row).
 */
public final class CategoryManager {

    public static final int CAT_ALL = 0;
    public static final int CAT_FAVORITES = 1;
    public static final int CAT_MEDIA = 2;
    public static final int CAT_GAMES = 3;
    public static final int CAT_TOOLS = 4;

    public static final int PRIMARY_TITLE_FAVORITES = 0; // "Favoriler" (default)
    public static final int PRIMARY_TITLE_APPS = 1;      // "Uygulamalar"
    public static final int PRIMARY_TITLE_HIDDEN = 2;    // Hidden

    public static final int SECOND_SECTION_OFF = 0;      // Off (default)
    public static final int SECOND_SECTION_GAMES = 1;    // Oyunlar
    public static final int SECOND_SECTION_MEDIA = 2;    // Medya & TV
    public static final int SECOND_SECTION_CUSTOM = 3;   // Özel Grup

    private static final String PREFS_NAME = "atv_launcher_prefs";
    private static final String KEY_PRIMARY_TITLE = "ui_primary_section_title_v6";
    private static final String KEY_SECOND_SECTION = "ui_second_section_mode_v6";
    private static final String KEY_CUSTOM_GROUP_PKGS = "ui_second_section_custom_pkgs_v6";

    private final SharedPreferences prefs;
    private final UiPreferences uiPrefs;

    public CategoryManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.uiPrefs = new UiPreferences(context);
    }

    public int getPrimaryTitleMode() {
        return prefs.getInt(KEY_PRIMARY_TITLE, PRIMARY_TITLE_FAVORITES);
    }

    public void setPrimaryTitleMode(int mode) {
        prefs.edit().putInt(KEY_PRIMARY_TITLE, Math.max(0, Math.min(2, mode))).apply();
    }

    public String getPrimaryTitleText() {
        switch (getPrimaryTitleMode()) {
            case PRIMARY_TITLE_APPS: return L10n.t(uiPrefs, "apps");
            case PRIMARY_TITLE_HIDDEN: return null;
            case PRIMARY_TITLE_FAVORITES:
            default: return L10n.t(uiPrefs, "favorites");
        }
    }

    public String getPrimaryTitleModeName() {
        switch (getPrimaryTitleMode()) {
            case PRIMARY_TITLE_APPS: return L10n.t(uiPrefs, "apps");
            case PRIMARY_TITLE_HIDDEN: return L10n.t(uiPrefs, "hide_title");
            case PRIMARY_TITLE_FAVORITES:
            default: return L10n.t(uiPrefs, "favorites");
        }
    }

    public int getSecondSectionMode() {
        return prefs.getInt(KEY_SECOND_SECTION, SECOND_SECTION_OFF);
    }

    public void setSecondSectionMode(int mode) {
        prefs.edit().putInt(KEY_SECOND_SECTION, Math.max(0, Math.min(3, mode))).apply();
    }

    public String getSecondSectionModeName() {
        switch (getSecondSectionMode()) {
            case SECOND_SECTION_GAMES: return L10n.t(uiPrefs, "filter_games");
            case SECOND_SECTION_MEDIA: return L10n.t(uiPrefs, "filter_media");
            case SECOND_SECTION_CUSTOM: return L10n.t(uiPrefs, "custom_group");
            case SECOND_SECTION_OFF:
            default: return L10n.t(uiPrefs, "off");
        }
    }

    public String getSecondSectionHeaderTitle() {
        switch (getSecondSectionMode()) {
            case SECOND_SECTION_GAMES: return L10n.t(uiPrefs, "filter_games");
            case SECOND_SECTION_MEDIA: return L10n.t(uiPrefs, "filter_media");
            case SECOND_SECTION_CUSTOM: return L10n.t(uiPrefs, "custom_group");
            default: return null;
        }
    }

    public List<String> getCustomGroupPackages() {
        String raw = prefs.getString(KEY_CUSTOM_GROUP_PKGS, "");
        List<String> list = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            for (String s : raw.split(",")) {
                if (!s.trim().isEmpty()) {
                    list.add(s.trim());
                }
            }
        }
        return list;
    }

    public boolean toggleCustomGroupPackage(String pkg) {
        if (pkg == null) return false;
        List<String> list = getCustomGroupPackages();
        boolean added;
        if (list.contains(pkg)) {
            list.remove(pkg);
            added = false;
        } else {
            list.add(pkg);
            added = true;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i));
        }
        prefs.edit().putString(KEY_CUSTOM_GROUP_PKGS, sb.toString()).apply();
        return added;
    }

    public void removePackageFromCustomGroup(String pkg) {
        if (pkg == null) return;
        List<String> list = getCustomGroupPackages();
        if (list.remove(pkg)) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(list.get(i));
            }
            prefs.edit().putString(KEY_CUSTOM_GROUP_PKGS, sb.toString()).apply();
        }
    }

    public List<AppItem> getSecondSectionApps(Map<String, AppItem> allMap, Set<String> hiddenPkgs) {
        int mode = getSecondSectionMode();
        if (mode == SECOND_SECTION_OFF || allMap == null) {
            return Collections.emptyList();
        }
        Set<String> hidden = (hiddenPkgs != null) ? hiddenPkgs : Collections.<String>emptySet();
        List<AppItem> out = new ArrayList<>();

        if (mode == SECOND_SECTION_CUSTOM) {
            for (String pkg : getCustomGroupPackages()) {
                if (!hidden.contains(pkg) && allMap.containsKey(pkg)) {
                    out.add(allMap.get(pkg));
                }
            }
            return out;
        }

        int wantedCat = (mode == SECOND_SECTION_GAMES) ? CAT_GAMES : CAT_MEDIA;
        for (AppItem item : allMap.values()) {
            if (!hidden.contains(item.packageName) && item.category == wantedCat) {
                out.add(item);
            }
        }
        Collections.sort(out, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
            }
        });
        return out;
    }

    @SuppressWarnings("deprecation")
    public static int detectCategory(PackageManager pm, String pkg) {
        if (pkg == null) return CAT_TOOLS;
        if (AppRepository.isMediaOrTvPackage(pkg)) {
            return CAT_MEDIA;
        }
        String p = pkg.toLowerCase(Locale.US);
        if (p.contains("game") || p.contains("retroarch") || p.contains("minecraft")
                || p.contains("roblox") || p.contains("geforce") || p.contains("moonlight")
                || p.contains("steam") || p.contains("emulat") || p.contains("ppsspp")
                || p.contains("dolphin") || p.contains("xbox")) {
            return CAT_GAMES;
        }
        if (pm != null) {
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                if (ai != null) {
                    if ((ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0) {
                        return CAT_GAMES;
                    }
                    int cat = ai.category;
                    if (cat == ApplicationInfo.CATEGORY_GAME) {
                        return CAT_GAMES;
                    }
                    if (cat == ApplicationInfo.CATEGORY_VIDEO
                            || cat == ApplicationInfo.CATEGORY_AUDIO
                            || cat == ApplicationInfo.CATEGORY_IMAGE) {
                        return CAT_MEDIA;
                    }
                }
            } catch (Exception ignored) {}
        }
        return CAT_TOOLS;
    }
}
