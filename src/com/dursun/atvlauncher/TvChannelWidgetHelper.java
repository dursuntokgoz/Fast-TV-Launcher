package com.dursun.atvlauncher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Built-in TV Channels loader (reads Android TvContract channels with graceful
 * fallback to Live TV / LiveTuner) and minimal System Status widget.
 */
public final class TvChannelWidgetHelper {

    public static class ChannelItem {
        public final long id;
        public final String number;
        public final String name;
        public final Intent launchIntent;

        public ChannelItem(long id, String number, String name, Intent launchIntent) {
            this.id = id;
            this.number = number;
            this.name = name;
            this.launchIntent = launchIntent;
        }
    }

    private TvChannelWidgetHelper() {}

    public static List<ChannelItem> loadOnlyLiveTvChannels(Context ctx, int maxCount) {
        List<ChannelItem> channels = new ArrayList<>();
        String[] projection = {
                TvContract.Channels._ID,
                TvContract.Channels.COLUMN_DISPLAY_NUMBER,
                TvContract.Channels.COLUMN_DISPLAY_NAME,
                TvContract.Channels.COLUMN_BROWSABLE
        };

        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                    TvContract.Channels.CONTENT_URI,
                    projection,
                    null,
                    null,
                    TvContract.Channels._ID + " ASC");
            if (c != null) {
                while (c.moveToNext() && channels.size() < maxCount) {
                    long id = c.getLong(0);
                    String num = c.getString(1);
                    String name = c.getString(2);
                    int browsable = c.isNull(3) ? 1 : c.getInt(3);
                    if (browsable == 0) continue;
                    if (name == null || name.trim().isEmpty()) continue;

                    Uri channelUri = TvContract.buildChannelUri(id);
                    Intent viewIntent = new Intent(Intent.ACTION_VIEW, channelUri);
                    viewIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    channels.add(new ChannelItem(
                            id,
                            num != null ? num.trim() : String.valueOf(channels.size() + 1),
                            name.trim(),
                            viewIntent));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) {}
            }
        }
        return channels;
    }

    public static List<ChannelItem> loadTvChannels(Context ctx, int maxCount) {
        List<ChannelItem> channels = new ArrayList<>();
        String[] projection = {
                TvContract.Channels._ID,
                TvContract.Channels.COLUMN_DISPLAY_NUMBER,
                TvContract.Channels.COLUMN_DISPLAY_NAME,
                TvContract.Channels.COLUMN_BROWSABLE
        };

        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                    TvContract.Channels.CONTENT_URI,
                    projection,
                    null,
                    null,
                    TvContract.Channels._ID + " ASC");
            if (c != null) {
                while (c.moveToNext() && channels.size() < maxCount) {
                    long id = c.getLong(0);
                    String num = c.getString(1);
                    String name = c.getString(2);
                    int browsable = c.isNull(3) ? 1 : c.getInt(3);
                    if (browsable == 0) continue;
                    if (name == null || name.trim().isEmpty()) continue;

                    Uri channelUri = TvContract.buildChannelUri(id);
                    Intent viewIntent = new Intent(Intent.ACTION_VIEW, channelUri);
                    viewIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    channels.add(new ChannelItem(
                            id,
                            num != null ? num.trim() : String.valueOf(channels.size() + 1),
                            name.trim(),
                            viewIntent));
                }
            }
        } catch (Exception ignored) {
            // TvProvider may restrict EPG access on some OEM builds
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) {}
            }
        }

        // Graceful fallback: Live TV / LiveTuner / TV Input quick cards
        if (channels.isEmpty()) {
            UiPreferences prefs = new UiPreferences(ctx);
            String liveTvLabel = L10n.t(prefs, "ott_cat_live");
            PackageManager pm = ctx.getPackageManager();
            addAppChannelFallback(channels, pm, "com.livetuner", "TV", "LiveTuner " + liveTvLabel);
            addAppChannelFallback(channels, pm, "com.mediatek.wwtv.tvcenter", "CH", liveTvLabel);
            addAppChannelFallback(channels, pm, "org.droidtv.playtv", "CH", "Philips " + liveTvLabel);
            addAppChannelFallback(channels, pm, "com.google.android.tv", "CH", L10n.t(prefs, "live_channels"));
            addAppChannelFallback(channels, pm, "com.bp.box", "IPTV", "İnat Box");
            addAppChannelFallback(channels, pm, "com.lagradost.cloudstream3", "VOD", "Cloudstream");
            addAppChannelFallback(channels, pm, "org.smarttube.stable", "YT", "SmartTube");
        }

        return channels;
    }

    private static void addAppChannelFallback(
            List<ChannelItem> list,
            PackageManager pm,
            String pkg,
            String badge,
            String title) {
        Intent intent = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (intent == null) {
            intent = pm.getLaunchIntentForPackage(pkg);
        }
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            list.add(new ChannelItem(-1, badge, title, intent));
        }
    }

    public static View buildSystemStatusWidget(Context ctx, float density) {
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        long availMb = 0;
        long totalMb = 0;
        if (am != null) {
            am.getMemoryInfo(mi);
            availMb = mi.availMem / (1024L * 1024L);
            totalMb = mi.totalMem / (1024L * 1024L);
        }

        long freeStorageMb = 0;
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            freeStorageMb = (sf.getAvailableBlocksLong() * sf.getBlockSizeLong()) / (1024L * 1024L);
        } catch (Exception ignored) {}

        LinearLayout pill = new LinearLayout(ctx);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.round(7 * density);
        lp.bottomMargin = Math.round(10 * density);
        pill.setLayoutParams(lp);
        pill.setPadding(Math.round(14 * density), Math.round(7 * density), Math.round(14 * density), Math.round(7 * density));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x18FFFFFF);
        bg.setCornerRadius(Math.round(10 * density));
        bg.setStroke(Math.max(1, Math.round(1 * density)), 0x1EFFFFFF);
        pill.setBackground(bg);

        UiPreferences prefs = new UiPreferences(ctx);
        Locale loc = L10n.getEffectiveLocale(prefs);
        String freeSuffix = L10n.t(prefs, "sys_free_suffix");
        String storageStr = freeStorageMb >= 1024
                ? String.format(loc, "%.1f GB", freeStorageMb / 1024f) + freeSuffix
                : freeStorageMb + " MB" + freeSuffix;

        TextView tv = new TextView(ctx);
        tv.setText(L10n.t(prefs, "sys_ram_label") + ": " + availMb + " / " + totalMb + " MB   •   "
                + L10n.t(prefs, "sys_storage_label") + ": " + storageStr);
        tv.setTextColor(0xFFA1A1AA);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pill.addView(tv);

        return pill;
    }
}
