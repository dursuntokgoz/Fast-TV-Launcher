package com.dursun.atvlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight local app launch frequency & recency tracker stored in SharedPreferences.
 * Requires zero special Android permissions and zero background polling.
 */
public final class AppUsageTracker {

    private static final String PREFS_NAME = "atv_app_usage_v7";
    private static final String PREFIX_COUNT = "cnt_";
    private static final String PREFIX_LAST = "ts_";

    private final SharedPreferences prefs;

    public AppUsageTracker(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void recordLaunch(String packageName) {
        if (packageName == null || packageName.isEmpty()) return;
        int prev = prefs.getInt(PREFIX_COUNT + packageName, 0);
        prefs.edit()
                .putInt(PREFIX_COUNT + packageName, prev + 1)
                .putLong(PREFIX_LAST + packageName, System.currentTimeMillis())
                .apply();
    }

    public int getLaunchCount(String packageName) {
        if (packageName == null || packageName.isEmpty()) return 0;
        return prefs.getInt(PREFIX_COUNT + packageName, 0);
    }

    public long getLastUsedMs(String packageName) {
        if (packageName == null || packageName.isEmpty()) return 0L;
        return prefs.getLong(PREFIX_LAST + packageName, 0L);
    }

    public void removePackage(String packageName) {
        if (packageName == null || packageName.isEmpty()) return;
        prefs.edit()
                .remove(PREFIX_COUNT + packageName)
                .remove(PREFIX_LAST + packageName)
                .apply();
    }

    public List<AppItem> getRecentApps(Map<String, AppItem> allApps, int maxCount) {
        List<AppItem> recent = new ArrayList<>();
        if (allApps == null || allApps.isEmpty()) return recent;
        final Map<String, Long> tsMap = new HashMap<>(allApps.size());
        for (AppItem item : allApps.values()) {
            long ts = getLastUsedMs(item.packageName);
            if (ts > 0L) {
                tsMap.put(item.packageName, Long.valueOf(ts));
                recent.add(item);
            }
        }
        Collections.sort(recent, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                Long taObj = tsMap.get(a.packageName);
                Long tbObj = tsMap.get(b.packageName);
                long ta = (taObj != null) ? taObj.longValue() : 0L;
                long tb = (tbObj != null) ? tbObj.longValue() : 0L;
                if (tb != ta) return Long.compare(tb, ta);
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
            }
        });
        if (recent.size() > maxCount) {
            return new ArrayList<>(recent.subList(0, maxCount));
        }
        return recent;
    }

    public void sortByMostUsed(List<AppItem> list) {
        if (list == null || list.size() < 2) return;
        final Map<String, Integer> countMap = new HashMap<>(list.size());
        final Map<String, Long> tsMap = new HashMap<>(list.size());
        for (AppItem item : list) {
            countMap.put(item.packageName, Integer.valueOf(getLaunchCount(item.packageName)));
            tsMap.put(item.packageName, Long.valueOf(getLastUsedMs(item.packageName)));
        }
        Collections.sort(list, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                Integer caObj = countMap.get(a.packageName);
                Integer cbObj = countMap.get(b.packageName);
                int ca = (caObj != null) ? caObj.intValue() : 0;
                int cb = (cbObj != null) ? cbObj.intValue() : 0;
                if (cb != ca) return Integer.compare(cb, ca);
                Long taObj = tsMap.get(a.packageName);
                Long tbObj = tsMap.get(b.packageName);
                long ta = (taObj != null) ? taObj.longValue() : 0L;
                long tb = (tbObj != null) ? tbObj.longValue() : 0L;
                if (tb != ta) return Long.compare(tb, ta);
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
            }
        });
    }

    public void sortByRecent(List<AppItem> list) {
        if (list == null || list.size() < 2) return;
        final Map<String, Integer> countMap = new HashMap<>(list.size());
        final Map<String, Long> tsMap = new HashMap<>(list.size());
        for (AppItem item : list) {
            countMap.put(item.packageName, Integer.valueOf(getLaunchCount(item.packageName)));
            tsMap.put(item.packageName, Long.valueOf(getLastUsedMs(item.packageName)));
        }
        Collections.sort(list, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                Long taObj = tsMap.get(a.packageName);
                Long tbObj = tsMap.get(b.packageName);
                long ta = (taObj != null) ? taObj.longValue() : 0L;
                long tb = (tbObj != null) ? tbObj.longValue() : 0L;
                if (tb != ta) return Long.compare(tb, ta);
                Integer caObj = countMap.get(a.packageName);
                Integer cbObj = countMap.get(b.packageName);
                int ca = (caObj != null) ? caObj.intValue() : 0;
                int cb = (cbObj != null) ? cbObj.intValue() : 0;
                if (cb != ca) return Integer.compare(cb, ca);
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
            }
        });
    }
}
