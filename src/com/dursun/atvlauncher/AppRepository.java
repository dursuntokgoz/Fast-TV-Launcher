package com.dursun.atvlauncher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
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
    public static final String VIRTUAL_IPTV_PKG = "com.dursun.atvlauncher.virtual.iptv";

    private static final String PREFS_NAME = "atv_launcher_prefs";
    private static final String KEY_FAVORITES = "favorites_order";
    private static final String KEY_HIDDEN = "hidden_packages";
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

    public int getThemeIndex() {
        return prefs.getInt(KEY_THEME, 2);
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
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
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

    public void removePackageReferences(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        List<String> favs = getFavoriteOrder();
        if (favs.remove(pkg)) {
            saveCsv(KEY_FAVORITES, favs);
        }
        List<String> ott = getOttChannelOrder();
        if (ott.remove(pkg)) {
            saveCsv(KEY_OTT_ORDER, ott);
        }
        List<String> allOrder = parseCsv(KEY_ALL_APPS_ORDER);
        if (allOrder.remove(pkg)) {
            saveCsv(KEY_ALL_APPS_ORDER, allOrder);
        }
        Set<String> hidden = getHiddenPackages();
        if (hidden.remove(pkg)) {
            prefs.edit().putStringSet(KEY_HIDDEN, hidden).apply();
        }
    }

    public Map<String, AppItem> loadAllAppsMap() {
        return loadAllAppsMap(null);
    }

    public Map<String, AppItem> loadAllAppsMap(TileCustomizationStore customStore) {
        UiPreferences uiPrefs = new UiPreferences(context);
        boolean showOemUtilities = uiPrefs.isShowOemUtilities();

        Map<String, List<ResolveInfo>> leanbackMap = new LinkedHashMap<>();
        Map<String, List<ResolveInfo>> standardMap = new LinkedHashMap<>();

        Intent leanbackIntent = new Intent(Intent.ACTION_MAIN);
        leanbackIntent.addCategory("android.intent.category.LEANBACK_LAUNCHER");
        List<ResolveInfo> lbResults = null;
        try {
            lbResults = pm.queryIntentActivities(leanbackIntent, 0);
        } catch (Exception ignored) {}
        if (lbResults != null) {
            for (ResolveInfo ri : lbResults) {
                if (ri != null && ri.activityInfo != null && ri.activityInfo.packageName != null) {
                    addResolveInfo(leanbackMap, ri.activityInfo.packageName, ri);
                }
            }
        }

        Intent mainIntent = new Intent(Intent.ACTION_MAIN);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> stdResults = null;
        try {
            stdResults = pm.queryIntentActivities(mainIntent, 0);
        } catch (Exception ignored) {}
        if (stdResults != null) {
            for (ResolveInfo ri : stdResults) {
                if (ri != null && ri.activityInfo != null && ri.activityInfo.packageName != null) {
                    addResolveInfo(standardMap, ri.activityInfo.packageName, ri);
                }
            }
        }

        Set<String> allPackages = new HashSet<>();
        allPackages.addAll(leanbackMap.keySet());
        allPackages.addAll(standardMap.keySet());
        allPackages.remove(context.getPackageName());

        Drawable defaultActivityIcon = null;
        try {
            defaultActivityIcon = pm.getDefaultActivityIcon();
        } catch (Exception ignored) {}

        Map<String, AppItem> result = new HashMap<>();
        for (String pkg : allPackages) {
            List<ResolveInfo> lbList = leanbackMap.get(pkg);
            List<ResolveInfo> stdList = standardMap.get(pkg);
            boolean isLeanback = (lbList != null && !lbList.isEmpty());

            Intent lbLaunch = null;
            if (isLeanback) {
                try { lbLaunch = pm.getLeanbackLaunchIntentForPackage(pkg); } catch (Exception ignored) {}
            }
            Intent stdLaunch = null;
            try { stdLaunch = pm.getLaunchIntentForPackage(pkg); } catch (Exception ignored) {}

            ResolveInfo leanbackRi = selectPrimaryResolveInfo(lbList, lbLaunch);
            ResolveInfo standardRi = selectPrimaryResolveInfo(stdList, stdLaunch);
            ResolveInfo ri = (leanbackRi != null) ? leanbackRi : standardRi;
            if (ri == null || ri.activityInfo == null) continue;
            if (OemAppFilter.shouldFilter(pkg, ri, isLeanback, showOemUtilities)) continue;

            ApplicationInfo appInfo = ri.activityInfo.applicationInfo;
            boolean isSystemApp = (appInfo != null) && ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0);

            String rawLabel = resolveBestLabel(pm, pkg, ri, leanbackRi, standardRi);
            String label = LabelNormalizer.normalize(rawLabel, pkg, isSystemApp, uiPrefs);

            Intent launch = (lbLaunch != null) ? lbLaunch : stdLaunch;
            if (launch == null) {
                if (ri.activityInfo.name == null || ri.activityInfo.name.isEmpty()) continue;
                launch = new Intent(Intent.ACTION_MAIN);
                launch.setClassName(pkg, ri.activityInfo.name);
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            Drawable banner = AsyncAppLoader.getCachedDrawable("b:" + pkg);
            if (banner == null) {
                banner = loadRectangularBanner(pm, pkg, ri, leanbackRi, standardRi);
                if (banner != null) {
                    AsyncAppLoader.putCachedDrawable("b:" + pkg, banner);
                }
            }

            Drawable icon = AsyncAppLoader.getCachedDrawable("i:" + pkg);
            if (icon == null) {
                icon = resolveBestIcon(pm, pkg, ri, leanbackRi, standardRi, defaultActivityIcon);
                if (icon != null) {
                    AsyncAppLoader.putCachedDrawable("i:" + pkg, icon);
                }
            }

            int iconResId = 0;
            try {
                iconResId = ri.activityInfo.getIconResource();
            } catch (Exception ignored) {}

            boolean genericOrBroken = (banner == null)
                    && IconQualityInspector.isGenericOrBrokenIconCached(
                            pkg, iconResId, pm, icon, defaultActivityIcon);
            IconQualityInspector.SemanticOverride semantic =
                    IconQualityInspector.resolveSemanticSystemOverride(
                            context, pkg, appInfo, genericOrBroken);

            String semanticTag = "none";
            if (semantic != null) {
                semanticTag = semantic.tag;
                // Keep raw icon in DRAWABLE_CACHE ("i:" + pkg) untouched so subsequent
                // reloads never lose semantic override tags or curated styles!
                icon = semantic.icon;
                if (semantic.clearBanner) {
                    banner = null;
                    AsyncAppLoader.removeCachedBanner(pkg);
                }
            }

            String iconFingerprint = iconResId + ":" + semanticTag + ":v" + ColorExtractor.STYLE_SCHEMA_VERSION;
            if (semantic != null && semantic.style != null) {
                ColorExtractor.putCachedStyle(pkg, semantic.style, iconFingerprint);
            } else {
                ColorExtractor.invalidateIfFingerprintChanged(pkg, iconFingerprint);
            }

            String customLabel = (customStore != null) ? customStore.getCustomLabel(pkg) : null;
            Drawable customBanner = (customStore != null) ? customStore.loadCustomBanner(context, pkg) : null;
            int customColorPreset = (customStore != null) ? customStore.getCustomColorPreset(pkg) : -1;
            int category = CategoryManager.detectCategory(pm, pkg);

            AppItem item = new AppItem(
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
            );
            item.iconFingerprint = iconFingerprint;
            result.put(pkg, item);
        }

        // Virtual "IPTV Channels" app tile: appears automatically in All Apps (and can be pinned
        // to Favorites / customized / searched) whenever at least 1 IPTV channel is loaded.
        IptvRepository iptvRepo = IptvRepository.getInstance(context);
        if (iptvRepo != null && iptvRepo.getChannelCount() > 0) {
            String vPkg = VIRTUAL_IPTV_PKG;
            String defaultLabel = L10n.t(uiPrefs, "iptv_virtual_app_name");
            String customLabel = (customStore != null) ? customStore.getCustomLabel(vPkg) : null;
            Drawable customBanner = (customStore != null) ? customStore.loadCustomBanner(context, vPkg) : null;
            int customColorPreset = (customStore != null) ? customStore.getCustomColorPreset(vPkg) : -1;

            Drawable tvIcon = null;
            try {
                Drawable raw = context.getResources().getDrawable(R.drawable.ic_live_tv, context.getTheme());
                if (raw != null) {
                    tvIcon = raw.mutate();
                    tvIcon.setTint(0xFFFFFFFF);
                }
            } catch (Exception ignored) {}

            String vFp = "0:sem:virtual_iptv:v" + ColorExtractor.STYLE_SCHEMA_VERSION;
            ColorExtractor.putCachedStyle(
                    vPkg,
                    new ColorExtractor.TileColorStyle(0xFF0E7490, 0xFF0C4A6E, 0xFF38BDF8, false, false),
                    vFp);

            Intent iptvLaunch = new Intent(context, IptvPlayerActivity.class);
            iptvLaunch.putExtra(IptvPlayerActivity.EXTRA_OPEN_CHANNEL_LIST, true);

            AppItem virtualIptv = new AppItem(
                    vPkg,
                    defaultLabel,
                    iptvLaunch,
                    null,
                    tvIcon,
                    true,
                    false,
                    customLabel != null ? customLabel : defaultLabel,
                    customBanner,
                    customColorPreset,
                    CategoryManager.CAT_MEDIA
            );
            virtualIptv.iconFingerprint = vFp;
            result.put(vPkg, virtualIptv);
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

    private static void addResolveInfo(Map<String, List<ResolveInfo>> map, String pkg, ResolveInfo ri) {
        List<ResolveInfo> list = map.get(pkg);
        if (list == null) {
            list = new ArrayList<>(2);
            map.put(pkg, list);
        }
        list.add(ri);
    }

    private static ResolveInfo selectPrimaryResolveInfo(List<ResolveInfo> list, Intent preferredLaunch) {
        if (list == null || list.isEmpty()) return null;
        if (list.size() == 1) return list.get(0);

        if (preferredLaunch != null) {
            ComponentName comp = preferredLaunch.getComponent();
            if (comp != null && comp.getClassName() != null) {
                String targetClass = comp.getClassName();
                for (ResolveInfo ri : list) {
                    if (ri != null && ri.activityInfo != null && targetClass.equals(ri.activityInfo.name)) {
                        return ri;
                    }
                }
            }
        }

        ResolveInfo best = list.get(0);
        int bestScore = Integer.MIN_VALUE;
        for (ResolveInfo ri : list) {
            if (ri == null || ri.activityInfo == null) continue;
            int score = 0;
            if (ri.activityInfo.banner != 0) score += 4;
            if (ri.activityInfo.labelRes != 0) score += 2;
            if (ri.activityInfo.icon != 0) score += 2;
            String actName = ri.activityInfo.name;
            if (actName != null && (actName.endsWith("MainActivity")
                    || actName.endsWith("LauncherActivity")
                    || actName.endsWith("HomeActivity"))) {
                score += 1;
            }
            if (score > bestScore) {
                bestScore = score;
                best = ri;
            }
        }
        return best;
    }

    private static String resolveBestLabel(
            PackageManager pm,
            String pkg,
            ResolveInfo primaryRi,
            ResolveInfo leanbackRi,
            ResolveInfo standardRi) {
        String firstRaw = null;
        ResolveInfo[] candidates = new ResolveInfo[]{primaryRi, leanbackRi, standardRi};
        for (ResolveInfo cand : candidates) {
            if (cand == null) continue;
            try {
                String lbl = cleanLabel(cand.loadLabel(pm));
                if (lbl != null) {
                    if (firstRaw == null) firstRaw = lbl;
                    if (!looksLikePackageOrClassName(lbl, pkg)) {
                        return lbl;
                    }
                }
            } catch (Exception ignored) {}
        }
        try {
            ApplicationInfo appInfo = pm.getApplicationInfo(pkg, 0);
            if (appInfo != null) {
                String appLbl = cleanLabel(pm.getApplicationLabel(appInfo));
                if (appLbl != null) {
                    if (firstRaw == null) firstRaw = appLbl;
                    if (!looksLikePackageOrClassName(appLbl, pkg)) {
                        return appLbl;
                    }
                }
            }
        } catch (Exception ignored) {}

        if (firstRaw != null && !looksLikePackageOrClassName(firstRaw, pkg)) {
            return firstRaw;
        }
        return humanizePackageName(pkg);
    }

    private static String cleanLabel(CharSequence cs) {
        if (cs == null) return null;
        String s = cs.toString().replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        while (s.contains("  ")) {
            s = s.replace("  ", " ");
        }
        return s.isEmpty() ? null : s;
    }

    private static boolean looksLikePackageOrClassName(String s, String pkg) {
        if (s == null || s.isEmpty()) return true;
        if (pkg != null && s.equalsIgnoreCase(pkg)) return true;
        if (s.contains(" ")) return false;
        if (s.startsWith(".")) return true;
        if (s.endsWith(".")) return false;
        if (s.endsWith("Activity") || s.endsWith("LauncherActivity")) return true;
        int dots = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '.') dots++;
        }
        if (dots >= 2) return true;
        if (dots == 1) {
            String lower = s.toLowerCase(Locale.US);
            if (lower.startsWith("com.") || lower.startsWith("org.")
                    || lower.startsWith("net.") || lower.startsWith("android.")
                    || lower.startsWith("io.") || lower.startsWith("app.")) {
                return true;
            }
        }
        return false;
    }

    private static String humanizePackageName(String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return "App";
        String tail = pkg;
        int lastDot = tail.lastIndexOf('.');
        if (lastDot >= 0 && lastDot < tail.length() - 1) {
            tail = tail.substring(lastDot + 1);
        }
        tail = tail.replace('_', ' ').replace('-', ' ').trim();
        if (tail.isEmpty()) return pkg;
        StringBuilder sb = new StringBuilder();
        boolean capNext = true;
        for (int i = 0; i < tail.length(); i++) {
            char c = tail.charAt(i);
            if (c == ' ') {
                sb.append(' ');
                capNext = true;
            } else if (capNext) {
                sb.append(Character.toUpperCase(c));
                capNext = false;
            } else {
                if (Character.isUpperCase(c) && i > 0 && Character.isLowerCase(tail.charAt(i - 1))) {
                    sb.append(' ');
                }
                sb.append(c);
            }
        }
        return sb.toString().trim();
    }

    private static Drawable resolveBestIcon(
            PackageManager pm,
            String pkg,
            ResolveInfo primaryRi,
            ResolveInfo leanbackRi,
            ResolveInfo standardRi,
            Drawable defaultActivityIcon) {
        Drawable fallbackDefault = null;

        ResolveInfo[] riCandidates = new ResolveInfo[]{primaryRi, standardRi, leanbackRi};
        for (ResolveInfo cand : riCandidates) {
            Drawable d = safeLoadIcon(pm, cand);
            if (isValidDrawable(d)) {
                if (!IconQualityInspector.isGenericOrBrokenIcon(pm, d, defaultActivityIcon)) {
                    return d;
                }
                if (fallbackDefault == null) fallbackDefault = d;
            }
        }

        try {
            Drawable appIcon = pm.getApplicationIcon(pkg);
            if (isValidDrawable(appIcon)) {
                if (!IconQualityInspector.isGenericOrBrokenIcon(pm, appIcon, defaultActivityIcon)) {
                    return appIcon;
                }
                if (fallbackDefault == null) fallbackDefault = appIcon;
            }
        } catch (Exception ignored) {}

        if (primaryRi != null && primaryRi.activityInfo != null
                && primaryRi.activityInfo.name != null && !primaryRi.activityInfo.name.isEmpty()) {
            try {
                Drawable actIcon = pm.getActivityIcon(new ComponentName(pkg, primaryRi.activityInfo.name));
                if (isValidDrawable(actIcon)) {
                    if (!IconQualityInspector.isGenericOrBrokenIcon(pm, actIcon, defaultActivityIcon)) {
                        return actIcon;
                    }
                    if (fallbackDefault == null) fallbackDefault = actIcon;
                }
            } catch (Exception ignored) {}
        }

        return fallbackDefault;
    }

    private static Drawable safeLoadIcon(PackageManager pm, ResolveInfo ri) {
        if (ri == null) return null;
        try {
            return ri.loadIcon(pm);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean isValidDrawable(Drawable d) {
        if (d == null) return false;
        int w = d.getIntrinsicWidth();
        int h = d.getIntrinsicHeight();
        return w != 0 && h != 0;
    }

    private static Drawable loadRectangularBanner(
            PackageManager pm,
            String pkg,
            ResolveInfo primary,
            ResolveInfo leanbackRi,
            ResolveInfo standardRi) {
        Drawable d = tryLoadBanner(pm, primary);
        if (isValidBannerDrawable(d)) return d;
        if (leanbackRi != null && leanbackRi != primary) {
            d = tryLoadBanner(pm, leanbackRi);
            if (isValidBannerDrawable(d)) return d;
        }
        if (standardRi != null && standardRi != primary) {
            d = tryLoadBanner(pm, standardRi);
            if (isValidBannerDrawable(d)) return d;
        }
        try {
            d = pm.getApplicationBanner(pkg);
            if (isValidBannerDrawable(d)) return d;
        } catch (Exception ignored) {}

        Drawable logo = tryLoadWideLogo(pm, primary);
        if (logo != null) return logo;
        try {
            Drawable appLogo = pm.getApplicationLogo(pkg);
            if (isLandscapeDrawable(appLogo)) return appLogo;
        } catch (Exception ignored) {}

        return null;
    }

    private static boolean isValidBannerDrawable(Drawable d) {
        if (!isValidDrawable(d)) return false;
        int w = d.getIntrinsicWidth();
        int h = d.getIntrinsicHeight();
        if (w > 0 && h > 0) {
            return ((float) w / (float) h) >= 1.20f;
        }
        return true;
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
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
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
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
            }
        });
        return list;
    }
}
