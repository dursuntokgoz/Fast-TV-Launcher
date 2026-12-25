package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * Material 3 TV / Google TV UI components:
 * - Cinematic ad-free Hero Spotlight (Featured Live IPTV / Greeting + Weather + Action Pills)
 * - Top Navigation Pill Tabs (Search / Home / Live TV / Apps)
 * - "See all" end-of-rail tile matching the user's selected card aspect (Circle / Square / 16:9)
 */
public final class GoogleTvHeroBuilder {

    public interface HeroCallbacks {
        void onWatchFeaturedChannel(IptvChannel channel);
        void onOpenChannelList();
        void onOpenAllApps();
        void onOpenIptvSetup();
        void onOpenSettings();
    }

    private GoogleTvHeroBuilder() {}

    /**
     * Pure Java helper returning the localized greeting key for a 24-hour clock hour.
     */
    public static String getGreetingKeyForHour(int hourOfDay) {
        if (hourOfDay >= 5 && hourOfDay < 12) return "gtv_greeting_morning";
        if (hourOfDay >= 12 && hourOfDay < 17) return "gtv_greeting_afternoon";
        if (hourOfDay >= 17 && hourOfDay < 22) return "gtv_greeting_evening";
        return "gtv_greeting_night";
    }

    /**
     * Builds the Google TV cinematic Hero Spotlight row:
     * Left: Eyebrow pill (LIVE badge or greeting/date), bold display title, subtitle, Material 3 action pills.
     * Right: Optional compact WeatherWidgetHelper card when weather is enabled.
     */
    public static View buildHeroSpotlight(
            final Context ctx,
            final UiPreferences uiPrefs,
            final IptvChannel featuredChannel,
            final int totalIptvCount,
            final WeatherWidgetHelper.WeatherCallback weatherCallback,
            final HeroCallbacks callbacks,
            final float density) {

        LinearLayout heroRow = new LinearLayout(ctx);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        heroRow.setGravity(Gravity.BOTTOM);
        heroRow.setClipChildren(false);
        heroRow.setClipToPadding(false);
        LinearLayout.LayoutParams hrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrp.topMargin = Math.round(18 * density);
        hrp.bottomMargin = Math.round(22 * density);
        heroRow.setLayoutParams(hrp);
        heroRow.setPadding(Math.round(6 * density), Math.round(8 * density),
                Math.round(6 * density), Math.round(6 * density));

        // Left Spotlight Column
        LinearLayout leftCol = new LinearLayout(ctx);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setClipChildren(false);
        leftCol.setClipToPadding(false);
        LinearLayout.LayoutParams lcp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lcp.rightMargin = Math.round(24 * density);
        leftCol.setLayoutParams(lcp);

        final boolean hasLiveFeatured = (featuredChannel != null && totalIptvCount > 0);

        // Eyebrow pill (LIVE badge or Greeting + Date)
        LinearLayout eyebrowPill = new LinearLayout(ctx);
        eyebrowPill.setOrientation(LinearLayout.HORIZONTAL);
        eyebrowPill.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eyebrowPill.setLayoutParams(ep);
        eyebrowPill.setPadding(Math.round(11 * density), Math.round(4.5f * density),
                Math.round(12 * density), Math.round(4.5f * density));
        GradientDrawable eyebrowBg = new GradientDrawable();
        eyebrowBg.setColor(hasLiveFeatured ? 0x3310B981 : 0x22FFFFFF);
        eyebrowBg.setCornerRadius(Math.round(999 * density));
        eyebrowBg.setStroke(Math.max(1, Math.round(0.9f * density)),
                hasLiveFeatured ? 0x5534D399 : 0x28FFFFFF);
        eyebrowPill.setBackground(eyebrowBg);

        if (hasLiveFeatured) {
            View liveDot = new View(ctx);
            int dSz = Math.round(6.5f * density);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dSz, dSz);
            dp.rightMargin = Math.round(7 * density);
            liveDot.setLayoutParams(dp);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(0xFF34D399);
            liveDot.setBackground(dotBg);
            eyebrowPill.addView(liveDot);
        }

        TextView eyebrowTv = new TextView(ctx);
        if (hasLiveFeatured) {
            String grpPart = (featuredChannel.group != null && !featuredChannel.group.isEmpty())
                    ? (" · " + featuredChannel.group) : "";
            eyebrowTv.setText(L10n.t(uiPrefs, "gtv_live_now")
                    + " · CH " + featuredChannel.number + grpPart);
            eyebrowTv.setTextColor(0xFF6EE7B7);
        } else {
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            String greeting = L10n.t(uiPrefs, getGreetingKeyForHour(hour));
            String dateLine = WeatherWidgetHelper.formatTopBarDateLine(uiPrefs);
            eyebrowTv.setText(greeting + "  ·  " + dateLine);
            eyebrowTv.setTextColor(0xFFE2E8F0);
        }
        eyebrowTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(11.5f, 1.12f));
        eyebrowTv.setTypeface(UiFonts.MEDIUM);
        eyebrowTv.setLetterSpacing(0.04f);
        eyebrowTv.setSingleLine(true);
        eyebrowPill.addView(eyebrowTv);
        leftCol.addView(eyebrowPill);

        // Display Headline
        TextView titleTv = new TextView(ctx);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Math.round(10 * density);
        titleTv.setLayoutParams(tp);
        if (hasLiveFeatured) {
            titleTv.setText(featuredChannel.name);
        } else if (uiPrefs.isWeatherEnabled() && uiPrefs.hasAnyWeatherCache()) {
            String city = uiPrefs.getWeatherCity();
            String cond = WeatherWidgetHelper.resolveWeatherLabel(uiPrefs, uiPrefs.getCachedWeatherCode());
            titleTv.setText(!city.isEmpty() ? (city + " · " + cond) : "Fast TV");
        } else {
            titleTv.setText("Fast TV");
        }
        titleTv.setTextColor(0xFFF8FAFC);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(30f, 1.14f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        titleTv.setLetterSpacing(-0.015f);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setShadowLayer(12f, 0f, 3f, 0xA8000000);
        leftCol.addView(titleTv);

        // Subtitle
        TextView subTv = new TextView(ctx);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(4 * density);
        subTv.setLayoutParams(sp);
        if (hasLiveFeatured) {
            subTv.setText(totalIptvCount + L10n.t(uiPrefs, "iptv_channels_suffix")
                    + "  ·  Media3 ExoPlayer (" + IptvStreamHelper.formatBadgeLabel(featuredChannel.url) + ")");
        } else {
            subTv.setText(L10n.t(uiPrefs, "gtv_hero_sub_empty"));
        }
        subTv.setTextColor(0xCCD1D9E6);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13.5f, 1.12f));
        subTv.setTypeface(UiFonts.REGULAR);
        subTv.setMaxLines(2);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        subTv.setShadowLayer(6f, 0f, 1.5f, 0x88000000);
        leftCol.addView(subTv);

        // Action Pills Row
        LinearLayout actionsRow = new LinearLayout(ctx);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);
        actionsRow.setClipChildren(false);
        actionsRow.setClipToPadding(false);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.topMargin = Math.round(16 * density);
        actionsRow.setLayoutParams(ap);

        if (hasLiveFeatured) {
            View watchBtn = createHeroActionPill(
                    ctx, uiPrefs, "▶  " + L10n.t(uiPrefs, "gtv_watch_now"), true, density,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onWatchFeaturedChannel(featuredChannel);
                        }
                    });
            actionsRow.addView(watchBtn);

            View listBtn = createHeroActionPill(
                    ctx, uiPrefs, L10n.t(uiPrefs, "gtv_channel_guide"), false, density,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenChannelList();
                        }
                    });
            ((LinearLayout.LayoutParams) listBtn.getLayoutParams()).leftMargin = Math.round(10 * density);
            actionsRow.addView(listBtn);

            View appsBtn = createHeroActionPill(
                    ctx, uiPrefs, L10n.t(uiPrefs, "nav_apps"), false, density,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenAllApps();
                        }
                    });
            ((LinearLayout.LayoutParams) appsBtn.getLayoutParams()).leftMargin = Math.round(10 * density);
            actionsRow.addView(appsBtn);
        } else {
            View appsBtn = createHeroActionPill(
                    ctx, uiPrefs, L10n.t(uiPrefs, "nav_apps"), true, density,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenAllApps();
                        }
                    });
            actionsRow.addView(appsBtn);

            View iptvBtn = createHeroActionPill(
                    ctx, uiPrefs, L10n.t(uiPrefs, "gtv_open_iptv_setup"), false, density,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenIptvSetup();
                        }
                    });
            ((LinearLayout.LayoutParams) iptvBtn.getLayoutParams()).leftMargin = Math.round(10 * density);
            actionsRow.addView(iptvBtn);

            View custBtn = createHeroActionPill(
                    ctx, uiPrefs, L10n.t(uiPrefs, "customize"), false, density,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenSettings();
                        }
                    });
            ((LinearLayout.LayoutParams) custBtn.getLayoutParams()).leftMargin = Math.round(10 * density);
            actionsRow.addView(custBtn);
        }

        leftCol.addView(actionsRow);
        heroRow.addView(leftCol);

        // Right Weather Summary Card (reuses WeatherWidgetHelper when enabled)
        if (uiPrefs.isWeatherEnabled() || uiPrefs.getClockMode() == UiPreferences.CLOCK_HERO) {
            View weatherCard = WeatherWidgetHelper.buildHeroWidget(
                    ctx, uiPrefs, density, true, weatherCallback);
            if (weatherCard != null) {
                LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                weatherCard.setLayoutParams(wp);
                heroRow.addView(weatherCard);
            }
        }

        return heroRow;
    }

    /**
     * Builds a Material 3 TV Hero action pill (high-contrast solid white when focused).
     */
    private static View createHeroActionPill(
            Context ctx,
            final UiPreferences uiPrefs,
            String label,
            final boolean emphasized,
            final float density,
            View.OnClickListener onClick) {

        final TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13f, 1.12f));
        tv.setTypeface(UiFonts.MEDIUM);
        tv.setSingleLine(true);
        tv.setPadding(Math.round(18 * density), Math.round(9 * density),
                Math.round(18 * density), Math.round(9 * density));
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setDefaultFocusHighlightEnabled(false);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(emphasized ? 0x36FFFFFF : 0x20FFFFFF);
        normalBg.setCornerRadius(Math.round(999 * density));
        normalBg.setStroke(Math.max(1, Math.round(1 * density)),
                emphasized ? 0x55FFFFFF : 0x26FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF8FAFC);
        focusBg.setCornerRadius(Math.round(999 * density));

        tv.setBackground(normalBg);
        tv.setTextColor(0xFFF8FAFC);
        tv.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus && uiPrefs.isFocusSoundEnabled()) {
                    v.playSoundEffect(SoundEffectConstants.CLICK);
                }
                tv.setBackground(hasFocus ? focusBg : normalBg);
                tv.setTextColor(hasFocus ? 0xFF0E1014 : 0xFFF8FAFC);
                float sc = hasFocus ? 1.06f : 1.0f;
                v.animate().scaleX(sc).scaleY(sc).setDuration(110).start();
            }
        });
        tv.setOnClickListener(onClick);
        return tv;
    }

    /**
     * Builds a Google TV Top Navigation Pill Tab (Search / Home / Live TV / Apps).
     */
    public static LinearLayout createNavTabPill(
            Context ctx,
            final UiPreferences uiPrefs,
            int iconResOrZero,
            String label,
            final float density,
            TextView[] outLabelRef,
            ImageView[] outIconRef) {

        final LinearLayout tab = new LinearLayout(ctx);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setGravity(Gravity.CENTER_VERTICAL);
        tab.setPadding(Math.round(14 * density), Math.round(7 * density),
                Math.round(15 * density), Math.round(7 * density));
        tab.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tab.setFocusable(true);
        tab.setFocusableInTouchMode(false);
        tab.setClickable(true);
        tab.setDefaultFocusHighlightEnabled(false);

        final ImageView iconView;
        if (iconResOrZero != 0) {
            iconView = new ImageView(ctx);
            int sz = Math.round(15.5f * density);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(sz, sz);
            ip.rightMargin = Math.round(6.5f * density);
            iconView.setLayoutParams(ip);
            iconView.setImageResource(iconResOrZero);
            iconView.setColorFilter(0xDDE8EAED);
            tab.addView(iconView);
        } else {
            iconView = null;
        }
        if (outIconRef != null && outIconRef.length > 0) outIconRef[0] = iconView;

        final TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(0xDDE8EAED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(13.5f, 1.12f));
        tv.setTypeface(UiFonts.MEDIUM);
        tv.setSingleLine(true);
        tv.setIncludeFontPadding(false);
        tab.addView(tv);
        if (outLabelRef != null && outLabelRef.length > 0) outLabelRef[0] = tv;

        tab.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus && uiPrefs.isFocusSoundEnabled()) {
                    v.playSoundEffect(SoundEffectConstants.CLICK);
                }
                boolean active = Boolean.TRUE.equals(v.getTag());
                styleNavTabPill(tab, iconView, tv, active, hasFocus, density);
                float sc = hasFocus ? 1.05f : 1.0f;
                v.animate().scaleX(sc).scaleY(sc).setDuration(110).start();
            }
        });
        styleNavTabPill(tab, iconView, tv, false, false, density);
        return tab;
    }

    public static void styleNavTabPill(
            LinearLayout tab,
            ImageView icon,
            TextView label,
            boolean active,
            boolean focused,
            float density) {
        if (tab == null) return;
        tab.setTag(Boolean.valueOf(active));
        if (focused) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFFF8FAFC);
            bg.setCornerRadius(Math.round(999 * density));
            tab.setBackground(bg);
            if (label != null) label.setTextColor(0xFF0E1014);
            if (icon != null) icon.setColorFilter(0xFF0E1014);
        } else if (active) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0x28FFFFFF);
            bg.setCornerRadius(Math.round(999 * density));
            tab.setBackground(bg);
            if (label != null) label.setTextColor(0xFFFFFFFF);
            if (icon != null) icon.setColorFilter(0xFFFFFFFF);
        } else {
            tab.setBackground(null);
            if (label != null) label.setTextColor(0xBFE8EAED);
            if (icon != null) icon.setColorFilter(0xBFE8EAED);
        }
    }

    /**
     * Builds the "See all" (+ / grid) tile placed at the end of the Google TV "Your apps" rail,
     * matching the user's selected tile dimensions and shape (Circle / Square / 16:9).
     */
    public static View createSeeAllTile(
            Context ctx,
            final UiPreferences uiPrefs,
            int tileW,
            int tileH,
            final float density,
            View.OnClickListener onClick) {

        final int aspect = uiPrefs.getCardAspect();
        final boolean isCircle = (aspect == UiPreferences.ASPECT_CIRCLE);
        final int radius = isCircle
                ? Math.max(1, Math.min(tileW, tileH) / 2)
                : Math.max(uiPrefs.getCornerRadiusPx(density), Math.round(14 * density));

        final LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
        int mh = Math.round((isCircle ? 8 : 6) * density);
        wp.setMargins(mh, Math.round(5 * density), mh, Math.round(5 * density));
        wrapper.setLayoutParams(wp);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);
        wrapper.setDefaultFocusHighlightEnabled(false);

        final FrameLayout surface = new FrameLayout(ctx);
        surface.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x22FFFFFF);
        normalBg.setCornerRadius(radius);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x28FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xFFF8FAFC);
        focusBg.setCornerRadius(radius);
        focusBg.setStroke(Math.max(2, Math.round(2.5f * density)), uiPrefs.getAccentColor());

        surface.setBackground(normalBg);

        final ImageView icon = new ImageView(ctx);
        int iconSz = Math.round(Math.min(tileW, tileH) * 0.34f);
        icon.setLayoutParams(new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER));
        icon.setImageResource(R.drawable.ic_apps);
        icon.setColorFilter(0xFFE8EAED);
        surface.addView(icon);
        wrapper.addView(surface);

        final TextView titleTv = new TextView(ctx);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Math.round((isCircle ? 8 : 6) * density);
        titleTv.setLayoutParams(tp);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setText(L10n.t(uiPrefs, "gtv_see_all"));
        titleTv.setTextColor(0xFFE2E8F0);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12.5f));
        titleTv.setTypeface(UiFonts.REGULAR);
        titleTv.setSingleLine(true);
        wrapper.addView(titleTv);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus && uiPrefs.isFocusSoundEnabled()) {
                    v.playSoundEffect(SoundEffectConstants.CLICK);
                }
                surface.setBackground(hasFocus ? focusBg : normalBg);
                icon.setColorFilter(hasFocus ? 0xFF0E1014 : 0xFFE8EAED);
                titleTv.setTextColor(hasFocus ? 0xFFFFFFFF : 0xFFE2E8F0);
                titleTv.setTypeface(hasFocus ? UiFonts.MEDIUM : UiFonts.REGULAR);
                float sc = hasFocus ? (isCircle ? 1.10f : 1.07f) : 1.0f;
                surface.animate().scaleX(sc).scaleY(sc).setDuration(120).start();
            }
        });
        wrapper.setOnClickListener(onClick);
        return wrapper;
    }
}
