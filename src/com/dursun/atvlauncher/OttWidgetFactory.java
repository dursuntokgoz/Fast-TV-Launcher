package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Horizontal OTT & TV Channels strip for Stage 1 Home.
 * Renders distinct slim frosted-glass media pills on Glass Dock mode (breaking visual
 * duplication with Favorites) or full 16:9 cards on Dual Cards mode, with full font scaling.
 */
public final class OttWidgetFactory {

    public interface OttCallbacks {
        void onOttAppClick(AppItem item);
        void onOttAppOptions(AppItem item);
        void onAddOttClick();
        boolean onOttMoveKey(AppItem item, int keyCode);
        void onOttExitMoveMode();
        void onOttCardFocused(AppItem item, int glowColor);
    }

    private static final OvershootInterpolator FOCUS_SPRING = new OvershootInterpolator(1.0f);

    private OttWidgetFactory() {}

    public static View buildOttWidget(
            final Context ctx,
            List<AppItem> ottApps,
            List<TvChannelWidgetHelper.ChannelItem> liveChannels,
            final UiPreferences uiPrefs,
            final String movingOttPkg,
            final float density,
            final OttCallbacks callbacks) {

        LinearLayout section = new LinearLayout(ctx);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setClipChildren(false);
        section.setClipToPadding(false);

        int totalCount = ottApps.size() + (liveChannels != null ? liveChannels.size() : 0);

        // Airy 10-foot readable editorial section header with vertical accent bar
        LinearLayout headerRow = new LinearLayout(ctx);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setFocusable(false);
        headerRow.setClickable(false);
        LinearLayout.LayoutParams hrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrp.leftMargin = Math.round(7 * density);
        hrp.bottomMargin = Math.round(7 * density);
        headerRow.setLayoutParams(hrp);

        View accentBar = new View(ctx);
        accentBar.setFocusable(false);
        accentBar.setClickable(false);
        LinearLayout.LayoutParams abp = new LinearLayout.LayoutParams(
                Math.max(2, Math.round(2.5f * density)), Math.round(13f * density));
        abp.rightMargin = Math.round(8.5f * density);
        accentBar.setLayoutParams(abp);
        GradientDrawable abBg = new GradientDrawable();
        abBg.setColor((uiPrefs.getAccentColor() & 0x00FFFFFF) | 0xCC000000);
        abBg.setCornerRadius(1.25f * density);
        accentBar.setBackground(abBg);
        headerRow.addView(accentBar);

        TextView headerTv = new TextView(ctx);
        headerTv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        String prefix = L10n.t(uiPrefs, "ott_channels");
        String suffix = "  ·  " + totalCount;
        SpannableString span = new SpannableString(prefix + suffix);
        span.setSpan(new ForegroundColorSpan(0xFFEAF0FA), 0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new ForegroundColorSpan(0xFF9BAAC0), prefix.length(), span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        headerTv.setText(span);
        headerTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(13.5f));
        headerTv.setTypeface(UiFonts.MEDIUM);
        headerTv.setLetterSpacing(0.03f);
        headerTv.setShadowLayer(4f, 0f, 1.5f, 0x99000000);
        headerRow.addView(headerTv);
        section.addView(headerRow);

        final HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipChildren(false);
        hsv.setClipToPadding(false);
        hsv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout strip = new LinearLayout(ctx);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setClipChildren(false);
        strip.setClipToPadding(false);
        strip.setPadding(
                Math.round(0 * density),
                Math.round(4 * density),
                Math.round(24 * density),
                Math.round(8 * density));

        boolean slimMode = (uiPrefs.getHomeLayout() != UiPreferences.HOME_LAYOUT_DUAL_CARDS
                && !uiPrefs.isGoogleTvLayout());
        if (slimMode) {
            float pillScale = Math.min(1.14f, uiPrefs.getFontScale());
            int pillH = Math.round(54 * density * pillScale);
            int pillW = Math.round(166 * density * (uiPrefs.getFontScale() > 1.1f ? 1.08f : 1.0f));

            if (liveChannels != null) {
                for (TvChannelWidgetHelper.ChannelItem ch : liveChannels) {
                    strip.addView(createSlimChannelPill(ctx, hsv, ch, pillW, pillH, uiPrefs, density));
                }
            }
            for (AppItem item : ottApps) {
                boolean isMoving = movingOttPkg != null && movingOttPkg.equals(item.packageName);
                strip.addView(createSlimOttPill(
                        ctx, hsv, item, pillW, pillH, uiPrefs, isMoving, density, callbacks));
            }
            strip.addView(createSlimAddPill(ctx, hsv, pillH, uiPrefs, density, callbacks));
        } else {
            int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
            int tileH = Math.round(screenH * 0.142f);
            int tileW = Math.round(tileH * 1.76f);

            if (liveChannels != null) {
                for (TvChannelWidgetHelper.ChannelItem ch : liveChannels) {
                    strip.addView(createLiveChannelCard(ctx, hsv, ch, tileW, tileH, uiPrefs, density));
                }
            }
            for (AppItem item : ottApps) {
                boolean isMoving = movingOttPkg != null && movingOttPkg.equals(item.packageName);
                strip.addView(createOttAppCard(
                        ctx, hsv, item, tileW, tileH, uiPrefs, isMoving, density, callbacks));
            }
            strip.addView(createAddCard(ctx, hsv, Math.round(tileH * 1.12f), tileH, uiPrefs, density, callbacks));
        }

        hsv.addView(strip);
        section.addView(hsv);
        return section;
    }

    private static View createSlimOttPill(
            final Context ctx,
            final HorizontalScrollView hsv,
            final AppItem item,
            int pillW,
            int pillH,
            final UiPreferences uiPrefs,
            final boolean isMoving,
            final float density,
            final OttCallbacks callbacks) {

        final float radius = Math.min(Math.round(18 * density), Math.max(Math.round(8 * density), uiPrefs.getCornerRadiusPx(density)));
        final int accentColor = uiPrefs.getAccentColor();
        final int moveColor = (accentColor == Color.WHITE) ? PremiumTileView.MOVE_RING_DEFAULT : accentColor;
        final int glowColor = ColorExtractor.getAmbientGlowColor(
                item.packageName, item.icon != null ? item.icon : item.banner);

        final LinearLayout pill = new LinearLayout(ctx);
        pill.setTag("ott:" + item.packageName);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(pillW, pillH);
        wp.setMargins(Math.round(6 * density), 0, Math.round(6 * density), 0);
        pill.setLayoutParams(wp);
        pill.setPadding(Math.round(9 * density), Math.round(7 * density),
                Math.round(12 * density), Math.round(7 * density));
        pill.setFocusable(true);
        pill.setFocusableInTouchMode(false);
        pill.setClickable(true);
        pill.setLongClickable(true);
        pill.setDefaultFocusHighlightEnabled(false);
        pill.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });

        final boolean turbo = uiPrefs.isTurboActive();
        final WallpaperBlurEngine.FrostedGlassDrawable glassBg = new WallpaperBlurEngine.FrostedGlassDrawable(
                pill, 0x6A0F1522, 0x82090C14, radius, density, true);
        if (isMoving) {
            glassBg.setFocusBorder(moveColor, 2.4f);
            pill.setScaleX(1.07f);
            pill.setScaleY(1.07f);
            pill.setElevation(turbo ? 0f : Math.round(14 * density));
        } else {
            pill.setElevation(0f);
        }
        pill.setBackground(glassBg);

        // Left small squircle icon emblem
        int iconBoxSize = pillH - Math.round(16 * density);
        final int iconRadius = Math.round(iconBoxSize * 0.25f);
        FrameLayout iconHolder = new FrameLayout(ctx);
        iconHolder.setLayoutParams(new LinearLayout.LayoutParams(iconBoxSize, iconBoxSize));
        iconHolder.setClipToOutline(true);
        iconHolder.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), iconRadius);
            }
        });
        GradientDrawable glowTile = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{
                        ColorExtractor.withAlpha(glowColor, 180),
                        ColorExtractor.withAlpha(ColorExtractor.scaleColor(glowColor, 0.45f), 220)
                });
        glowTile.setCornerRadius(iconRadius);
        iconHolder.setBackground(glowTile);

        Drawable artwork = (item.icon != null) ? item.icon : item.banner;
        if (artwork != null) {
            ImageView iv = new ImageView(ctx);
            int innerPad = Math.round(iconBoxSize * 0.14f);
            FrameLayout.LayoutParams ivp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            ivp.setMargins(innerPad, innerPad, innerPad, innerPad);
            iv.setLayoutParams(ivp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageDrawable(AsyncAppLoader.cloneDrawable(ctx, artwork));
            iconHolder.addView(iv);
        } else {
            TextView mono = new TextView(ctx);
            mono.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            mono.setGravity(Gravity.CENTER);
            String initials = IconQualityInspector.extractMonogramText(item.getDisplayLabel());
            mono.setText(initials);
            mono.setSingleLine(true);
            mono.setTextColor(Color.WHITE);
            mono.setTextSize(TypedValue.COMPLEX_UNIT_PX, iconBoxSize * (initials.length() > 1 ? 0.37f : 0.44f));
            mono.setTypeface(UiFonts.MEDIUM_BOLD);
            mono.setLetterSpacing(-0.02f);
            iconHolder.addView(mono);
        }
        pill.addView(iconHolder);

        // Right 2-line title + category label
        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = Math.round(10 * density);
        textCol.setLayoutParams(tp);

        final TextView titleTv = new TextView(ctx);
        String displayLabel = item.getDisplayLabel();
        titleTv.setText(isMoving ? "‹ " + displayLabel + " ›" : displayLabel);
        titleTv.setTextColor(isMoving ? moveColor : 0xFFEAF0FA);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12.8f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(titleTv);

        final TextView subTv = new TextView(ctx);
        subTv.setText(resolveOttCategoryLabel(item.packageName, uiPrefs));
        subTv.setTextColor(0xFF9BAAC0);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(10.5f));
        subTv.setMaxLines(1);
        textCol.addView(subTv);

        pill.addView(textCol);

        pill.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                    callbacks.onOttCardFocused(item, glowColor);
                }
                if (isMoving) return;
                glassBg.setFocusBorder(hasFocus ? accentColor : 0, hasFocus ? 2.1f : 0f);
                pill.setElevation((hasFocus && !turbo) ? Math.round(14 * density) : 0f);
                if (hasFocus && !turbo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pill.setOutlineSpotShadowColor(ColorExtractor.withAlpha(glowColor, 180));
                }
                pill.animate().cancel();
                pill.animate()
                        .scaleX(hasFocus ? 1.06f : 1f)
                        .scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(turbo ? 70 : 140)
                        .setInterpolator(FOCUS_SPRING)
                        .withLayer()
                        .start();
                titleTv.setTextColor(hasFocus ? Color.WHITE : 0xFFEAF0FA);
                subTv.setTextColor(hasFocus ? 0xFFCBD5E1 : 0xFF9BAAC0);
            }
        });

        final boolean[] keyDownActive = {false};
        final boolean[] keyLongPressHandled = {false};

        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isMoving) {
                    callbacks.onOttExitMoveMode();
                } else {
                    callbacks.onOttAppClick(item);
                }
            }
        });

        pill.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (keyDownActive[0] && keyLongPressHandled[0]) {
                    return true;
                }
                if (keyDownActive[0]) {
                    keyLongPressHandled[0] = true;
                }
                if (isMoving) {
                    callbacks.onOttExitMoveMode();
                } else {
                    callbacks.onOttAppOptions(item);
                }
                return true;
            }
        });

        pill.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                boolean isConfirmKey = (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                        || keyCode == KeyEvent.KEYCODE_ENTER
                        || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER);
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    if (isConfirmKey) {
                        keyDownActive[0] = false;
                        if (keyLongPressHandled[0]) {
                            keyLongPressHandled[0] = false;
                            v.setPressed(false);
                            return true;
                        }
                    }
                    return false;
                }
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (isMoving) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        return callbacks.onOttMoveKey(item, keyCode);
                    }
                    if (isConfirmKey
                            || keyCode == KeyEvent.KEYCODE_BACK
                            || keyCode == KeyEvent.KEYCODE_MENU) {
                        callbacks.onOttExitMoveMode();
                        return true;
                    }
                    return false;
                }
                if (isConfirmKey) {
                    if (event.getRepeatCount() == 0) {
                        keyDownActive[0] = true;
                        keyLongPressHandled[0] = false;
                        event.startTracking();
                        return false;
                    }
                    if (event.isLongPress()
                            || (event.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0) {
                        if (!keyLongPressHandled[0]) {
                            keyLongPressHandled[0] = true;
                            v.cancelLongPress();
                            callbacks.onOttAppOptions(item);
                        }
                        return true;
                    }
                    return keyLongPressHandled[0];
                }
                if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
                    callbacks.onOttAppOptions(item);
                    return true;
                }
                return false;
            }
        });

        return pill;
    }

    private static View createSlimChannelPill(
            final Context ctx,
            final HorizontalScrollView hsv,
            final TvChannelWidgetHelper.ChannelItem ch,
            int pillW,
            int pillH,
            final UiPreferences uiPrefs,
            final float density) {

        final float radius = Math.min(Math.round(18 * density), Math.max(Math.round(8 * density), uiPrefs.getCornerRadiusPx(density)));
        final int accentColor = uiPrefs.getAccentColor();

        final LinearLayout pill = new LinearLayout(ctx);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(pillW, pillH);
        wp.setMargins(Math.round(6 * density), 0, Math.round(6 * density), 0);
        pill.setLayoutParams(wp);
        pill.setPadding(Math.round(12 * density), Math.round(7 * density),
                Math.round(12 * density), Math.round(7 * density));
        pill.setFocusable(true);
        pill.setFocusableInTouchMode(false);
        pill.setClickable(true);
        pill.setDefaultFocusHighlightEnabled(false);

        final WallpaperBlurEngine.FrostedGlassDrawable glassBg = new WallpaperBlurEngine.FrostedGlassDrawable(
                pill, 0x6A0F1522, 0x82090C14, radius, density, true);
        pill.setBackground(glassBg);

        View dot = new View(ctx);
        int dotSize = Math.round(8 * density);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dotSize, dotSize);
        dp.rightMargin = Math.round(10 * density);
        dot.setLayoutParams(dp);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(0xFF34D399);
        dot.setBackground(dotBg);
        pill.addView(dot);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView titleTv = new TextView(ctx);
        titleTv.setText(ch.name);
        titleTv.setTextColor(0xFFEAF0FA);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12.8f));
        titleTv.setTypeface(UiFonts.MEDIUM);
        titleTv.setMaxLines(1);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(titleTv);

        final TextView subTv = new TextView(ctx);
        subTv.setText(L10n.t(uiPrefs, "live") + "  ·  CH " + ch.number);
        subTv.setTextColor(0xFF34D399);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(10.5f));
        textCol.addView(subTv);
        pill.addView(textCol);

        pill.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                glassBg.setFocusBorder(hasFocus ? accentColor : 0, hasFocus ? 2.1f : 0f);
                pill.animate().scaleX(hasFocus ? 1.06f : 1f).scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(150).setInterpolator(FOCUS_SPRING).start();
                titleTv.setTextColor(hasFocus ? Color.WHITE : 0xFFEAF0FA);
                if (hasFocus) centerInScrollView(hsv, v);
            }
        });

        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ctx.startActivity(ch.launchIntent);
                } catch (Exception e) {
                    Toast.makeText(ctx, ch.name + L10n.t(uiPrefs, "open_failed_suffix"), Toast.LENGTH_SHORT).show();
                }
            }
        });

        return pill;
    }

    private static View createSlimAddPill(
            final Context ctx,
            final HorizontalScrollView hsv,
            int pillH,
            final UiPreferences uiPrefs,
            final float density,
            final OttCallbacks callbacks) {

        final float radius = Math.min(Math.round(18 * density), Math.max(Math.round(8 * density), uiPrefs.getCornerRadiusPx(density)));
        final int accentColor = uiPrefs.getAccentColor();

        final LinearLayout pill = new LinearLayout(ctx);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, pillH);
        wp.setMargins(Math.round(6 * density), 0, Math.round(6 * density), 0);
        pill.setLayoutParams(wp);
        pill.setPadding(Math.round(16 * density), 0, Math.round(18 * density), 0);
        pill.setFocusable(true);
        pill.setFocusableInTouchMode(false);
        pill.setClickable(true);
        pill.setDefaultFocusHighlightEnabled(false);

        final WallpaperBlurEngine.FrostedGlassDrawable glassBg = new WallpaperBlurEngine.FrostedGlassDrawable(
                pill, 0x3AFFFFFF, 0x26FFFFFF, radius, density, true);
        pill.setBackground(glassBg);

        final TextView tv = new TextView(ctx);
        tv.setText(L10n.t(uiPrefs, "ott_add_channel"));
        tv.setTextColor(0xFFD0D8E6);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12.2f));
        tv.setTypeface(UiFonts.MEDIUM);
        pill.addView(tv);

        pill.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                glassBg.setFocusBorder(hasFocus ? accentColor : 0, hasFocus ? 2.1f : 0f);
                pill.animate().scaleX(hasFocus ? 1.06f : 1f).scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(150).setInterpolator(FOCUS_SPRING).start();
                tv.setTextColor(hasFocus ? Color.WHITE : 0xFFD0D8E6);
                if (hasFocus) centerInScrollView(hsv, v);
            }
        });

        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onAddOttClick();
            }
        });

        return pill;
    }

    private static View createOttAppCard(
            final Context ctx,
            final HorizontalScrollView hsv,
            final AppItem item,
            int tileW,
            int tileH,
            final UiPreferences uiPrefs,
            final boolean isMoving,
            final float density,
            final OttCallbacks callbacks) {

        final int radius = uiPrefs.getCornerRadiusPx(density);
        final int surfaceStyle = uiPrefs.getCardSurface();
        final int accentColor = uiPrefs.getAccentColor();
        final int labelMode = uiPrefs.getLabelMode();
        final int moveTextColor = (accentColor == Color.WHITE)
                ? PremiumTileView.MOVE_RING_DEFAULT : accentColor;

        final LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setTag("ott:" + item.packageName);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.setMargins(Math.round(7 * density), 0, Math.round(7 * density), 0);
        wrapper.setLayoutParams(wp);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);
        wrapper.setLongClickable(true);
        wrapper.setDefaultFocusHighlightEnabled(false);

        final PremiumTileView tile = new PremiumTileView(
                ctx, item, tileW, tileH, UiPreferences.ASPECT_RECT,
                surfaceStyle, radius, accentColor, isMoving, density);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        wrapper.addView(tile);

        final TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Math.round(7 * density);
        titleView.setLayoutParams(tp);
        titleView.setGravity(Gravity.CENTER);
        String displayLabel = item.getDisplayLabel();
        titleView.setText(isMoving ? "‹  " + displayLabel + "  ›" : displayLabel);
        titleView.setTextColor(isMoving ? moveTextColor : 0xFFC8D2E1);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12.8f));
        titleView.setTypeface(isMoving ? UiFonts.MEDIUM : UiFonts.REGULAR);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(6f, 0f, 1.5f, 0xB8000000);
        if (labelMode == UiPreferences.LABEL_HIDDEN && !isMoving) {
            titleView.setVisibility(View.GONE);
        } else if (labelMode == UiPreferences.LABEL_FOCUS_ONLY && !isMoving) {
            titleView.setAlpha(0f);
        }
        wrapper.addView(titleView);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                    callbacks.onOttCardFocused(item, tile.getAmbientGlowColor());
                }
                if (isMoving) return;
                tile.setTileFocused(hasFocus);
                titleView.setTextColor(hasFocus ? Color.WHITE : 0xFFC8D2E1);
                titleView.setTypeface(hasFocus ? UiFonts.MEDIUM : UiFonts.REGULAR);
                if (labelMode == UiPreferences.LABEL_FOCUS_ONLY) {
                    titleView.animate().alpha(hasFocus ? 1f : 0f).setDuration(140).start();
                }
            }
        });

        final boolean[] keyDownActive = {false};
        final boolean[] keyLongPressHandled = {false};

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isMoving) callbacks.onOttExitMoveMode();
                else callbacks.onOttAppClick(item);
            }
        });

        wrapper.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (keyDownActive[0] && keyLongPressHandled[0]) {
                    return true;
                }
                if (keyDownActive[0]) {
                    keyLongPressHandled[0] = true;
                }
                if (isMoving) callbacks.onOttExitMoveMode();
                else callbacks.onOttAppOptions(item);
                return true;
            }
        });

        wrapper.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                boolean isConfirmKey = (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                        || keyCode == KeyEvent.KEYCODE_ENTER
                        || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER);
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    if (isConfirmKey) {
                        keyDownActive[0] = false;
                        if (keyLongPressHandled[0]) {
                            keyLongPressHandled[0] = false;
                            v.setPressed(false);
                            return true;
                        }
                    }
                    return false;
                }
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (isMoving) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        return callbacks.onOttMoveKey(item, keyCode);
                    }
                    if (isConfirmKey
                            || keyCode == KeyEvent.KEYCODE_BACK
                            || keyCode == KeyEvent.KEYCODE_MENU) {
                        callbacks.onOttExitMoveMode();
                        return true;
                    }
                    return false;
                }
                if (isConfirmKey) {
                    if (event.getRepeatCount() == 0) {
                        keyDownActive[0] = true;
                        keyLongPressHandled[0] = false;
                        event.startTracking();
                        return false;
                    }
                    if (event.isLongPress()
                            || (event.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0) {
                        if (!keyLongPressHandled[0]) {
                            keyLongPressHandled[0] = true;
                            v.cancelLongPress();
                            callbacks.onOttAppOptions(item);
                        }
                        return true;
                    }
                    return keyLongPressHandled[0];
                }
                if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
                    callbacks.onOttAppOptions(item);
                    return true;
                }
                return false;
            }
        });

        return wrapper;
    }

    private static View createLiveChannelCard(
            final Context ctx,
            final HorizontalScrollView hsv,
            final TvChannelWidgetHelper.ChannelItem ch,
            int tileW,
            int tileH,
            final UiPreferences uiPrefs,
            final float density) {

        final int radius = uiPrefs.getCornerRadiusPx(density);
        final int accentColor = uiPrefs.getAccentColor();

        LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.setMargins(Math.round(7 * density), 0, Math.round(7 * density), 0);
        wrapper.setLayoutParams(wp);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);
        wrapper.setDefaultFocusHighlightEnabled(false);

        final boolean turbo = uiPrefs.isTurboActive();
        final LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setPadding(Math.round(14 * density), Math.round(10 * density),
                Math.round(14 * density), Math.round(10 * density));
        tile.setElevation(0f);
        if (!turbo) {
            tile.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
        }

        final GradientDrawable normalBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xD4111620, 0xC60A0E16});
        normalBg.setCornerRadius(radius);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x24FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xE61C2434, 0xDC0F141E});
        focusBg.setCornerRadius(radius);
        focusBg.setStroke(Math.round(2.3f * density), accentColor);
        tile.setBackground(normalBg);

        LinearLayout topRow = new LinearLayout(ctx);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER);
        View dot = new View(ctx);
        int dotSize = Math.round(6 * density);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(dotSize, dotSize);
        dp.rightMargin = Math.round(6 * density);
        dot.setLayoutParams(dp);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(0xFF34D399);
        dot.setBackground(dotBg);
        topRow.addView(dot);

        TextView numTv = new TextView(ctx);
        numTv.setText("CH " + ch.number);
        numTv.setTextColor(0xFF34D399);
        numTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(10.5f));
        numTv.setTypeface(UiFonts.MEDIUM);
        topRow.addView(numTv);
        tile.addView(topRow);

        TextView nameInside = new TextView(ctx);
        nameInside.setText(ch.name);
        nameInside.setTextColor(0xFFF8FAFC);
        nameInside.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(14f));
        nameInside.setTypeface(UiFonts.MEDIUM);
        nameInside.setMaxLines(2);
        nameInside.setGravity(Gravity.CENTER);
        nameInside.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(nameInside);
        wrapper.addView(tile);

        final TextView subLabel = new TextView(ctx);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(7 * density);
        subLabel.setLayoutParams(sp);
        subLabel.setGravity(Gravity.CENTER);
        subLabel.setText(L10n.t(uiPrefs, "live_broadcast"));
        subLabel.setTextColor(0xFFC8D2E1);
        subLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12.5f));
        subLabel.setShadowLayer(6f, 0f, 1.5f, 0xB8000000);
        if (uiPrefs.getLabelMode() == UiPreferences.LABEL_HIDDEN) {
            subLabel.setVisibility(View.GONE);
        }
        wrapper.addView(subLabel);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.setBackground(hasFocus ? focusBg : normalBg);
                tile.setElevation((hasFocus && !turbo) ? Math.round(14 * density) : 0f);
                tile.animate().cancel();
                tile.animate().scaleX(hasFocus ? 1.07f : 1f).scaleY(hasFocus ? 1.07f : 1f)
                        .setDuration(turbo ? 70 : 140).setInterpolator(FOCUS_SPRING).withLayer().start();
                subLabel.setTextColor(hasFocus ? Color.WHITE : 0xFFC8D2E1);
                if (hasFocus) centerInScrollView(hsv, v);
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ctx.startActivity(ch.launchIntent);
                } catch (Exception e) {
                    Toast.makeText(ctx, ch.name + L10n.t(uiPrefs, "open_failed_suffix"), Toast.LENGTH_SHORT).show();
                }
            }
        });

        return wrapper;
    }

    private static View createAddCard(
            final Context ctx,
            final HorizontalScrollView hsv,
            int tileW,
            int tileH,
            final UiPreferences uiPrefs,
            final float density,
            final OttCallbacks callbacks) {

        final int radius = uiPrefs.getCornerRadiusPx(density);
        final int accentColor = uiPrefs.getAccentColor();

        LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(tileW, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.setMargins(Math.round(7 * density), 0, Math.round(7 * density), 0);
        wrapper.setLayoutParams(wp);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);
        wrapper.setDefaultFocusHighlightEnabled(false);

        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setElevation(0f);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x18FFFFFF);
        normalBg.setCornerRadius(radius);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x24FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0x2EFFFFFF);
        focusBg.setCornerRadius(radius);
        focusBg.setStroke(Math.round(2.3f * density), accentColor);
        tile.setBackground(normalBg);

        final TextView plus = new TextView(ctx);
        plus.setText("+");
        plus.setTextColor(0xFFD0D8E6);
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        plus.setTypeface(UiFonts.LIGHT);
        plus.setGravity(Gravity.CENTER);
        tile.addView(plus);
        wrapper.addView(tile);

        final TextView lbl = new TextView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(7 * density);
        lbl.setLayoutParams(lp);
        lbl.setGravity(Gravity.CENTER);
        lbl.setText(L10n.t(uiPrefs, "add_channel_short"));
        lbl.setTextColor(0xFF9BAAC0);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(12.5f));
        lbl.setShadowLayer(6f, 0f, 1.5f, 0xB8000000);
        if (uiPrefs.getLabelMode() == UiPreferences.LABEL_HIDDEN) {
            lbl.setVisibility(View.GONE);
        }
        wrapper.addView(lbl);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.setBackground(hasFocus ? focusBg : normalBg);
                tile.animate().scaleX(hasFocus ? 1.07f : 1f).scaleY(hasFocus ? 1.07f : 1f)
                        .setDuration(150).setInterpolator(FOCUS_SPRING).start();
                plus.setTextColor(hasFocus ? Color.WHITE : 0xFFD0D8E6);
                lbl.setTextColor(hasFocus ? Color.WHITE : 0xFF9BAAC0);
                if (hasFocus) centerInScrollView(hsv, v);
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onAddOttClick();
            }
        });

        return wrapper;
    }

    private static String resolveOttCategoryLabel(String pkg, UiPreferences uiPrefs) {
        String p = pkg.toLowerCase(java.util.Locale.US);
        if (p.contains("livetuner") || p.contains("playtv") || p.contains("tvcenter") || p.contains("bp.box")) {
            return L10n.t(uiPrefs, "ott_cat_live");
        }
        if (p.contains("youtube") || p.contains("smarttube") || p.contains("twitch")) {
            return L10n.t(uiPrefs, "ott_cat_video");
        }
        if (p.contains("netflix") || p.contains("disney") || p.contains("amazon")
                || p.contains("cloudstream") || p.contains("tabii") || p.contains("wbd") || p.contains("plex")) {
            return L10n.t(uiPrefs, "ott_cat_movies");
        }
        if (p.contains("spotify") || p.contains("music")) {
            return L10n.t(uiPrefs, "ott_cat_music");
        }
        return L10n.t(uiPrefs, "ott_cat_stream");
    }

    private static void centerInScrollView(final HorizontalScrollView hsv, final View target) {
        hsv.post(new Runnable() {
            @Override
            public void run() {
                int scrollX = target.getLeft() - (hsv.getWidth() / 2) + (target.getWidth() / 2);
                hsv.smoothScrollTo(Math.max(0, scrollX), 0);
            }
        });
    }
}
