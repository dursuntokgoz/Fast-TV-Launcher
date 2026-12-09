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
        boolean onMoveKey(AppItem item, int keyCode);
        void onExitMoveMode();
    }

    private static final DecelerateInterpolator FOCUS_INTERPOLATOR = new DecelerateInterpolator(1.6f);
    private static final int MOVE_BORDER_COLOR = 0xFFF5C563;

    private CardViewFactory() {}

    public static View createCard(
            final Context ctx,
            final AppItem item,
            int tileWidthPx,
            int tileHeightPx,
            final UiPreferences uiPrefs,
            final boolean isMoving,
            boolean isSingleRow,
            final CardCallbacks callbacks) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final int cornerRadiusPx = uiPrefs.getCornerRadiusPx(density);
        final int surfaceStyle = uiPrefs.getCardSurface();
        final int aspect = uiPrefs.getCardAspect();
        final int labelMode = uiPrefs.getLabelMode();
        final int accentColor = uiPrefs.getAccentColor();
        final int marginH = Math.round(7 * density);
        final int marginV = Math.round(6 * density);

        final LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setTag(item.packageName);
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

        final FrameLayout tile = new FrameLayout(ctx);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileWidthPx, tileHeightPx));
        tile.setElevation(isMoving ? Math.round(22 * density) : Math.round(3 * density));
        if (isMoving) {
            tile.setScaleX(1.10f);
            tile.setScaleY(1.10f);
        }

        // Clipped tile surface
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

        final GradientDrawable restingSurfaceDrawable = buildRestingSurface(
                item, surfaceStyle, aspect, cornerRadiusPx);
        final GradientDrawable focusSurfaceDrawable = buildFocusSurface(
                item, surfaceStyle, aspect, cornerRadiusPx);
        surface.setBackground(isMoving ? focusSurfaceDrawable : restingSurfaceDrawable);

        boolean showNativeBanner = item.banner != null && aspect == UiPreferences.ASPECT_RECT;
        if (showNativeBanner) {
            ImageView bannerView = new ImageView(ctx);
            bannerView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            bannerView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bannerView.setImageDrawable(item.banner);
            surface.addView(bannerView);
        } else {
            Drawable displayIcon = item.icon != null ? item.icon : item.banner;
            if (displayIcon != null) {
                ImageView iconView = new ImageView(ctx);
                float ratio = (surfaceStyle == UiPreferences.SURFACE_TRANSPARENT) ? 0.72f
                        : (aspect == UiPreferences.ASPECT_SQUARE ? 0.64f : 0.62f);
                int iconSize = Math.round(tileHeightPx * ratio);
                iconView.setLayoutParams(new FrameLayout.LayoutParams(
                        iconSize, iconSize, Gravity.CENTER));
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconView.setImageDrawable(displayIcon);
                surface.addView(iconView);
            }
        }

        // Crisp subtle hairline resting border / glowing focus border
        final View borderOverlay = new View(ctx);
        borderOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        final GradientDrawable normalBorder = new GradientDrawable();
        normalBorder.setCornerRadius(cornerRadiusPx);
        normalBorder.setColor(Color.TRANSPARENT);
        if (surfaceStyle != UiPreferences.SURFACE_TRANSPARENT || showNativeBanner) {
            normalBorder.setStroke(Math.max(1, Math.round(1 * density)), 0x24FFFFFF);
        }

        final GradientDrawable focusBorder = new GradientDrawable();
        focusBorder.setCornerRadius(cornerRadiusPx);
        focusBorder.setColor(Color.TRANSPARENT);
        focusBorder.setStroke(
                Math.round((isMoving ? 3f : 2.5f) * density),
                isMoving ? MOVE_BORDER_COLOR : accentColor);

        borderOverlay.setBackground(isMoving ? focusBorder : normalBorder);
        surface.addView(borderOverlay);

        // Live move mode directional indicator pill
        if (isMoving) {
            TextView moveBadge = new TextView(ctx);
            FrameLayout.LayoutParams mbp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            mbp.topMargin = Math.round(6 * density);
            moveBadge.setLayoutParams(mbp);
            moveBadge.setText(isSingleRow ? "◄   ►" : "◄ ▲ ▼ ►");
            moveBadge.setTextColor(0xFF101216);
            moveBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            moveBadge.setTypeface(Typeface.DEFAULT_BOLD);
            moveBadge.setPadding(
                    Math.round(8 * density), Math.round(2 * density),
                    Math.round(8 * density), Math.round(2 * density));
            GradientDrawable mbBg = new GradientDrawable();
            mbBg.setColor(MOVE_BORDER_COLOR);
            mbBg.setCornerRadius(Math.round(8 * density));
            moveBadge.setBackground(mbBg);
            surface.addView(moveBadge);
        }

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
        titleView.setTextColor(isMoving ? MOVE_BORDER_COLOR : 0xFFB8BDC7);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        titleView.setTypeface(Typeface.create(
                isMoving ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(5f, 0f, 1.5f, 0xCC000000);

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
                if (isMoving) return;
                float targetScale = hasFocus ? 1.08f : 1.0f;
                tile.animate()
                        .scaleX(targetScale)
                        .scaleY(targetScale)
                        .setDuration(120)
                        .setInterpolator(FOCUS_INTERPOLATOR)
                        .start();
                tile.setElevation(hasFocus ? Math.round(16 * density) : Math.round(3 * density));
                surfaceRef.setBackground(hasFocus ? focusSurfaceDrawable : restingSurfaceDrawable);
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
                    callbacks.onExitMoveMode();
                } else {
                    callbacks.onAppClick(item);
                }
            }
        });

        wrapper.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (isMoving) {
                    callbacks.onExitMoveMode();
                } else {
                    callbacks.onAppOptions(item);
                }
                return true;
            }
        });

        wrapper.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;

                if (isMoving) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                            || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                            || keyCode == KeyEvent.KEYCODE_DPAD_UP
                            || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        return callbacks.onMoveKey(item, keyCode);
                    }
                    if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                            || keyCode == KeyEvent.KEYCODE_ENTER
                            || keyCode == KeyEvent.KEYCODE_BACK
                            || keyCode == KeyEvent.KEYCODE_MENU) {
                        callbacks.onExitMoveMode();
                        return true;
                    }
                    return false;
                }

                if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
                    callbacks.onAppOptions(item);
                    return true;
                }
                return false;
            }
        });

        return wrapper;
    }

    private static GradientDrawable buildRestingSurface(
            AppItem item, int surfaceStyle, int aspect, int cornerRadiusPx) {
        if (surfaceStyle == UiPreferences.SURFACE_TRANSPARENT && (item.banner == null || aspect != UiPreferences.ASPECT_RECT)) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.TRANSPARENT);
            g.setCornerRadius(cornerRadiusPx);
            return g;
        }
        if (surfaceStyle == UiPreferences.SURFACE_AUTO_PALETTE) {
            int base = ColorExtractor.getRefinedCardColor(
                    item.packageName, item.icon != null ? item.icon : item.banner);
            int top = ColorExtractor.withAlpha(base, 224);
            int bot = ColorExtractor.withAlpha(ColorExtractor.scaleColor(base, 0.70f), 235);
            GradientDrawable g = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bot});
            g.setCornerRadius(cornerRadiusPx);
            return g;
        }
        // Frosted Dark Glass
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xC81C2028, 0xB013161C});
        g.setCornerRadius(cornerRadiusPx);
        return g;
    }

    private static GradientDrawable buildFocusSurface(
            AppItem item, int surfaceStyle, int aspect, int cornerRadiusPx) {
        if (surfaceStyle == UiPreferences.SURFACE_TRANSPARENT && (item.banner == null || aspect != UiPreferences.ASPECT_RECT)) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(0x38FFFFFF);
            g.setCornerRadius(cornerRadiusPx);
            return g;
        }
        if (surfaceStyle == UiPreferences.SURFACE_AUTO_PALETTE) {
            int base = ColorExtractor.getRefinedCardColor(
                    item.packageName, item.icon != null ? item.icon : item.banner);
            int top = ColorExtractor.withAlpha(ColorExtractor.scaleColor(base, 1.25f), 245);
            int bot = ColorExtractor.withAlpha(ColorExtractor.scaleColor(base, 0.85f), 245);
            GradientDrawable g = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bot});
            g.setCornerRadius(cornerRadiusPx);
            return g;
        }
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xE0282E3A, 0xCC1B1F27});
        g.setCornerRadius(cornerRadiusPx);
        return g;
    }
}
