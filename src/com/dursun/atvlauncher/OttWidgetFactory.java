package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Scrollable horizontal OTT & TV Channels widget for the Home screen.
 * Uses cohesive dominant color / glass styling matching UiPreferences and supports
 * live horizontal D-Pad reordering.
 */
public final class OttWidgetFactory {

    public interface OttCallbacks {
        void onOttAppClick(AppItem item);
        void onOttAppOptions(AppItem item);
        void onAddOttClick();
        boolean onOttMoveKey(AppItem item, int keyCode);
        void onOttExitMoveMode();
    }

    private static final DecelerateInterpolator FOCUS_INTERP = new DecelerateInterpolator(1.6f);
    private static final int MOVE_BORDER_COLOR = 0xFFF5C563;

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

        // Clean header row
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.leftMargin = Math.round(7 * density);
        hp.bottomMargin = Math.round(6 * density);
        header.setLayoutParams(hp);

        TextView title = new TextView(ctx);
        title.setText("OTT & TV Kanalları");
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

        TextView countBadge = new TextView(ctx);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.leftMargin = Math.round(10 * density);
        countBadge.setLayoutParams(bp);
        countBadge.setText(String.valueOf(totalCount));
        countBadge.setTextColor(0xFFA1A1AA);
        countBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        countBadge.setPadding(
                Math.round(8 * density), Math.round(2 * density),
                Math.round(8 * density), Math.round(2 * density));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0x22FFFFFF);
        badgeBg.setCornerRadius(Math.round(10 * density));
        countBadge.setBackground(badgeBg);
        header.addView(countBadge);

        section.addView(header);

        final HorizontalScrollView hsv = new HorizontalScrollView(ctx);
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
        strip.setPadding(
                Math.round(2 * density),
                Math.round(4 * density),
                Math.round(24 * density),
                Math.round(6 * density));

        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int tileH = Math.round(screenH * 0.165f);
        int tileW = Math.round(tileH * 1.72f);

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

        strip.addView(createAddCard(ctx, hsv, Math.round(tileH * 1.05f), tileH, uiPrefs, density, callbacks));

        hsv.addView(strip);
        section.addView(hsv);
        return section;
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

        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setElevation(isMoving ? Math.round(22 * density) : Math.round(3 * density));
        if (isMoving) {
            tile.setScaleX(1.08f);
            tile.setScaleY(1.08f);
        }

        FrameLayout surface = new FrameLayout(ctx);
        surface.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        surface.setClipToOutline(true);
        surface.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });

        final GradientDrawable restingBg = buildSurface(item, surfaceStyle, radius, false);
        final GradientDrawable focusBg = buildSurface(item, surfaceStyle, radius, true);
        surface.setBackground(isMoving ? focusBg : restingBg);

        if (item.banner != null) {
            ImageView bannerView = new ImageView(ctx);
            bannerView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            bannerView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bannerView.setImageDrawable(item.banner);
            surface.addView(bannerView);
        } else {
            Drawable displayIcon = item.icon;
            if (displayIcon != null) {
                ImageView iconView = new ImageView(ctx);
                int iconSize = Math.round(tileH * 0.64f);
                iconView.setLayoutParams(new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconView.setImageDrawable(displayIcon);
                surface.addView(iconView);
            }
        }

        // Top-left category badge
        TextView catBadge = new TextView(ctx);
        FrameLayout.LayoutParams cbp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        cbp.setMargins(Math.round(8 * density), Math.round(8 * density), 0, 0);
        catBadge.setLayoutParams(cbp);
        catBadge.setText(resolveCategoryBadge(item.packageName));
        catBadge.setTextColor(0xFFE4E4E7);
        catBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        catBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        catBadge.setPadding(Math.round(6 * density), Math.round(2 * density), Math.round(6 * density), Math.round(2 * density));
        GradientDrawable catBg = new GradientDrawable();
        catBg.setColor(0xAA0C0E12);
        catBg.setCornerRadius(Math.round(6 * density));
        catBadge.setBackground(catBg);
        surface.addView(catBadge);

        if (isMoving) {
            TextView moveBadge = new TextView(ctx);
            FrameLayout.LayoutParams mbp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.END);
            mbp.setMargins(0, Math.round(7 * density), Math.round(7 * density), 0);
            moveBadge.setLayoutParams(mbp);
            moveBadge.setText("◄  ►");
            moveBadge.setTextColor(0xFF101216);
            moveBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            moveBadge.setTypeface(Typeface.DEFAULT_BOLD);
            moveBadge.setPadding(Math.round(7 * density), Math.round(2 * density),
                    Math.round(7 * density), Math.round(2 * density));
            GradientDrawable mbBg = new GradientDrawable();
            mbBg.setColor(MOVE_BORDER_COLOR);
            mbBg.setCornerRadius(Math.round(7 * density));
            moveBadge.setBackground(mbBg);
            surface.addView(moveBadge);
        }

        // Border overlay
        final View borderOverlay = new View(ctx);
        borderOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final GradientDrawable normalBorder = new GradientDrawable();
        normalBorder.setCornerRadius(radius);
        normalBorder.setColor(Color.TRANSPARENT);
        if (surfaceStyle != UiPreferences.SURFACE_TRANSPARENT || item.banner != null) {
            normalBorder.setStroke(Math.max(1, Math.round(1 * density)), 0x24FFFFFF);
        }

        final GradientDrawable focusBorder = new GradientDrawable();
        focusBorder.setCornerRadius(radius);
        focusBorder.setColor(Color.TRANSPARENT);
        focusBorder.setStroke(
                Math.round((isMoving ? 3f : 2.5f) * density),
                isMoving ? MOVE_BORDER_COLOR : accentColor);

        borderOverlay.setBackground(isMoving ? focusBorder : normalBorder);
        surface.addView(borderOverlay);

        tile.addView(surface);
        wrapper.addView(tile);

        final TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Math.round(6 * density);
        titleView.setLayoutParams(tp);
        titleView.setGravity(Gravity.CENTER);
        titleView.setText(item.label);
        titleView.setTextColor(isMoving ? MOVE_BORDER_COLOR : 0xFFB8BDC7);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(4f, 0f, 1.5f, 0xCC000000);
        if (labelMode == UiPreferences.LABEL_HIDDEN) {
            titleView.setVisibility(View.GONE);
        } else if (labelMode == UiPreferences.LABEL_FOCUS_ONLY && !isMoving) {
            titleView.setAlpha(0f);
        }
        wrapper.addView(titleView);

        final FrameLayout surfaceRef = surface;
        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                }
                if (isMoving) return;
                tile.animate()
                        .scaleX(hasFocus ? 1.07f : 1f)
                        .scaleY(hasFocus ? 1.07f : 1f)
                        .setDuration(120)
                        .setInterpolator(FOCUS_INTERP)
                        .start();
                tile.setElevation(hasFocus ? Math.round(16 * density) : Math.round(3 * density));
                surfaceRef.setBackground(hasFocus ? focusBg : restingBg);
                borderOverlay.setBackground(hasFocus ? focusBorder : normalBorder);
                titleView.setTextColor(hasFocus ? Color.WHITE : 0xFFB8BDC7);
                titleView.setTypeface(hasFocus
                        ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        : Typeface.create("sans-serif", Typeface.NORMAL));
                if (labelMode == UiPreferences.LABEL_FOCUS_ONLY) {
                    titleView.animate().alpha(hasFocus ? 1f : 0f).setDuration(120).start();
                }
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isMoving) {
                    callbacks.onOttExitMoveMode();
                } else {
                    callbacks.onOttAppClick(item);
                }
            }
        });

        wrapper.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (isMoving) {
                    callbacks.onOttExitMoveMode();
                } else {
                    callbacks.onOttAppOptions(item);
                }
                return true;
            }
        });

        wrapper.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (isMoving) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        return callbacks.onOttMoveKey(item, keyCode);
                    }
                    if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                            || keyCode == KeyEvent.KEYCODE_ENTER
                            || keyCode == KeyEvent.KEYCODE_BACK
                            || keyCode == KeyEvent.KEYCODE_MENU) {
                        callbacks.onOttExitMoveMode();
                        return true;
                    }
                    return false;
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

    private static GradientDrawable buildSurface(AppItem item, int surfaceStyle, int radius, boolean focused) {
        if (surfaceStyle == UiPreferences.SURFACE_TRANSPARENT && item.banner == null) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(focused ? 0x38FFFFFF : Color.TRANSPARENT);
            g.setCornerRadius(radius);
            return g;
        }
        if (surfaceStyle == UiPreferences.SURFACE_AUTO_PALETTE) {
            int base = ColorExtractor.getRefinedCardColor(
                    item.packageName, item.icon != null ? item.icon : item.banner);
            float factorTop = focused ? 1.25f : 1.0f;
            float factorBot = focused ? 0.85f : 0.70f;
            int alpha = focused ? 245 : 228;
            GradientDrawable g = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{
                            ColorExtractor.withAlpha(ColorExtractor.scaleColor(base, factorTop), alpha),
                            ColorExtractor.withAlpha(ColorExtractor.scaleColor(base, factorBot), alpha)
                    });
            g.setCornerRadius(radius);
            return g;
        }
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                focused ? new int[]{0xE0282E3A, 0xCC1B1F27} : new int[]{0xC81C2028, 0xB013161C});
        g.setCornerRadius(radius);
        return g;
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

        final LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setPadding(Math.round(14 * density), Math.round(10 * density), Math.round(14 * density), Math.round(10 * density));

        final GradientDrawable normalBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xC81C2028, 0xB013161C});
        normalBg.setCornerRadius(radius);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x24FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xE0282E3A, 0xCC1B1F27});
        focusBg.setCornerRadius(radius);
        focusBg.setStroke(Math.round(2.5f * density), accentColor);

        tile.setBackground(normalBg);

        TextView numTv = new TextView(ctx);
        numTv.setText("CH " + ch.number);
        numTv.setTextColor(0xFF22C55E);
        numTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        numTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tile.addView(numTv);

        TextView nameInside = new TextView(ctx);
        nameInside.setText(ch.name);
        nameInside.setTextColor(0xFFF4F4F5);
        nameInside.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        nameInside.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        nameInside.setMaxLines(2);
        nameInside.setGravity(Gravity.CENTER);
        nameInside.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(nameInside);

        wrapper.addView(tile);

        final TextView subLabel = new TextView(ctx);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Math.round(6 * density);
        subLabel.setLayoutParams(sp);
        subLabel.setGravity(Gravity.CENTER);
        subLabel.setText("Canlı Yayın");
        subLabel.setTextColor(0xFFB8BDC7);
        subLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        if (uiPrefs.getLabelMode() == UiPreferences.LABEL_HIDDEN) {
            subLabel.setVisibility(View.GONE);
        }
        wrapper.addView(subLabel);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.setBackground(hasFocus ? focusBg : normalBg);
                tile.animate().scaleX(hasFocus ? 1.07f : 1f).scaleY(hasFocus ? 1.07f : 1f)
                        .setDuration(120).setInterpolator(FOCUS_INTERP).start();
                subLabel.setTextColor(hasFocus ? Color.WHITE : 0xFFB8BDC7);
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                }
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ctx.startActivity(ch.launchIntent);
                } catch (Exception e) {
                    Toast.makeText(ctx, ch.name + " açılamadı", Toast.LENGTH_SHORT).show();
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

        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(0x99181B22);
        normalBg.setCornerRadius(radius);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x26FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setColor(0xCC242933);
        focusBg.setCornerRadius(radius);
        focusBg.setStroke(Math.round(2.5f * density), accentColor);

        tile.setBackground(normalBg);

        final TextView plus = new TextView(ctx);
        plus.setText("+");
        plus.setTextColor(0xFFD4D4D8);
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        plus.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        plus.setGravity(Gravity.CENTER);
        tile.addView(plus);
        wrapper.addView(tile);

        final TextView lbl = new TextView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(6 * density);
        lbl.setLayoutParams(lp);
        lbl.setGravity(Gravity.CENTER);
        lbl.setText("Kanal Ekle");
        lbl.setTextColor(0xFFA1A1AA);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        if (uiPrefs.getLabelMode() == UiPreferences.LABEL_HIDDEN) {
            lbl.setVisibility(View.GONE);
        }
        wrapper.addView(lbl);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.setBackground(hasFocus ? focusBg : normalBg);
                tile.animate().scaleX(hasFocus ? 1.07f : 1f).scaleY(hasFocus ? 1.07f : 1f)
                        .setDuration(120).setInterpolator(FOCUS_INTERP).start();
                plus.setTextColor(hasFocus ? Color.WHITE : 0xFFD4D4D8);
                lbl.setTextColor(hasFocus ? Color.WHITE : 0xFFA1A1AA);
                if (hasFocus) {
                    centerInScrollView(hsv, v);
                }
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

    private static void centerInScrollView(final HorizontalScrollView hsv, final View target) {
        hsv.post(new Runnable() {
            @Override
            public void run() {
                int scrollX = target.getLeft() - (hsv.getWidth() / 2) + (target.getWidth() / 2);
                hsv.smoothScrollTo(Math.max(0, scrollX), 0);
            }
        });
    }

    private static String resolveCategoryBadge(String pkg) {
        String p = pkg.toLowerCase();
        if (p.contains("livetuner") || p.contains("playtv") || p.contains("tvcenter") || p.contains("bp.box")) {
            return "CANLI TV";
        }
        if (p.contains("youtube") || p.contains("smarttube") || p.contains("twitch")) {
            return "VİDEO";
        }
        if (p.contains("netflix") || p.contains("disney") || p.contains("amazon")
                || p.contains("cloudstream") || p.contains("tabii") || p.contains("wbd") || p.contains("plex")) {
            return "FİLM & DİZİ";
        }
        if (p.contains("spotify") || p.contains("music")) {
            return "MÜZİK";
        }
        return "OTT";
    }
}
