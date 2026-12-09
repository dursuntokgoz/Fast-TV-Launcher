package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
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
        final int cornerRadiusPx = Math.round(16 * density);
        final int marginH = Math.round(7 * density);
        final int marginV = Math.round(6 * density);

        // Outer focusable column: large rectangular tile + app name cleanly below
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

        // Rectangular tile container
        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileWidthPx, tileHeightPx));
        tile.setElevation(Math.round(3 * density));

        // Rounded clipped artwork surface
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

        GradientDrawable baseBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x28FFFFFF, 0x16FFFFFF});
        baseBg.setCornerRadius(cornerRadiusPx);
        surface.setBackground(baseBg);

        if (item.banner != null) {
            // Full-bleed rectangular TV banner
            ImageView bannerView = new ImageView(ctx);
            bannerView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            bannerView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bannerView.setImageDrawable(item.banner);
            surface.addView(bannerView);
        } else if (item.icon != null) {
            // Soft ambient icon backdrop filling the rectangle
            ImageView backdropView = new ImageView(ctx);
            backdropView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            backdropView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            backdropView.setImageDrawable(item.icon);
            backdropView.setAlpha(0.26f);
            surface.addView(backdropView);

            // Large prominent icon centered in the rectangular card
            ImageView iconView = new ImageView(ctx);
            int iconSize = Math.round(tileHeightPx * 0.78f);
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                    iconSize, iconSize, Gravity.CENTER);
            iconView.setLayoutParams(iconParams);
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iconView.setImageDrawable(item.icon);
            surface.addView(iconView);
        }

        // Soft radial corner/edge fade vignette inside the rounded rectangle
        final View cornerFade = new View(ctx);
        cornerFade.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        GradientDrawable fadeDrawable = new GradientDrawable();
        fadeDrawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        fadeDrawable.setGradientRadius(Math.max(tileWidthPx, tileHeightPx) * 0.68f);
        fadeDrawable.setGradientCenter(0.5f, 0.5f);
        fadeDrawable.setColors(new int[]{0x00000000, 0x22090A0E, 0x99090A0E});
        cornerFade.setBackground(fadeDrawable);
        surface.addView(cornerFade);

        // Subtle resting hairline border & crisp white focus ring
        final View borderOverlay = new View(ctx);
        borderOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        final GradientDrawable normalBorder = new GradientDrawable();
        normalBorder.setCornerRadius(cornerRadiusPx);
        normalBorder.setColor(Color.TRANSPARENT);
        normalBorder.setStroke(Math.max(1, Math.round(1 * density)), 0x24FFFFFF);

        final GradientDrawable focusBorder = new GradientDrawable();
        focusBorder.setCornerRadius(cornerRadiusPx);
        focusBorder.setColor(Color.TRANSPARENT);
        focusBorder.setStroke(Math.round(2.5f * density), 0xFFF8FAFC);

        borderOverlay.setBackground(normalBorder);
        surface.addView(borderOverlay);

        tile.addView(surface);
        wrapper.addView(tile);

        // App name directly below the rectangular tile
        final TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = Math.round(7 * density);
        titleView.setLayoutParams(titleParams);
        titleView.setGravity(Gravity.CENTER);
        titleView.setText(item.label);
        titleView.setTextColor(0xFFB4B8C2);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        titleView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(5f, 0f, 1.5f, 0xCC000000);
        wrapper.addView(titleView);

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
                tile.setElevation(hasFocus ? Math.round(16 * density) : Math.round(3 * density));
                borderOverlay.setBackground(hasFocus ? focusBorder : normalBorder);
                cornerFade.animate().alpha(hasFocus ? 0.55f : 1.0f).setDuration(130).start();
                titleView.setTextColor(hasFocus ? Color.WHITE : 0xFFB4B8C2);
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
