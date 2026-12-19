package com.dursun.atvlauncher;

import android.app.Activity;
import android.app.ActivityManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothProfile;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.widget.Toast;

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * Live TV hardware status indicators (Bluetooth, USB storage), one-tap background RAM booster
 * for low-RAM (1GB-2GB) TV devices, and Default Home Launcher helper.
 */
public final class SystemStatusHelper {

    public static final class BoostResult {
        public final long freedMb;
        public final long availableAfterMb;
        public final int killedCount;

        public BoostResult(long freedMb, long availableAfterMb, int killedCount) {
            this.freedMb = freedMb;
            this.availableAfterMb = availableAfterMb;
            this.killedCount = killedCount;
        }

        public String formatMessage(UiPreferences prefs) {
            Locale loc = L10n.getEffectiveLocale(prefs);
            if (freedMb > 0) {
                return String.format(loc, L10n.t(prefs, "ram_boosted_freed"), freedMb, availableAfterMb);
            }
            return String.format(loc, L10n.t(prefs, "ram_boosted_total"), availableAfterMb);
        }
    }

    private SystemStatusHelper() {}

    public static boolean isBluetoothConnected(Context ctx) {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null || !adapter.isEnabled()) {
                return false;
            }
            int[] profiles = {
                    BluetoothProfile.HEADSET,
                    BluetoothProfile.A2DP
            };
            for (int profile : profiles) {
                if (adapter.getProfileConnectionState(profile) == BluetoothProfile.STATE_CONNECTED) {
                    return true;
                }
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isUsbStorageMounted() {
        try {
            File storageDir = new File("/storage");
            File[] mounts = storageDir.listFiles();
            if (mounts == null) return false;
            for (File m : mounts) {
                String name = m.getName();
                if ("emulated".equals(name) || "self".equals(name) || "enc_emulated".equals(name)) {
                    continue;
                }
                if (m.exists() && m.isDirectory() && m.canRead()) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static long getAvailableRamMb(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return 0L;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi.availMem / (1024L * 1024L);
        } catch (Exception ignored) {
            return 0L;
        }
    }

    public static long getTotalRamMb(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return 0L;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi.totalMem / (1024L * 1024L);
        } catch (Exception ignored) {
            return 0L;
        }
    }

    public static BoostResult boostMemory(Context ctx) {
        long beforeMb = getAvailableRamMb(ctx);
        int killed = 0;
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            PackageManager pm = ctx.getPackageManager();
            String selfPkg = ctx.getPackageName();
            if (am != null && pm != null) {
                List<ApplicationInfo> apps = pm.getInstalledApplications(0);
                for (ApplicationInfo ai : apps) {
                    if (ai == null || ai.packageName == null) continue;
                    String pkg = ai.packageName;
                    if (pkg.equals(selfPkg)) continue;
                    if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                            && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0) {
                        continue;
                    }
                    try {
                        am.killBackgroundProcesses(pkg);
                        killed++;
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}

        System.gc();
        long afterMb = getAvailableRamMb(ctx);
        long freed = Math.max(0L, afterMb - beforeMb);
        return new BoostResult(freed, afterMb, killed);
    }

    public static boolean isDefaultHomeLauncher(Context ctx) {
        try {
            Intent homeIntent = new Intent(Intent.ACTION_MAIN);
            homeIntent.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = ctx.getPackageManager()
                    .resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null
                    && ri.activityInfo != null
                    && ctx.getPackageName().equals(ri.activityInfo.packageName);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void openDefaultHomeSettings(Activity activity) {
        if (activity == null) return;
        try {
            activity.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
            return;
        } catch (ActivityNotFoundException | SecurityException ignored) {
        } catch (RuntimeException ignored) {}
        openSystemSettingsSafely(activity);
    }

    /**
     * Multi-brand safe Android TV / Google TV System Settings opener.
     * Tries standard ACTION_SETTINGS first, then falls back through TV/OEM settings packages
     * (com.android.tv.settings -> org.droidtv.settings -> com.android.settings) and explicit
     * components without ever crashing on restricted OEM ROMs.
     */
    public static boolean openSystemSettingsSafely(Context ctx) {
        if (ctx == null) return false;
        boolean needsNewTask = !(ctx instanceof Activity);

        Intent actionSettings = new Intent(Settings.ACTION_SETTINGS);
        if (tryStartActivity(ctx, actionSettings, needsNewTask)) {
            return true;
        }

        PackageManager pm = ctx.getPackageManager();
        if (pm != null) {
            String[] fallbackPackages = {
                    "com.android.tv.settings",
                    "org.droidtv.settings",
                    "com.android.settings"
            };
            for (String pkg : fallbackPackages) {
                Intent lb = null;
                try {
                    lb = pm.getLeanbackLaunchIntentForPackage(pkg);
                } catch (Exception ignored) {}
                if (tryStartActivity(ctx, lb, needsNewTask)) {
                    return true;
                }
                Intent std = null;
                try {
                    std = pm.getLaunchIntentForPackage(pkg);
                } catch (Exception ignored) {}
                if (tryStartActivity(ctx, std, needsNewTask)) {
                    return true;
                }
            }
        }

        String[][] explicitComponents = {
                {"com.android.tv.settings", "com.android.tv.settings.MainSettings"},
                {"com.android.settings", "com.android.settings.Settings"}
        };
        for (String[] comp : explicitComponents) {
            Intent explicit = new Intent(Intent.ACTION_MAIN);
            explicit.setComponent(new ComponentName(comp[0], comp[1]));
            if (tryStartActivity(ctx, explicit, needsNewTask)) {
                return true;
            }
        }

        try {
            UiPreferences prefs = new UiPreferences(ctx);
            Toast.makeText(ctx, L10n.t(prefs, "settings_open_failed"), Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {}
        return false;
    }

    private static boolean tryStartActivity(Context ctx, Intent intent, boolean needsNewTask) {
        if (ctx == null || intent == null) return false;
        try {
            if (needsNewTask) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            ctx.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException ignored) {
            return false;
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}
