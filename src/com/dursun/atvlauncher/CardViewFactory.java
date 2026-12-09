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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class CardViewFactory {

    public interface CardCallbacks {
        void onAppClick(AppItem item);
        void onAppOptions(AppItem item);
    }

    private static final DecelerateInterpolator FOCUS_INTERPOLATOR = new DecelerateInterpolator(1.6f);

    private CardViewFactory() {}

    public static View createCard(
            final Context ctx,
            final AppItem item,
            int tileWidthPx,
            int tileHeightPx,
            final CardCallbacks callbacks) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final int cornerRadiusPx = Math.round(14 * density);
        final int marginH = Math.round(7 * density);
        final int marginV = Math.round(6 * density);

        // Outer focusable column: frosted glass tile + app name cleanly below
        final LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wrapperParams = new LinearLayout.LayoutParams(
                tileWidthPx,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapperParams.setMargins(marginH, marginV, marginH, marginV);
        wrapper.setLayoutParams(wrapperParams);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);
        wrapper.setLongClickable(true);

        // Tile container
        final FrameLayout tile = new FrameLayout(ctx);
        LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(tileWidthPx, tileHeightPx);
        tile.setLayoutParams(tileParams);
        tile.setElevation(Math.round(2 * density));

        // Clipped frosted surface
        FrameLayout surface = new FrameLayout(ctx);
        surface.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        surface.setClipToOutline(true);
        surface.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });

        final GradientDrawable normalBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x22FFFFFF, 0x14FFFFFF});
        normalBg.setCornerRadius(cornerRadiusPx);
        normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x22FFFFFF);

        final GradientDrawable focusBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x38FFFFFF, 0x24FFFFFF});
        focusBg.setCornerRadius(cornerRadiusPx);
        focusBg.setStroke(Math.round(2.5f * density), 0xFFF8FAFC);

        surface.setBackground(normalBg);

        // App icon centered cleanly inside the tile
        ImageView iconView = new ImageView(ctx);
        int iconSize = Math.round(tileHeightPx * 0.56f);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                iconSize, iconSize, Gravity.CENTER);
        iconView.setLayoutParams(iconParams);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Drawable displayIcon = item.icon != null ? item.icon : item.banner;
        if (displayIcon != null) {
            iconView.setImageDrawable(displayIcon);
        }
        surface.addView(iconView);
        tile.addView(surface);
        wrapper.addView(tile);

        // App name directly below the tile
        final TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = Math.round(7 * density);
        titleView.setLayoutParams(titleParams);
        titleView.setGravity(Gravity.CENTER);
        titleView.setText(item.label);
        titleView.setTextColor(0xFFA1A1AA);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        titleView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(4f, 0f, 1.5f, 0xCC000000);
        wrapper.addView(titleView);

        final FrameLayout surfaceRef = surface;
        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                float targetScale = hasFocus ? 1.07f : 1.0f;
                tile.animate()
                        .scaleX(targetScale)
                        .scaleY(targetScale)
                        .setDuration(130)
                        .setInterpolator(FOCUS_INTERPOLATOR)
                        .start();
                tile.setElevation(hasFocus ? Math.round(14 * density) : Math.round(2 * density));
                surfaceRef.setBackground(hasFocus ? focusBg : normalBg);
                titleView.setTextColor(hasFocus ? Color.WHITE : 0xFFA1A1AA);
                titleView.setTypeface(hasFocus
                        ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        : Typeface.create("sans-serif", Typeface.NORMAL));
            }
        });

        wrapper.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onAppClick(item);
            }
        });

        wrapper.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                callbacks.onAppOptions(item);
                return true;
            }
        });

        wrapper.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO)) {
                    callbacks.onAppOptions(item);
                    return true;
                }
                return false;
            }
        });

        return wrapper;
    }
}
