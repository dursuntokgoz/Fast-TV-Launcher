package com.dursun.atvlauncher;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class AppRepository {
    private static final String PREFS_NAME = "atv_launcher_prefs";
    private static final String KEY_FAVORITES = "favorites_order";
    private static final String KEY_HIDDEN = "hidden_packages";
    private static final String KEY_COLUMNS = "grid_columns_v5";
    private static final String KEY_THEME = "bg_theme_v5";
    private static final String KEY_FIRST_RUN = "first_run_seeded_v5";
    private static final String KEY_WIDGET_OTT = "widget_ott_channels_v5";
    private static final String KEY_OTT_ORDER = "ott_channels_order";
    private static final String KEY_OTT_SEEDED = "ott_seeded";
    private static final String KEY_WIDGET_SYSINFO = "widget_sys_info";
    private static final String KEY_APPWIDGET_ID = "bound_appwidget_id";
    private static final String KEY_ALL_APPS_ORDER = "all_apps_custom_order";

    private static final String[] DEFAULT_FAVORITES = {
            "com.google.android.youtube.tv",
            "com.netflix.ninja",
            "com.amazon.amazonvideo.livingroom",
            "com.disney.disneyplus",
            "com.spotify.tv.android",
            "org.smarttube.stable",
            "com.livetuner",
            "com.lagradost.cloudstream3",
            "com.bp.box",
            "com.tabii.tv"
    };

    private static final String[] DEFAULT_OTT_PACKAGES = {
            "com.livetuner",
            "org.droidtv.playtv",
            "com.mediatek.wwtv.tvcenter",
            "com.bp.box",
            "com.lagradost.cloudstream3",
            "org.smarttube.stable",
            "com.google.android.youtube.tv",
            "com.netflix.ninja",
            "com.amazon.amazonvideo.livingroom",
            "com.disney.disneyplus",
            "com.tvplus.app",
            "com.tabii.tv",
            "com.wbd.stream",
            "com.spotify.tv.android",
            "com.plexapp.android"
    };

    private final Context context;
    private final PackageManager pm;
    private final SharedPreferences prefs;

    public static boolean isMediaOrTvPackage(String pkg) {
        if (pkg == null) return false;
        for (String ott : DEFAULT_OTT_PACKAGES) {
            if (ott.equals(pkg)) return true;
        }
        String p = pkg.toLowerCase(Locale.US);
        return p.contains("tv") || p.contains("video") || p.contains("stream")
                || p.contains("music") || p.contains("spotify") || p.contains("netflix")
                || p.contains("disney") || p.contains("youtube") || p.contains("smarttube")
                || p.contains("plex") || p.contains("kodi") || p.contains("player")
                || p.contains("iptv") || p.contains("tabii") || p.contains("cinema");
    }

    public AppRepository(Context context) {
        this.context = context.getApplicationContext();
        this.pm = this.context.getPackageManager();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getColumns() {
        return prefs.getInt(KEY_COLUMNS, 5);
    }

    public void setColumns(int cols) {
        prefs.edit().putInt(KEY_COLUMNS, Math.max(4, Math.min(7, cols))).apply();
    }

    public int getThemeIndex() {
        return prefs.getInt(KEY_THEME, 0);
    }

    public void setThemeIndex(int index) {
        prefs.edit().putInt(KEY_THEME, index).apply();
    }

    // Defaults to false so Home Screen stays clean & spacious like the reference design;
    // toggleable anytime in Settings -> Widget Yönetimi.
    public boolean isOttWidgetEnabled() {
        return prefs.getBoolean(KEY_WIDGET_OTT, false);
    }

    public void setOttWidgetEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_WIDGET_OTT, enabled).apply();
    }

    public boolean isSysInfoWidgetEnabled() {
        return prefs.getBoolean(KEY_WIDGET_SYSINFO, false);
    }

    public void setSysInfoWidgetEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_WIDGET_SYSINFO, enabled).apply();
    }

    public int getSavedAppWidgetId() {
        return prefs.getInt(KEY_APPWIDGET_ID, -1);
    }

    public void setSavedAppWidgetId(int id) {
        prefs.edit().putInt(KEY_APPWIDGET_ID, id).apply();
    }

    private List<String> parseCsv(String key) {
        String raw = prefs.getString(key, "");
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

    private void saveCsv(String key, List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i));
        }
        prefs.edit().putString(key, sb.toString()).apply();
    }

    public List<String> getFavoriteOrder() {
        return parseCsv(KEY_FAVORITES);
    }

    public List<String> getOttChannelOrder() {
        return parseCsv(KEY_OTT_ORDER);
    }

    public Set<String> getHiddenPackages() {
        return new HashSet<>(prefs.getStringSet(KEY_HIDDEN, Collections.<String>emptySet()));
    }

    public boolean isHidden(String pkg) {
        return pkg != null && getHiddenPackages().contains(pkg);
    }

    public int getHiddenCount(Map<String, AppItem> allMap) {
        if (allMap == null) return getHiddenPackages().size();
        int count = 0;
        for (String pkg : getHiddenPackages()) {
            if (allMap.containsKey(pkg)) count++;
        }
        return count;
    }

    public void hidePackage(String pkg) {
        if (pkg == null) return;
        Set<String> hidden = getHiddenPackages();
        hidden.add(pkg);
        prefs.edit().putStringSet(KEY_HIDDEN, hidden).apply();
        List<String> favs = getFavoriteOrder();
        if (favs.remove(pkg)) {
            saveCsv(KEY_FAVORITES, favs);
        }
    }

    public void unhidePackage(String pkg) {
        if (pkg == null) return;
        Set<String> hidden = getHiddenPackages();
        hidden.remove(pkg);
        prefs.edit().putStringSet(KEY_HIDDEN, hidden).apply();
    }

    public void toggleFavorite(String pkg) {
        List<String> favs = getFavoriteOrder();
        if (favs.contains(pkg)) {
            favs.remove(pkg);
        } else {
            favs.add(pkg);
        }
        saveCsv(KEY_FAVORITES, favs);
    }

    public boolean moveFavorite(String pkg, int delta) {
        List<String> favs = getFavoriteOrder();
        int idx = favs.indexOf(pkg);
        if (idx < 0) return false;
        int target = idx + delta;
        if (target < 0 || target >= favs.size()) return false;
        Collections.swap(favs, idx, target);
        saveCsv(KEY_FAVORITES, favs);
        return true;
    }

    public boolean toggleOttChannel(String pkg) {
        List<String> ott = getOttChannelOrder();
        boolean added;
        if (ott.contains(pkg)) {
            ott.remove(pkg);
            added = false;
        } else {
            ott.add(pkg);
            added = true;
        }
        saveCsv(KEY_OTT_ORDER, ott);
        return added;
    }

    public boolean moveOttChannel(String pkg, int delta) {
        List<String> ott = getOttChannelOrder();
        int idx = ott.indexOf(pkg);
        if (idx < 0) return false;
        int target = idx + delta;
        if (target < 0 || target >= ott.size()) return false;
        Collections.swap(ott, idx, target);
        saveCsv(KEY_OTT_ORDER, ott);
        return true;
    }

    public List<AppItem> getOrderedVisibleApps(Map<String, AppItem> allMap) {
        Set<String> hidden = getHiddenPackages();
        List<String> savedOrder = parseCsv(KEY_ALL_APPS_ORDER);

        List<String> reconciled = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String pkg : savedOrder) {
            if (!hidden.contains(pkg) && allMap.containsKey(pkg) && seen.add(pkg)) {
                reconciled.add(pkg);
            }
        }

        List<AppItem> remaining = new ArrayList<>();
        for (AppItem item : allMap.values()) {
            if (!hidden.contains(item.packageName) && !seen.contains(item.packageName)) {
                remaining.add(item);
            }
        }
        Collections.sort(remaining, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        for (AppItem item : remaining) {
            reconciled.add(item.packageName);
        }

        if (!reconciled.equals(savedOrder)) {
            saveCsv(KEY_ALL_APPS_ORDER, reconciled);
        }

        List<AppItem> result = new ArrayList<>(reconciled.size());
        for (String pkg : reconciled) {
            AppItem item = allMap.get(pkg);
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    /**
     * Returns All Apps list for Stage 2 drawer. When includeHidden is true (enabled via
     * Launcher Settings -> "Gizli Uygulamaları Göster"), hidden apps are included cleanly
     * at the top of the drawer (or clearly badged) so users can immediately find and long-press
     * them to unhide.
     */
    public List<AppItem> getOrderedAppsForDrawer(Map<String, AppItem> allMap, boolean includeHidden) {
        List<AppItem> visible = getOrderedVisibleApps(allMap);
        if (!includeHidden) {
            return visible;
        }
        List<AppItem> hiddenItems = getHiddenAppItems(allMap);
        if (hiddenItems.isEmpty()) {
            return visible;
        }
        List<AppItem> combined = new ArrayList<>(hiddenItems.size() + visible.size());
        // Put hidden apps first so toggling "Gizli Uygulamaları Göster" surfaces them immediately!
        combined.addAll(hiddenItems);
        combined.addAll(visible);
        return combined;
    }

    public boolean moveAppInDrawer(String pkg, int delta, Map<String, AppItem> allMap) {
        if (isHidden(pkg)) return false;
        List<AppItem> current = getOrderedVisibleApps(allMap);
        List<String> order = new ArrayList<>(current.size());
        for (AppItem item : current) {
            order.add(item.packageName);
        }
        int idx = order.indexOf(pkg);
        if (idx < 0) return false;
        int target = idx + delta;
        if (target < 0 || target >= order.size()) return false;
        Collections.swap(order, idx, target);
        saveCsv(KEY_ALL_APPS_ORDER, order);
        return true;
    }

    public void resetDrawerOrder() {
        prefs.edit().remove(KEY_ALL_APPS_ORDER).apply();
    }

    public void clearHidden() {
        prefs.edit().putStringSet(KEY_HIDDEN, Collections.<String>emptySet()).apply();
    }

    public Map<String, AppItem> loadAllAppsMap() {
        return loadAllAppsMap(null);
    }

    public Map<String, AppItem> loadAllAppsMap(TileCustomizationStore customStore) {
        Map<String, ResolveInfo> leanbackMap = new LinkedHashMap<>();
        Map<String, ResolveInfo> standardMap = new LinkedHashMap<>();

        Intent leanbackIntent = new Intent(Intent.ACTION_MAIN);
        leanbackIntent.addCategory("android.intent.category.LEANBACK_LAUNCHER");
        for (ResolveInfo ri : pm.queryIntentActivities(leanbackIntent, 0)) {
            if (ri.activityInfo != null) {
                leanbackMap.put(ri.activityInfo.packageName, ri);
            }
        }

        Intent mainIntent = new Intent(Intent.ACTION_MAIN);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(mainIntent, 0)) {
            if (ri.activityInfo != null) {
                standardMap.put(ri.activityInfo.packageName, ri);
            }
        }

        Set<String> allPackages = new HashSet<>();
        allPackages.addAll(leanbackMap.keySet());
        allPackages.addAll(standardMap.keySet());
        allPackages.remove(context.getPackageName());

        Map<String, AppItem> result = new HashMap<>();
        for (String pkg : allPackages) {
            boolean isLeanback = leanbackMap.containsKey(pkg);
            ResolveInfo ri = isLeanback ? leanbackMap.get(pkg) : standardMap.get(pkg);
            if (ri == null || ri.activityInfo == null) continue;

            CharSequence labelCs = ri.loadLabel(pm);
            String label = labelCs != null ? labelCs.toString() : pkg;

            Intent launch = null;
            if (isLeanback) {
                launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            }
            if (launch == null) {
                launch = pm.getLaunchIntentForPackage(pkg);
            }
            if (launch == null) {
                launch = new Intent(Intent.ACTION_MAIN);
                launch.setClassName(pkg, ri.activityInfo.name);
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            Drawable banner = AsyncAppLoader.getCachedDrawable("b:" + pkg);
            if (banner == null) {
                banner = loadRectangularBanner(pm, pkg, ri,
                        leanbackMap.get(pkg), standardMap.get(pkg));
                if (banner != null) {
                    AsyncAppLoader.putCachedDrawable("b:" + pkg, banner);
                }
            }

            Drawable icon = AsyncAppLoader.getCachedDrawable("i:" + pkg);
            if (icon == null) {
                try {
                    icon = ri.loadIcon(pm);
                    if (icon != null) {
                        AsyncAppLoader.putCachedDrawable("i:" + pkg, icon);
                    }
                } catch (Exception ignored) {}
            }

            String customLabel = (customStore != null) ? customStore.getCustomLabel(pkg) : null;
            Drawable customBanner = (customStore != null) ? customStore.loadCustomBanner(context, pkg) : null;
            int customColorPreset = (customStore != null) ? customStore.getCustomColorPreset(pkg) : -1;
            int category = CategoryManager.detectCategory(pm, pkg);

            result.put(pkg, new AppItem(
                    pkg,
                    label,
                    launch,
                    banner,
                    icon,
                    isLeanback,
                    false,
                    customLabel != null ? customLabel : label,
                    customBanner,
                    customColorPreset,
                    category
            ));
        }

        // Seed up to 10 favorites on fresh install without overwriting an existing v4.0 user's favorites
        if (!prefs.getBoolean(KEY_FIRST_RUN, false)) {
            boolean hasPriorFavorites = prefs.getBoolean("first_run_seeded", false)
                    || prefs.contains(KEY_FAVORITES);
            if (!hasPriorFavorites) {
                List<String> initialFavs = new ArrayList<>();
                for (String def : DEFAULT_FAVORITES) {
                    if (result.containsKey(def)) {
                        initialFavs.add(def);
                    }
                }
                if (initialFavs.isEmpty()) {
                    List<AppItem> sorted = getVisibleApps(result);
                    for (int i = 0; i < Math.min(10, sorted.size()); i++) {
                        initialFavs.add(sorted.get(i).packageName);
                    }
                }
                saveCsv(KEY_FAVORITES, initialFavs);
            }
            prefs.edit().putBoolean(KEY_FIRST_RUN, true).apply();
        }

        // Seed OTT channels on first run
        if (!prefs.getBoolean(KEY_OTT_SEEDED, false)) {
            List<String> initialOtt = new ArrayList<>();
            for (String def : DEFAULT_OTT_PACKAGES) {
                if (result.containsKey(def)) {
                    initialOtt.add(def);
                }
            }
            if (initialOtt.isEmpty()) {
                List<AppItem> sorted = getVisibleApps(result);
                for (int i = 0; i < Math.min(8, sorted.size()); i++) {
                    initialOtt.add(sorted.get(i).packageName);
                }
            }
            saveCsv(KEY_OTT_ORDER, initialOtt);
            prefs.edit().putBoolean(KEY_OTT_SEEDED, true).apply();
        }

        Set<String> favSet = new HashSet<>(getFavoriteOrder());
        for (AppItem item : result.values()) {
            item.isFavorite = favSet.contains(item.packageName);
        }

        return result;
    }

    private static Drawable loadRectangularBanner(
            PackageManager pm,
            String pkg,
            ResolveInfo primary,
            ResolveInfo leanbackRi,
            ResolveInfo standardRi) {
        Drawable d = tryLoadBanner(pm, primary);
        if (d != null) return d;
        if (leanbackRi != null && leanbackRi != primary) {
            d = tryLoadBanner(pm, leanbackRi);
            if (d != null) return d;
        }
        if (standardRi != null && standardRi != primary) {
            d = tryLoadBanner(pm, standardRi);
            if (d != null) return d;
        }
        try {
            d = pm.getApplicationBanner(pkg);
            if (d != null) return d;
        } catch (Exception ignored) {}

        Drawable logo = tryLoadWideLogo(pm, primary);
        if (logo != null) return logo;
        try {
            Drawable appLogo = pm.getApplicationLogo(pkg);
            if (isLandscapeDrawable(appLogo)) return appLogo;
        } catch (Exception ignored) {}

        return null;
    }

    private static Drawable tryLoadBanner(PackageManager pm, ResolveInfo ri) {
        if (ri == null || ri.activityInfo == null) return null;
        try {
            return ri.activityInfo.loadBanner(pm);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Drawable tryLoadWideLogo(PackageManager pm, ResolveInfo ri) {
        if (ri == null || ri.activityInfo == null) return null;
        try {
            Drawable logo = ri.activityInfo.loadLogo(pm);
            return isLandscapeDrawable(logo) ? logo : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean isLandscapeDrawable(Drawable d) {
        if (d == null) return false;
        int w = d.getIntrinsicWidth();
        int h = d.getIntrinsicHeight();
        return w > 0 && h > 0 && ((float) w / (float) h) >= 1.25f;
    }

    public List<AppItem> getFavorites(Map<String, AppItem> allMap) {
        Set<String> hidden = getHiddenPackages();
        List<AppItem> favs = new ArrayList<>();
        for (String pkg : getFavoriteOrder()) {
            if (!hidden.contains(pkg) && allMap.containsKey(pkg)) {
                favs.add(allMap.get(pkg));
            }
        }
        return favs;
    }

    public List<AppItem> getOttChannelApps(Map<String, AppItem> allMap) {
        Set<String> hidden = getHiddenPackages();
        List<AppItem> ott = new ArrayList<>();
        for (String pkg : getOttChannelOrder()) {
            if (!hidden.contains(pkg) && allMap.containsKey(pkg)) {
                ott.add(allMap.get(pkg));
            }
        }
        return ott;
    }

    public List<AppItem> getVisibleApps(Map<String, AppItem> allMap) {
        Set<String> hidden = getHiddenPackages();
        List<AppItem> list = new ArrayList<>();
        for (AppItem item : allMap.values()) {
            if (!hidden.contains(item.packageName)) {
                list.add(item);
            }
        }
        Collections.sort(list, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return list;
    }

    public List<AppItem> getHiddenAppItems(Map<String, AppItem> allMap) {
        Set<String> hidden = getHiddenPackages();
        List<AppItem> list = new ArrayList<>();
        for (String pkg : hidden) {
            if (allMap.containsKey(pkg)) {
                list.add(allMap.get(pkg));
            }
        }
        Collections.sort(list, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return list;
    }
}
