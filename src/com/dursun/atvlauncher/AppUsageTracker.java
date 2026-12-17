package com.dursun.atvlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
        for (AppItem item : allApps.values()) {
            if (getLastUsedMs(item.packageName) > 0L) {
                recent.add(item);
            }
        }
        Collections.sort(recent, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                long ta = getLastUsedMs(a.packageName);
                long tb = getLastUsedMs(b.packageName);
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
        Collections.sort(list, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                int ca = getLaunchCount(a.packageName);
                int cb = getLaunchCount(b.packageName);
                if (cb != ca) return Integer.compare(cb, ca);
                long ta = getLastUsedMs(a.packageName);
                long tb = getLastUsedMs(b.packageName);
                if (tb != ta) return Long.compare(tb, ta);
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
            }
        });
    }

    public void sortByRecent(List<AppItem> list) {
        Collections.sort(list, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                long ta = getLastUsedMs(a.packageName);
                long tb = getLastUsedMs(b.packageName);
                if (tb != ta) return Long.compare(tb, ta);
                int ca = getLaunchCount(a.packageName);
                int cb = getLaunchCount(b.packageName);
                if (cb != ca) return Integer.compare(cb, ca);
                return a.getDisplayLabel().compareToIgnoreCase(b.getDisplayLabel());
            }
        });
    }
}
