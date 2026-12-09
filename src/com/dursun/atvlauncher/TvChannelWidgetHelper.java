package com.dursun.atvlauncher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Built-in TV Channels row widget (reads Android TvContract channels with graceful
 * fallback to Live TV / LiveTuner) and minimal System Status widget.
 */
public final class TvChannelWidgetHelper {

    private static final DecelerateInterpolator FOCUS_INTERP = new DecelerateInterpolator(1.6f);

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
            PackageManager pm = ctx.getPackageManager();
            addAppChannelFallback(channels, pm, "com.livetuner", "TV", "LiveTuner Canlı TV");
            addAppChannelFallback(channels, pm, "com.mediatek.wwtv.tvcenter", "CH", "Canlı TV");
            addAppChannelFallback(channels, pm, "org.droidtv.playtv", "CH", "Philips Canlı TV");
            addAppChannelFallback(channels, pm, "com.google.android.tv", "CH", "Canlı Kanallar");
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

    public static View buildChannelsWidget(final Context ctx, float density) {
        List<ChannelItem> channels = loadTvChannels(ctx, 14);
        if (channels.isEmpty()) {
            return null;
        }

        LinearLayout section = new LinearLayout(ctx);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setClipChildren(false);
        section.setClipToPadding(false);

        // Header
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.leftMargin = Math.round(7 * density);
        hp.bottomMargin = Math.round(8 * density);
        header.setLayoutParams(hp);

        TextView title = new TextView(ctx);
        title.setText("TV Kanalları");
        title.setTextColor(0xFFE4E4E7);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        header.addView(title);

        View liveDot = new View(ctx);
        int dotSize = Math.round(7 * density);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dotSize, dotSize);
        dp.leftMargin = Math.round(8 * density);
        liveDot.setLayoutParams(dp);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(0xFF22C55E);
        liveDot.setBackground(dotBg);
        header.addView(liveDot);

        section.addView(header);

        // Horizontal channel strip
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        hsv.setClipToPadding(false);
        hsv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout strip = new LinearLayout(ctx);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setClipChildren(false);
        strip.setClipToPadding(false);
        strip.setPadding(Math.round(2 * density), Math.round(6 * density), Math.round(12 * density), Math.round(10 * density));

        int cardW = Math.round(148 * density);
        int cardH = Math.round(68 * density);
        int radius = Math.round(12 * density);

        for (final ChannelItem ch : channels) {
            final LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cardW, cardH);
            cp.setMargins(Math.round(6 * density), 0, Math.round(6 * density), 0);
            card.setLayoutParams(cp);
            card.setPadding(Math.round(14 * density), Math.round(8 * density), Math.round(14 * density), Math.round(8 * density));
            card.setFocusable(true);
            card.setFocusableInTouchMode(false);
            card.setClickable(true);

            final GradientDrawable normalBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{0x22FFFFFF, 0x12FFFFFF});
            normalBg.setCornerRadius(radius);
            normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x24FFFFFF);

            final GradientDrawable focusBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{0x38FFFFFF, 0x24FFFFFF});
            focusBg.setCornerRadius(radius);
            focusBg.setStroke(Math.round(2.2f * density), 0xFFF8FAFC);

            card.setBackground(normalBg);

            final TextView numTv = new TextView(ctx);
            numTv.setText(ch.number);
            numTv.setTextColor(0xFFA1A1AA);
            numTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            numTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            card.addView(numTv);

            final TextView nameTv = new TextView(ctx);
            nameTv.setText(ch.name);
            nameTv.setTextColor(0xFFE4E4E7);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            nameTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            nameTv.setMaxLines(1);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            np.topMargin = Math.round(2 * density);
            nameTv.setLayoutParams(np);
            card.addView(nameTv);

            card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    card.setBackground(hasFocus ? focusBg : normalBg);
                    nameTv.setTextColor(hasFocus ? Color.WHITE : 0xFFE4E4E7);
                    numTv.setTextColor(hasFocus ? 0xFFE4E4E7 : 0xFFA1A1AA);
                    v.animate()
                            .scaleX(hasFocus ? 1.06f : 1f)
                            .scaleY(hasFocus ? 1.06f : 1f)
                            .setDuration(120)
                            .setInterpolator(FOCUS_INTERP)
                            .start();
                }
            });

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        ctx.startActivity(ch.launchIntent);
                    } catch (Exception e) {
                        Toast.makeText(ctx, ch.name + " açılamadı", Toast.LENGTH_SHORT).show();
                    }
                }
            });

            strip.addView(card);
        }

        hsv.addView(strip);
        section.addView(hsv);
        return section;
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

        String storageStr = freeStorageMb >= 1024
                ? String.format("%.1f GB boş", freeStorageMb / 1024f)
                : freeStorageMb + " MB boş";

        TextView tv = new TextView(ctx);
        tv.setText("Bellek: " + availMb + " / " + totalMb + " MB   •   Depolama: " + storageStr);
        tv.setTextColor(0xFFA1A1AA);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pill.addView(tv);

        return pill;
    }
}
