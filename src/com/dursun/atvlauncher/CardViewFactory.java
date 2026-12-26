package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Factory creating crisp borderless focusable app tiles backed by PremiumTileView
 * with dynamic font-size scaling, hidden-app badge support, and Move Mode handling.
 */
public final class CardViewFactory {

    public interface CardCallbacks {
        void onAppClick(AppItem item);
        void onAppOptions(AppItem item);
        boolean onMoveKey(AppItem item, int keyCode);
        void onExitMoveMode();
        void onCardFocused(AppItem item, int glowColor);
    }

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
        return createCard(ctx, item, tileWidthPx, tileHeightPx, uiPrefs,
                isMoving, false, isSingleRow, callbacks);
    }

    public static View createCard(
            final Context ctx,
            final AppItem item,
            int tileWidthPx,
            int tileHeightPx,
            final UiPreferences uiPrefs,
            final boolean isMoving,
            final boolean isHiddenItem,
            boolean isSingleRow,
            final CardCallbacks callbacks) {
        return createCard(ctx, item, tileWidthPx, tileHeightPx, uiPrefs,
                isMoving, isHiddenItem, isSingleRow, false, callbacks);
    }

    public static View createCard(
            final Context ctx,
            final AppItem item,
            int tileWidthPx,
            int tileHeightPx,
            final UiPreferences uiPrefs,
            final boolean isMoving,
            final boolean isHiddenItem,
            boolean isSingleRow,
            final boolean forceShowLabel,
            final CardCallbacks callbacks) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final int aspect = uiPrefs.getCardAspect();
        int baseCorner = uiPrefs.getCornerRadiusPx(density);
        if (uiPrefs.isGoogleTvLayout() && aspect != UiPreferences.ASPECT_CIRCLE) {
            baseCorner = Math.max(baseCorner, Math.round(14 * density));
        }
        final int cornerRadiusPx = baseCorner;
        final int surfaceStyle = uiPrefs.getCardSurface();
        final int labelMode = forceShowLabel ? UiPreferences.LABEL_ALWAYS : uiPrefs.getLabelMode();
        final int accentColor = uiPrefs.getAccentColor();
        final int moveTextColor = (accentColor == Color.WHITE)
                ? PremiumTileView.MOVE_RING_DEFAULT : accentColor;
        final int marginH = Math.round((aspect == UiPreferences.ASPECT_CIRCLE ? 8 : 6) * density);
        final int marginV = Math.round(5 * density);

        final LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setTag(item.packageName);
        wrapper.setContentDescription(item.getDisplayLabel());
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER_HORIZONTAL);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);
        LinearLayout.LayoutParams wrapperParams = new LinearLayout.LayoutParams(
                tileWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapperParams.setMargins(marginH, marginV, marginH, marginV);
        wrapper.setLayoutParams(wrapperParams);
        wrapper.setFocusable(true);
        wrapper.setFocusableInTouchMode(false);
        wrapper.setClickable(true);
        wrapper.setLongClickable(true);
        wrapper.setDefaultFocusHighlightEnabled(false);

        final PremiumTileView tile = new PremiumTileView(
                ctx,
                item,
                tileWidthPx,
                tileHeightPx,
                aspect,
                surfaceStyle,
                cornerRadiusPx,
                accentColor,
                isMoving,
                isHiddenItem,
                uiPrefs,
                density);
        tile.setLayoutParams(new LinearLayout.LayoutParams(tileWidthPx, tileHeightPx));
        wrapper.addView(tile);

        final TextView titleView = new TextView(ctx);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = Math.round((aspect == UiPreferences.ASPECT_CIRCLE ? 8 : 6) * density);
        titleView.setLayoutParams(titleParams);
        titleView.setGravity(Gravity.CENTER);
        String displayLabel = item.getDisplayLabel();
        titleView.setText(displayLabel);
        titleView.setTextColor(isMoving ? moveTextColor : DesignTokens.INK_PRIMARY);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.sp(UiFonts.SP_LABEL));
        titleView.setTypeface(isMoving ? UiFonts.MEDIUM : UiFonts.REGULAR);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(4f, 0f, 1.2f, 0xA0000000);

        // 16:9 tiles already display the app name inside the banner/synthesized surface;
        // reveal the external label only on focus to eliminate duplicate text across the grid.
        final int effectiveLabelMode = (aspect == UiPreferences.ASPECT_RECT
                && !forceShowLabel
                && labelMode == UiPreferences.LABEL_ALWAYS)
                ? UiPreferences.LABEL_FOCUS_ONLY
                : labelMode;

        if (effectiveLabelMode == UiPreferences.LABEL_HIDDEN && !isMoving) {
            titleView.setVisibility(View.GONE);
        } else if (effectiveLabelMode == UiPreferences.LABEL_FOCUS_ONLY && !isMoving) {
            titleView.setAlpha(0f);
        }
        wrapper.addView(titleView);

        wrapper.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    if (uiPrefs.isFocusSoundEnabled()) {
                        v.playSoundEffect(SoundEffectConstants.CLICK);
                    }
                    callbacks.onCardFocused(item, tile.getAmbientGlowColor());
                }
                if (isMoving) return;
                tile.setTileFocused(hasFocus);
                titleView.setTextColor(hasFocus ? Color.WHITE : DesignTokens.INK_PRIMARY);
                titleView.setTypeface(hasFocus ? UiFonts.MEDIUM : UiFonts.REGULAR);
                if (effectiveLabelMode == UiPreferences.LABEL_FOCUS_ONLY) {
                    long dur = DesignTokens.scaledDuration(ctx, uiPrefs, DesignTokens.DUR_FOCUS_MS);
                    titleView.animate().cancel();
                    if (dur == 0L) {
                        titleView.setAlpha(hasFocus ? 1f : 0f);
                    } else {
                        titleView.animate()
                                .alpha(hasFocus ? 1f : 0f)
                                .setDuration(dur)
                                .setInterpolator(DesignTokens.EASE_OUT_STANDARD)
                                .start();
                    }
                }
            }
        });

        final boolean[] keyDownActive = {false};
        final boolean[] keyLongPressHandled = {false};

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
                if (keyDownActive[0] && keyLongPressHandled[0]) {
                    return true;
                }
                if (keyDownActive[0]) {
                    keyLongPressHandled[0] = true;
                }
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
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                            || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                            || keyCode == KeyEvent.KEYCODE_DPAD_UP
                            || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        return callbacks.onMoveKey(item, keyCode);
                    }
                    if (isConfirmKey
                            || keyCode == KeyEvent.KEYCODE_BACK
                            || keyCode == KeyEvent.KEYCODE_MENU) {
                        callbacks.onExitMoveMode();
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
                            callbacks.onAppOptions(item);
                        }
                        return true;
                    }
                    return keyLongPressHandled[0];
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
}
