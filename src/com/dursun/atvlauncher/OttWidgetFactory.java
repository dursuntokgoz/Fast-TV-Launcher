package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Flagship horizontal OTT & TV Channels strip for Stage 1 Home.
 * Renders clean 16:9 cards without overlapping labels or heavy badges.
 */
public final class OttWidgetFactory {

    public interface OttCallbacks {
        void onOttAppClick(AppItem item);
        void onOttAppOptions(AppItem item);
        void onAddOttClick();
        boolean onOttMoveKey(AppItem item, int keyCode);
        void onOttExitMoveMode();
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

        // Airy editorial section header (no neon dots or grey pill badges)
        TextView headerTv = new TextView(ctx);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.leftMargin = Math.round(7 * density);
        hp.bottomMargin = Math.round(7 * density);
        headerTv.setLayoutParams(hp);
        String prefix = "OTT & TV Kanalları";
        String suffix = "  ·  " + totalCount;
        SpannableString span = new SpannableString(prefix + suffix);
        span.setSpan(new ForegroundColorSpan(0xFFD0D8E6), 0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new ForegroundColorSpan(0xFF6E7B90), prefix.length(), span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        headerTv.setText(span);
        headerTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        headerTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headerTv.setLetterSpacing(0.04f);
        headerTv.setShadowLayer(4f, 0f, 1.5f, 0x80000000);
        section.addView(headerTv);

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

        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int tileH = Math.round(screenH * 0.144f);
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
                ctx,
                item,
                tileW,
                tileH,
                UiPreferences.ASPECT_RECT,
                surfaceStyle,
                radius,
                accentColor,
                isMoving,
                density);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        wrapper.addView(tile);

        final TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Math.round(7 * density);
        titleView.setLayoutParams(tp);
        titleView.setGravity(Gravity.CENTER);
        titleView.setText(isMoving ? "‹  " + item.label + "  ›" : item.label);
        titleView.setTextColor(isMoving ? moveTextColor : 0xFFB8C3D4);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        titleView.setTypeface(Typeface.create(
                isMoving ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(6f, 0f, 1.5f, 0xB0000000);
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
                }
                if (isMoving) return;
                tile.setTileFocused(hasFocus);
                titleView.setTextColor(hasFocus ? Color.WHITE : 0xFFB8C3D4);
                titleView.setTypeface(hasFocus
                        ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        : Typeface.create("sans-serif", Typeface.NORMAL));
                if (labelMode == UiPreferences.LABEL_FOCUS_ONLY) {
                    titleView.animate().alpha(hasFocus ? 1f : 0f).setDuration(140).start();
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

        final LinearLayout tile = new LinearLayout(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setPadding(Math.round(14 * density), Math.round(10 * density),
                Math.round(14 * density), Math.round(10 * density));
        tile.setElevation(Math.round(4 * density));
        tile.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });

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
        numTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        numTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        topRow.addView(numTv);
        tile.addView(topRow);

        TextView nameInside = new TextView(ctx);
        nameInside.setText(ch.name);
        nameInside.setTextColor(0xFFF8FAFC);
        nameInside.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        nameInside.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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
        subLabel.setText("Canlı Yayın");
        subLabel.setTextColor(0xFFB8C3D4);
        subLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        subLabel.setShadowLayer(6f, 0f, 1.5f, 0xB0000000);
        if (uiPrefs.getLabelMode() == UiPreferences.LABEL_HIDDEN) {
            subLabel.setVisibility(View.GONE);
        }
        wrapper.addView(subLabel);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                tile.setBackground(hasFocus ? focusBg : normalBg);
                tile.setElevation(Math.round((hasFocus ? 20 : 4) * density));
                tile.animate().scaleX(hasFocus ? 1.07f : 1f).scaleY(hasFocus ? 1.07f : 1f)
                        .setDuration(150).setInterpolator(FOCUS_SPRING).start();
                subLabel.setTextColor(hasFocus ? Color.WHITE : 0xFFB8C3D4);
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
        wrapper.setDefaultFocusHighlightEnabled(false);

        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileW, tileH));
        tile.setElevation(Math.round(3 * density));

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
        plus.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        plus.setGravity(Gravity.CENTER);
        tile.addView(plus);
        wrapper.addView(tile);

        final TextView lbl = new TextView(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(7 * density);
        lbl.setLayoutParams(lp);
        lbl.setGravity(Gravity.CENTER);
        lbl.setText("Kanal Ekle");
        lbl.setTextColor(0xFF8E9BB0);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        lbl.setShadowLayer(6f, 0f, 1.5f, 0xB0000000);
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
                lbl.setTextColor(hasFocus ? Color.WHITE : 0xFF8E9BB0);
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
}
